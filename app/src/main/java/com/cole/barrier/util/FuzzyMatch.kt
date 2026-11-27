package com.cole.barrier.util

/**
 * Small fuzzy matcher, in the style of code editors' "go to file":
 * the query's letters must appear in [text] in order, but not necessarily
 * next to each other. "ig" matches "InstaGram", "yt" matches "YouTube".
 *
 * Returns null for no match, otherwise a score (higher = better match):
 *  - +1 per matched character
 *  - +5 when a match directly follows the previous match (consecutive run)
 *  - +8 when a match starts a word ("Google Maps": G, M; camelCase "YouTube": Y, T)
 *  - +20 when the whole query is a prefix of the text
 *  - small penalty for gaps skipped between matches
 *
 * Spaces in the query are ignored, so "you tube" still finds "YouTube".
 */
object FuzzyMatch {

    fun score(query: String, text: String): Int? {
        val q = query.lowercase().filterNot { it.isWhitespace() }
        if (q.isEmpty()) return 0
        val lower = text.lowercase()

        var score = 0
        var searchFrom = 0
        var previousMatch = -2

        for (c in q) {
            val index = lower.indexOf(c, startIndex = searchFrom)
            if (index < 0) return null

            score += 1
            if (index == previousMatch + 1) score += 5
            if (isWordStart(text, index)) score += 8
            score -= minOf(index - searchFrom, 3) // mild penalty for skipped characters

            previousMatch = index
            searchFrom = index + 1
        }

        if (lower.startsWith(q)) score += 20
        return score
    }

    private fun isWordStart(text: String, index: Int): Boolean {
        if (index == 0) return true
        val prev = text[index - 1]
        val cur = text[index]
        return !prev.isLetterOrDigit() || (prev.isLowerCase() && cur.isUpperCase())
    }
}
