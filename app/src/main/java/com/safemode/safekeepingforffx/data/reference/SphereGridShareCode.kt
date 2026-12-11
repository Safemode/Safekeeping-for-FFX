package com.safemode.safekeepingforffx.data.reference

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.io.encoding.Base64

/**
 * The short form of a shared build: `FFX:` followed by URL-safe base64 of a deflated binary record.
 * The JSON form spends about 20 characters on every activation; here a step to a nearby node is a
 * byte or two before compression, so a whole party's paths fit in a message.
 *
 * Only sharing uses this. Saved plans and backups stay JSON, and [SphereGridBuildCodec.decode] reads
 * both, so a code from an older version of the app still imports.
 *
 * Layout, every number an unsigned LEB128 varint:
 * - format version, grid name, then the name as length + 1 (0 for no name)
 * - record count, then each record:
 *   - 0, character name, activation count, then each node number as a zigzag step from the last
 *   - 1, node number, encoded content
 *
 * Node ids are the grid's [GridType.idPrefix] plus a number. A build with any other id has no short
 * form and is shared as JSON instead.
 */
internal object SphereGridShareCode {

    const val PREFIX = "FFX:"

    private const val VERSION = 3
    private const val RECORD_PATH = 0
    private const val RECORD_EDIT = 1

    /** Larger than any real build by far, so a hostile code can't inflate into the whole heap. */
    private const val MAX_PAYLOAD_BYTES = 1024 * 1024

    private val base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    fun isShareCode(text: String): Boolean = text.trimStart().startsWith(PREFIX, ignoreCase = true)

    /** The short code for [build], or null when one of its node ids has no number to write. */
    fun encode(build: SphereGridBuild): String? {
        val prefix = build.gridType.idPrefix
        val out = ByteArrayOutputStream()
        out.writeVarint(VERSION)
        out.writeString(build.gridType.name)
        if (build.name == null) out.writeVarint(0) else out.writeString(build.name, offset = 1)

        val records = runs(build.events)
        out.writeVarint(records.size)
        for (record in records) {
            when (record) {
                is Record.Path -> {
                    out.writeVarint(RECORD_PATH)
                    out.writeString(record.character.name)
                    out.writeVarint(record.nodeIds.size)
                    var last = 0
                    for (id in record.nodeIds) {
                        val number = nodeNumber(id, prefix) ?: return null
                        out.writeVarint(zigzag(number - last))
                        last = number
                    }
                }
                is Record.Edit -> {
                    out.writeVarint(RECORD_EDIT)
                    out.writeVarint(nodeNumber(record.edit.nodeId, prefix) ?: return null)
                    out.writeString(record.edit.content.encode())
                }
            }
        }
        return PREFIX + base64.encode(deflate(out.toByteArray()))
    }

    /**
     * The code read back into the same shape as a JSON code, so [SphereGridBuildCodec] checks the
     * version and grid and drops bad events exactly as it does for JSON. Null when the text is not a
     * readable short code at all.
     */
    fun decode(text: String): RawBuild? = runCatching {
        val body = text.filterNot(Char::isWhitespace).drop(PREFIX.length)
        val input = Reader(inflate(base64.decode(body)))
        val version = input.varint()
        // A newer layout can't be read field by field, so stop at the version and let the caller
        // report it as one.
        if (version != VERSION) return@runCatching RawBuild(v = version, grid = "", events = emptyList())
        val gridName = input.string()
        val name = input.optionalString()
        val prefix = GridType.entries.firstOrNull { it.name == gridName }?.idPrefix ?: ""

        val events = ArrayList<List<String>>()
        repeat(input.count()) {
            when (input.varint()) {
                RECORD_PATH -> {
                    val character = input.string()
                    var last = 0
                    repeat(input.count()) {
                        last += unzigzag(input.varint())
                        events += listOf("A", character, "$prefix$last")
                    }
                }
                RECORD_EDIT -> {
                    val node = input.varint()
                    events += listOf("E", "$prefix$node", input.string())
                }
                else -> error("Unknown record")
            }
        }
        RawBuild(v = version, grid = gridName, name = name, events = events)
    }.getOrNull()

    private sealed interface Record {
        data class Path(val character: GridCharacter, val nodeIds: List<String>) : Record
        data class Edit(val edit: RouteEvent.Edit) : Record
    }

    /** The timeline with each unbroken stretch of one character's activations folded into one record. */
    private fun runs(events: List<RouteEvent>): List<Record> {
        val records = ArrayList<Record>()
        var character: GridCharacter? = null
        var ids = ArrayList<String>()
        fun flush() {
            character?.let { records += Record.Path(it, ids) }
            character = null
            ids = ArrayList()
        }
        for (event in events) {
            when (event) {
                is RouteEvent.Activate -> {
                    if (event.character != character) flush()
                    character = event.character
                    ids += event.nodeId
                }
                is RouteEvent.Edit -> {
                    flush()
                    records += Record.Edit(event)
                }
            }
        }
        flush()
        return records
    }

    /** The number in [id], only when writing it back with [prefix] gives exactly [id] again. */
    private fun nodeNumber(id: String, prefix: String): Int? {
        if (!id.startsWith(prefix)) return null
        val number = id.substring(prefix.length).toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return number.takeIf { "$prefix$it" == id }
    }

    private fun zigzag(n: Int): Int = (n shl 1) xor (n shr 31)

    private fun unzigzag(n: Int): Int = (n ushr 1) xor -(n and 1)

    private fun ByteArrayOutputStream.writeVarint(value: Int) {
        var v = value
        while (v and 0x7F.inv() != 0) {
            write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        write(v)
    }

    private fun ByteArrayOutputStream.writeString(value: String, offset: Int = 0) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeVarint(bytes.size + offset)
        write(bytes)
    }

    private fun deflate(bytes: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        try {
            deflater.setInput(bytes)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun inflate(bytes: ByteArray): ByteArray {
        val inflater = Inflater(true)
        try {
            // Raw inflate can need one byte past the end of the data to see that the stream is done.
            inflater.setInput(bytes + 0.toByte())
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!inflater.finished()) {
                val read = inflater.inflate(buffer)
                if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    error("Truncated")
                }
                out.write(buffer, 0, read)
                check(out.size() <= MAX_PAYLOAD_BYTES) { "Too large" }
            }
            return out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    /** Reads the payload, failing on anything that runs past its end or makes no sense. */
    private class Reader(private val bytes: ByteArray) {
        private var position = 0

        fun varint(): Int {
            var result = 0
            var shift = 0
            while (true) {
                check(position < bytes.size && shift < 32) { "Bad number" }
                val b = bytes[position++].toInt() and 0xFF
                result = result or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
            }
        }

        /** A count of things still to read, which can't be more than the bytes left to read them from. */
        fun count(): Int = varint().also { check(it in 0..bytes.size - position) { "Bad count" } }

        fun string(): String = text(varint())

        fun optionalString(): String? = varint().let { if (it == 0) null else text(it - 1) }

        private fun text(length: Int): String {
            check(length in 0..bytes.size - position) { "Bad length" }
            return String(bytes, position, length, Charsets.UTF_8).also { position += length }
        }
    }
}
