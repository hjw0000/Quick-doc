package com.local.docquicksearch

object KoreanChosung {
    private val CHOSUNG_LIST = charArrayOf(
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
        'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    )

    fun extract(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '가'..'힣') {
                val idx = (ch.code - 0xAC00) / (21 * 28)
                sb.append(CHOSUNG_LIST[idx])
            } else {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun isChosungOnly(token: String): Boolean {
        if (token.isEmpty()) return false
        for (ch in token) {
            if (ch !in 'ㄱ'..'ㅎ') return false
        }
        return true
    }
}
