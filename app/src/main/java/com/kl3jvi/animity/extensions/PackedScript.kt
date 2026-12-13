package com.kl3jvi.animity.extensions

/**
 * Reverses Dean Edwards' JavaScript packer, which many video players use to hide their
 * configuration. A packed script looks like
 *
 * ```
 * eval(function(p,a,c,k,e,d){...}('0 1=\'2\';',62,3,'var|a|hello'.split('|'),0,{}))
 * ```
 *
 * The payload `p` has every word replaced by its index in the word list `k`, written in base
 * `a` with the digits 0-9, a-z, A-Z. Unpacking puts the words back; an empty entry in `k`
 * means the token stands for itself.
 */
internal object PackedScript {
    private const val DIGITS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"

    private val packed = Regex(
        """\}\s*\(\s*(['"])((?:\\.|(?!\1)[^\\])*)\1\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(['"])((?:\\.|(?!\5)[^\\])*)\5\s*\.split\(\s*['"]\|['"]\s*\)""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val word = Regex("""\b\w+\b""")

    /** The unpacked source, or null when [code] is not a packed script. */
    fun unpack(code: String?): String? {
        if (code == null || !code.contains("eval(function(p,a,c,k,e,")) return null
        val match = packed.find(code) ?: return null
        val payload = unescape(match.groupValues[2])
        val radix = match.groupValues[3].toIntOrNull()?.takeIf { it in 2..DIGITS.length } ?: return null
        val words = unescape(match.groupValues[6]).split('|')
        return word.replace(payload) { token ->
            val index = decode(token.value, radix)
            words.getOrNull(index ?: -1)?.takeIf(String::isNotEmpty) ?: token.value
        }
    }

    /** [token] read as a base-[radix] number, or null if it is not one. */
    private fun decode(token: String, radix: Int): Int? {
        var value = 0L
        for (char in token) {
            val digit = DIGITS.indexOf(char)
            if (digit !in 0 until radix) return null
            value = value * radix + digit
            if (value > Int.MAX_VALUE) return null
        }
        return value.toInt()
    }

    /** The text of a JavaScript string literal's body. */
    private fun unescape(body: String): String = buildString(body.length) {
        var i = 0
        while (i < body.length) {
            val char = body[i]
            if (char == '\\' && i + 1 < body.length) {
                append(
                    when (val next = body[i + 1]) {
                        'n' -> '\n'
                        'r' -> '\r'
                        't' -> '\t'
                        else -> next
                    },
                )
                i += 2
            } else {
                append(char)
                i++
            }
        }
    }
}
