package es.ebano.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Gráfica de evaluación como la del informe de Lichess: la probabilidad de ganar de las blancas
 * a lo largo de la partida, con el área clara cuando va ganando el blanco, oscura cuando el negro,
 * y las tres fases separadas por líneas verticales con su nombre.
 */
class GraficaEvalView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    /** Probabilidad de ganar de las blancas (0 a 100) en cada posición: [0] = la inicial. */
    var puntos: List<Double> = emptyList()
        set(valor) {
            field = valor
            invalidate()
        }

    /** Ply donde empieza el medio juego y donde empieza el final (1..n), o 0 si no hay. */
    var medio: Int = 0
        set(valor) {
            field = valor
            invalidate()
        }

    var final: Int = 0
        set(valor) {
            field = valor
            invalidate()
        }

    /** Al tocar una jugada de la gráfica. */
    var alTocar: ((Int) -> Unit)? = null

    private val densidad = resources.displayMetrics.density

    private val fondo = Paint().apply { color = Color.parseColor("#FF121216") }
    private val claro = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#33FFFFFF") }
    private val oscuro = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F2050507") }
    private val lineaCentral = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF3A3A44")
        strokeWidth = 1f * densidad
    }
    private val curva = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFD9782B")
        strokeWidth = 2.2f * densidad
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val separador = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF6A6A76")
        strokeWidth = 1f * densidad
        style = Paint.Style.STROKE
    }
    private val rotulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFB9B9C4")
        textSize = 10f * densidad
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, fondo)
        if (puntos.size < 2) return

        val margen = 6f * densidad
        val arriba = margen + 12f * densidad     // deja hueco para los nombres de las fases
        val abajo = h - margen
        val alto = (abajo - arriba).coerceAtLeast(1f)

        fun x(i: Int): Float = margen + (w - 2 * margen) * i / (puntos.size - 1).toFloat()
        fun y(win: Double): Float = arriba + (1.0 - win.coerceIn(0.0, 100.0) / 100.0).toFloat() * alto

        val yMedio = y(50.0)
        canvas.drawLine(margen, yMedio, w - margen, yMedio, lineaCentral)

        // área: lo que está por encima de la mitad es ventaja blanca (claro), por debajo negra (oscuro)
        val areaArriba = Path().apply {
            moveTo(x(0), yMedio)
            for (i in puntos.indices) lineTo(x(i), y(puntos[i]))
            lineTo(x(puntos.size - 1), yMedio)
            close()
        }
        val areaAbajo = Path().apply {
            moveTo(x(0), yMedio)
            for (i in puntos.indices) lineTo(x(i), y(puntos[i]))
            lineTo(x(puntos.size - 1), yMedio)
            close()
        }
        canvas.save()
        canvas.clipRect(0f, 0f, w, yMedio)
        canvas.drawPath(areaArriba, claro)
        canvas.restore()
        canvas.save()
        canvas.clipRect(0f, yMedio, w, h)
        canvas.drawPath(areaAbajo, oscuro)
        canvas.restore()

        // la curva
        val linea = Path().apply {
            moveTo(x(0), y(puntos[0]))
            for (i in 1 until puntos.size) lineTo(x(i), y(puntos[i]))
        }
        canvas.drawPath(linea, curva)

        // separadores de fase: apertura | medio juego | final
        val n = puntos.size - 1
        val corteMedio = if (medio in 1..n) medio else 0
        val corteFinal = if (final in 1..n) final else 0
        if (corteMedio > 0) rotuloGirar(canvas, "Medio juego", x(corteMedio) + 3f * densidad)
        if (corteFinal > 0) rotuloGirar(canvas, "Final", x(corteFinal) + 3f * densidad)
        rotuloGirar(canvas, "Apertura", margen + 3f * densidad)
    }

    private fun rotuloGirar(canvas: Canvas, texto: String, x: Float) {
        if (x < 0 || x > width) return
        canvas.drawLine(x, 0f, x, height.toFloat(), separador)
        canvas.save()
        canvas.rotate(-90f, x + 2f * densidad, 2f * densidad)
        canvas.drawText(texto, x + 2f * densidad, 2f * densidad + rotulo.textSize, rotulo)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (puntos.size < 2) return false
        if (event.action == MotionEvent.ACTION_UP) {
            val margen = 6f * densidad
            val n = puntos.size - 1
            val rel = ((event.x - margen) / (width - 2 * margen)).coerceIn(0f, 1f)
            alTocar?.invoke((rel * n).toInt().coerceIn(0, n))
        }
        return true
    }
}
