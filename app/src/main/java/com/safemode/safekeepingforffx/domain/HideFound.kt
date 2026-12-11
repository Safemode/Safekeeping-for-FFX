package com.safemode.safekeepingforffx.domain

/** What a list shows while it may be hiding found entries, and how many it held back. */
data class FoundFilter<T>(val shown: List<T>, val hiddenCount: Int)

/**
 * Narrows a list that may be hiding what is found. With [hide] off nothing is held back. With it on,
 * found entries drop out, except those in [kept]: the ones ticked on this visit, so a row doesn't
 * vanish from under the thumb that ticked it, and the one a link opened the list on, so the link
 * still lands somewhere.
 *
 * Shared by the checklists and the Monster Arena, so "hide found" means the same thing in both.
 */
fun <T> List<T>.hidingFound(
    hide: Boolean,
    kept: Set<String>,
    id: (T) -> String,
    isFound: (T) -> Boolean
): FoundFilter<T> {
    if (!hide) return FoundFilter(this, 0)
    val shown = filter { !isFound(it) || id(it) in kept }
    return FoundFilter(shown, size - shown.size)
}
