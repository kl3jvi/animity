package com.kl3jvi.animity.ui.activities.player

import com.kl3jvi.animity.domain.model.SubtitleFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleWebVttTest {
    @Test
    fun keepsDialogueAndSkipsAssVectorDrawings() {
        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Text
            Dialogue: 0,0:00:02.30,0:00:04.25,Default,{\p1}m 0 0 l 20 20{\p0}
            Dialogue: 0,0:00:02.30,0:00:04.25,Default,{\i1}Part one, continued.\NPart two.
            Dialogue: 0,0:00:02.30,0:00:04.25,Default,{\i1}Part one, continued.\NPart two.
        """.trimIndent()

        assertEquals(
            "WEBVTT\n\n00:00:02.300 --> 00:00:04.250\nPart one, continued.\nPart two.\n\n",
            toWebVtt(ass, SubtitleFormat.ASS),
        )
    }
}
