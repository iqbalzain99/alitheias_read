package com.miz.alitheiasread.ui.reader

import kotlin.math.roundToInt

/**
 * Splits [text] into pages using [fitPage], which returns the exclusive end
 * offset of the longest slice starting at the given offset that fits on one
 * page. Cuts are pulled back to a word boundary, and an unbreakable word longer
 * than a page is cut at the measured offset instead of stalling.
 */
fun paginateText(text: String, fitPage: (start: Int) -> Int): List<Int> {
    if (text.isEmpty()) return emptyList()
    val starts = mutableListOf(0)
    var start = 0
    while (start < text.length) {
        val raw = fitPage(start)
        if (raw <= start) break
        val cut = backOffToWord(text, raw, start + 1)
        if (cut >= text.length) break
        start = cut
        starts.add(start)
    }
    return starts
}

/**
 * Moves [cut] back until it is no longer inside a word. Returns [cut] itself
 * when the word starts before [floor] (a word wider than a whole page).
 */
fun backOffToWord(text: String, cut: Int, floor: Int = 0): Int {
    val limit = cut.coerceIn(0, text.length)
    if (limit >= text.length || limit <= floor) return limit
    var i = limit
    while (i > floor && !text[i - 1].isWhitespace() && !text[i].isWhitespace()) i--
    return if (i > floor) i else limit
}

/** Index of the page containing [offset]; the last page when past the end. */
fun pageForOffset(offset: Int, pageStarts: List<Int>): Int {
    if (pageStarts.isEmpty()) return 0
    var low = 0
    var high = pageStarts.lastIndex
    var result = 0
    while (low <= high) {
        val mid = (low + high) / 2
        if (pageStarts[mid] <= offset) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

/**
 * Page saved as `progress = (page + 1) / pageCount`, so a ratio maps back to the
 * page that ends at that ratio rather than the next one.
 */
fun pageForProgress(progress: Float, pageCount: Int): Int {
    if (pageCount <= 1) return 0
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f) return 0
    return ((p * pageCount).roundToInt() - 1).coerceIn(0, pageCount - 1)
}

fun progressForPage(page: Int, pageCount: Int): Float =
    if (pageCount <= 0) 0f else ((page + 1).toFloat() / pageCount).coerceIn(0f, 1f)
