package com.kl3jvi.animity.ui.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import com.kl3jvi.animity.R

/** Text drawn as a grey outline over a dark fill, for the big rank numbers in the Top 10 row. */
class OutlineTextView
@JvmOverloads
constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {
    private val strokeColor = ContextCompat.getColor(context, R.color.rank_stroke)
    private val fillColor = ContextCompat.getColor(context, R.color.colorPrimary)
    private val strokePx = 2.5f * resources.displayMetrics.density

    // Draws the layout twice with the shared TextPaint; setTextColor() here would invalidate in a loop.
    override fun onDraw(canvas: Canvas) {
        val textLayout = layout ?: return super.onDraw(canvas)
        canvas.save()
        canvas.translate(compoundPaddingLeft.toFloat(), extendedPaddingTop.toFloat())
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        textLayout.draw(canvas)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokePx
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = strokeColor
        textLayout.draw(canvas)
        paint.style = Paint.Style.FILL
        canvas.restore()
    }
}
