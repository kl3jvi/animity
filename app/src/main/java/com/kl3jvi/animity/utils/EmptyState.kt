package com.kl3jvi.animity.utils

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.kl3jvi.animity.databinding.ViewEmptyStateBinding

/** Shows the shared empty/error message (view_empty_state.xml), or hides it when [show] is false. */
fun ViewEmptyStateBinding.show(
    show: Boolean,
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes message: Int? = null,
) {
    root.isVisible = show
    if (!show) return
    emptyIcon.setImageResource(icon)
    emptyTitle.setText(title)
    emptyMessage.isVisible = message != null
    message?.let(emptyMessage::setText)
}
