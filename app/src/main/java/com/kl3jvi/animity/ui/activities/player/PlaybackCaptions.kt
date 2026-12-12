package com.kl3jvi.animity.ui.activities.player

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.accessibility.CaptioningManager
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import com.google.android.gms.cast.TextTrackStyle

private val captionBackground = 0xB3000000.toInt()

@OptIn(UnstableApi::class)
internal fun SubtitleView.applyPlaybackCaptionStyle() {
    setBottomPaddingFraction(0.085f)
    if (context.hasSystemCaptionSettings()) {
        setUserDefaultStyle()
        setUserDefaultTextSize()
    } else {
        setStyle(
            CaptionStyleCompat(
                Color.WHITE, captionBackground, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                Color.BLACK, Typeface.create("sans-serif-medium", Typeface.NORMAL),
            ),
        )
        setFractionalTextSize(0.046f)
    }
    setApplyEmbeddedStyles(false)
}

internal fun castCaptionStyle(context: Context): TextTrackStyle {
    if (context.hasSystemCaptionSettings()) {
        return TextTrackStyle.fromSystemSettings(context)
    }
    return TextTrackStyle().apply {
        foregroundColor = Color.WHITE
        backgroundColor = captionBackground
        edgeColor = Color.BLACK
        edgeType = TextTrackStyle.EDGE_TYPE_DROP_SHADOW
        fontGenericFamily = TextTrackStyle.FONT_FAMILY_SANS_SERIF
        fontStyle = TextTrackStyle.FONT_STYLE_NORMAL
    }
}

private fun Context.hasSystemCaptionSettings(): Boolean =
    (getSystemService(Context.CAPTIONING_SERVICE) as? CaptioningManager)?.isEnabled == true
