package dev.hy320.launcher

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.ViewGroup.MarginLayoutParams
import androidx.recyclerview.widget.RecyclerView

/**
 * Lista da tela inicial. Os apps somem aos poucos embaixo, antes do dock, em vez
 * de passar por trás dele. Como o fundo já é liso, parece que se desfazem no vidro.
 */
class FadingGrid @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : RecyclerView(context, attrs) {

    // O Android aplica o esmaecido no limite do padding; aqui ele vai até a borda da lista
    override fun isPaddingOffsetRequired() = true
    override fun getLeftPaddingOffset() = -paddingLeft
    override fun getRightPaddingOffset() = paddingRight
    override fun getTopPaddingOffset() = -paddingTop
    override fun getBottomPaddingOffset() = paddingBottom

    override fun getTopFadingEdgeStrength() = 0f

    /** Vai sumindo junto com o fim da rolagem, para não apagar de repente na última fileira. */
    override fun getBottomFadingEdgeStrength(): Float {
        if (!canScrollVertically(1)) return 0f
        val last = getChildAt(childCount - 1) ?: return 0f
        if (getChildAdapterPosition(last) < (adapter?.itemCount ?: 0) - 1) return 1f
        val margin = (last.layoutParams as MarginLayoutParams).bottomMargin
        val left = last.bottom + margin - (height - paddingBottom)
        return (left / verticalFadingEdgeLength.toFloat()).coerceIn(0f, 1f)
    }

    // A tela permite desenhar fora dos limites (brilho do foco); a lista não pode passar do seu fim
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        clipBounds = Rect(0, 0, w, h)
    }
}
