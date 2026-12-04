package es.ebano.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.exp

/**
 * Barra de evaluación vertical: blanco abajo, negro arriba.
 * La altura del blanco sale de la probabilidad de ganar, no de los centipeones en crudo.
 */
class EvalBarView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** Centipeones desde el punto de vista de las blancas. */
    var cp: Int = 0
        set(valor) {
            field = valor
            invalidate()
        }

    var sinDatos: Boolean = false
        set(valor) {
            field = valor
            invalidate()
        }

    private val blanco = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF2F2F0") }
    private val negro = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF1C1C22") }
    private val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF33333C")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val radio = 6f

        canvas.drawRoundRect(0f, 0f, w, h, radio, radio, negro)
        if (sinDatos) {
            canvas.drawRoundRect(0f, 0f, w, h, radio, radio, borde)
            return
        }
        val proporcion = 50 + 50 * (2 / (1 + exp(-0.00368208 * cp.coerceIn(-1200, 1200))) - 1)
        val altoBlanco = (h * (proporcion / 100.0)).toFloat()
        canvas.drawRoundRect(0f, h - altoBlanco, w, h, radio, radio, blanco)
        // línea de medio
        canvas.drawRect(0f, h / 2f - 1f, w, h / 2f + 1f, borde)
        canvas.drawRoundRect(0f, 0f, w, h, radio, radio, borde)
    }
}
