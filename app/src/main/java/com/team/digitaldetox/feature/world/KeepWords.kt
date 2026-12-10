package com.team.digitaldetox.feature.world

/**
 * Lets [text] wrap only at spaces. Android breaks Korean between any two letters, so a long line
 * could end in the middle of a word ("기지개|를"). A word joiner (U+2060, not drawn) between the
 * letters of each word tells the line breaker not to break there. Works on every Android version.
 */
internal fun keepWords(text: String): String = buildString(text.length * 2) {
    text.forEachIndexed { i, c ->
        if (i > 0 && !c.isWhitespace() && !text[i - 1].isWhitespace()) append(WordJoiner)
        append(c)
    }
}

private const val WordJoiner = '\u2060'
