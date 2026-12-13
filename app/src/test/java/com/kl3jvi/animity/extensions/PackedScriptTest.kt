package com.kl3jvi.animity.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PackedScriptTest {
    private val decoder =
        "function(p,a,c,k,e,d){e=function(c){return(c<a?'':e(parseInt(c/a)))+((c=c%a)>35?String.fromCharCode(c+29):c.toString(36))};" +
            "if(!''.replace(/^/,String)){while(c--){d[e(c)]=k[c]||e(c)}k=[function(e){return d[e]}];e=function(){return'\\\\w+'};c=1};" +
            "while(c--){if(k[c]){p=p.replace(new RegExp('\\\\b'+e(c)+'\\\\b','g'),k[c])}}return p}"

    @Test
    fun unpacksThePackersOutput() {
        val code = "eval($decoder('0 1=\\'2\\';3.4(1);',10,5,'var|a|hello|console|log'.split('|'),0,{}))"
        assertEquals("var a='hello';console.log(a);", PackedScript.unpack(code))
    }

    @Test
    fun readsBase62TokensAndKeepsTokensWithEmptyWords() {
        val words = (0 until 63).map { if (it == 5) "" else "w$it" }
        // "Z" is 61 and "10" is 62 in base 62; "5" has an empty word, so it stays "5".
        val code = "eval($decoder('a Z 10 5',62,63,'${words.joinToString("|")}'.split('|'),0,{}))"
        assertEquals("w10 w61 w62 5", PackedScript.unpack(code))
    }

    @Test
    fun roundTripsAPlayerConfiguration() {
        val source = """jwplayer("vplayer").setup({sources:[{file:"https://cdn.example/v/master.m3u8"}],image:"https://cdn.example/p.jpg",width:"100%"});"""
        assertEquals(source, PackedScript.unpack(pack(source)))
    }

    @Test
    fun returnsNullForOrdinaryScripts() {
        assertNull(PackedScript.unpack("var a = 1;"))
        assertNull(PackedScript.unpack(null))
        assertNull(PackedScript.unpack("eval(function(p,a,c,k,e,d){}(broken"))
    }

    /** A minimal packer: each distinct word becomes its index in base 62, most frequent first. */
    private fun pack(source: String): String {
        val digits = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        fun encode(n: Int): String = (if (n < 62) "" else encode(n / 62)) + digits[n % 62]
        val word = Regex("""\b\w+\b""")
        val words = word.findAll(source).map { it.value }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        val payload = word.replace(source) { encode(words.indexOf(it.value)) }
            .replace("\\", "\\\\").replace("'", "\\'")
        return "eval($decoder('$payload',62,${words.size},'${words.joinToString("|")}'.split('|'),0,{}))"
    }
}
