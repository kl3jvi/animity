package com.kl3jvi.animity.ui.activities.player

import com.kl3jvi.animity.domain.model.PlaybackSource

internal fun List<PlaybackSource>.playerChoices(): Map<String, String> = buildMap {
    for (source in this@playerChoices) {
        val stream = source.displayLabel()
        var label = stream
        var number = 2
        while (label in this) label = "$stream (${number++})"
        put(label, source.url)
    }
}

internal fun PlaybackSource.displayLabel(): String {
    val provider = provider?.takeUnless { label.startsWith(it, ignoreCase = true) }
    return listOfNotNull(provider, label.takeIf(String::isNotBlank)).joinToString(" · ")
}
