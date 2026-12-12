package com.kl3jvi.animity.ui.activities.player

import com.kl3jvi.animity.domain.model.SubtitleFormat
import java.util.Locale

internal const val MAX_SUBTITLE_BYTES = 8L * 1024 * 1024

internal fun toWebVtt(input: String, format: SubtitleFormat): String {
    val text = input.trimStart('\uFEFF')
    if (format == SubtitleFormat.VTT) return text
    val cues = when (format) {
        SubtitleFormat.ASS -> assCues(text)
        SubtitleFormat.SRT -> srtCues(text)
        SubtitleFormat.VTT -> error("WebVTT needs no conversion")
    }
    return buildString {
        append("WEBVTT\n\n")
        for (cue in cues.distinct().sortedBy { it.start }) {
            appendLine("${cue.start.vttTime()} --> ${cue.end.vttTime()}")
            appendLine(cue.text)
            appendLine()
        }
    }
}

private data class TextCue(val start: Long, val end: Long, val text: String)

private val assOverrides = Regex("""\{[^}]*\}""")
private val assDrawing = Regex("""\\p[1-9]\d*(?!\d)""")
private val srtTags = Regex("""&lt;(/?[ibu])&gt;""", RegexOption.IGNORE_CASE)
private val timestamp = Regex("""(\d{1,4}):(\d{2}):(\d{2})[.,](\d{2,3})""")

private fun assCues(text: String): List<TextCue> = buildList {
    var columns = emptyList<String>()
    var inEvents = false
    for (line in text.lineSequence().map(String::trim)) {
        if (line.startsWith('[')) {
            inEvents = line.equals("[Events]", ignoreCase = true)
            continue
        }
        if (!inEvents) continue
        if (line.startsWith("Format:", ignoreCase = true)) {
            columns = line.substringAfter(':').split(',').map { it.trim().lowercase() }
        }
        if (!line.startsWith("Dialogue:", ignoreCase = true) || columns.lastOrNull() != "text") continue
        val values = line.substringAfter(':').split(',', limit = columns.size)
        val dialogue = values.getOrNull(columns.lastIndex) ?: continue
        if (assDrawing.containsMatchIn(dialogue)) continue
        val start = values.getOrNull(columns.indexOf("start"))?.let(::parseTime) ?: continue
        val end = values.getOrNull(columns.indexOf("end"))?.let(::parseTime) ?: continue
        val caption = assOverrides.replace(dialogue, "")
            .replace("\\N", "\n").replace("\\n", "\n").replace("\\h", "\u00A0").escapedCue()
        if (end > start && caption.isNotBlank()) add(TextCue(start, end, caption))
    }
}

private fun srtCues(text: String): List<TextCue> = text
    .replace("\r\n", "\n").replace('\r', '\n').split(Regex("\\n[ \\t]*\\n"))
    .mapNotNull { block ->
        val lines = block.trim().lines()
        val timeLine = lines.indexOfFirst { " --> " in it }
        if (timeLine < 0) return@mapNotNull null
        val times = timestamp.findAll(lines[timeLine]).mapNotNull { parseTime(it.value) }.toList()
        if (times.size != 2 || times[1] <= times[0]) return@mapNotNull null
        val caption = lines.drop(timeLine + 1).joinToString("\n").escapedCue()
        val styledCaption = srtTags.replace(caption) {
            "<${it.groupValues[1].lowercase()}>"
        }
        TextCue(times[0], times[1], styledCaption)
    }

private fun parseTime(value: String): Long? {
    val parts = timestamp.matchEntire(value.trim())?.groupValues ?: return null
    return ((parts[1].toLong() * 60 + parts[2].toInt()) * 60 + parts[3].toInt()) * 1_000 +
        parts[4].padEnd(3, '0').toInt()
}

private fun Long.vttTime(): String =
    String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", this / 3_600_000, this / 60_000 % 60, this / 1_000 % 60, this % 1_000)

private fun String.escapedCue(): String =
    lineSequence().filter(String::isNotBlank).joinToString("\n")
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
