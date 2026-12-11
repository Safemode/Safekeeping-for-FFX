package com.safemode.safekeepingforffx.data

/**
 * The extension of every file the app writes for the player to keep or send: a Sphere Grid plan and
 * a whole-app backup alike. Both are JSON inside; what a file holds is told by its contents, not its
 * name. Matched in the manifest's intent filters too.
 */
const val SFFX_EXTENSION = "sffx"

/**
 * The type a `.sffx` file is written and sent as. Mail, chat and cloud apps keep the type they were
 * given, so a file opened from one of them comes back to the app by this type. Matched in the
 * manifest too.
 */
const val SFFX_MIME = "application/vnd.safekeepingforffx+json"

/** Whether a file name is one of ours by its extension. */
fun isSffxName(name: String): Boolean = name.endsWith(".$SFFX_EXTENSION", ignoreCase = true)
