package es.ebano.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Gráfica de evaluación como la del informe de Lichess: la probabilidad de ganar de las blancas
 * a lo largo de la partida, con el área clara cuando va ganando el blanco, oscura cuando el negro,
 * una barra arriba con las fases (A · Apertura | M · Medio juego | F · Final) y líneas que las cortan.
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
        color = Color.parseColor("#66FFFFFF")
        strokeWidth = 1f * densidad
        style = Paint.Style.STROKE
    }
    private val barraFase = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rotulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEDEDF2")
        textSize = 10f * densidad
        typeface = Typeface.DEFAULT_BOLD
    }

    private class Tramo(
        val desde: Int, val hasta: Int, val letra: String, val nombre: String, val color: Int
    )

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, fondo)
        if (puntos.size < 2) return

        val margen = 6f * densidad
        val altoBarra = 17f * densidad
        val yBarra = 3f * densidad
        val n = puntos.size - 1

        fun x(i: Int): Float = margen + (w - 2 * margen) * i / n.toFloat()

        // ---- barra de fases: A · Apertura | M · Medio juego | F · Final ----
        val corteMedio = if (medio in 1 until n) medio else 0
        val corteFinal = if (final in 1..n && final > corteMedio) final else 0
        val b1 = if (corteMedio > 0) corteMedio - 1 else n
        val b2 = if (corteFinal > 0) corteFinal - 1 else n
        val tramos = listOf(
            Tramo(0, b1, "A", "Apertura", Color.parseColor("#FF3F4C63")),
            Tramo(b1, b2, "M", "Medio juego", Color.parseColor("#FF4E4636")),
            Tramo(b2, n, "F", "Final", Color.parseColor("#FF37503F"))
        ).filter { it.hasta > it.desde }

        for (t in tramos) {
            val xl = x(t.desde) + 1f * densidad
            val xr = x(t.hasta) - 1f * densidad
            if (xr <= xl) continue
            barraFase.color = t.color
            canvas.drawRoundRect(RectF(xl, yBarra, xr, yBarra + altoBarra), 3f * densidad, 3f * densidad, barraFase)
            // rótulo: «A · Apertura» si cabe; si no, solo la letra
            val completo = "${t.letra} · ${t.nombre}"
            val anchoCompleto = rotulo.measureText(completo)
            val centroY = yBarra + altoBarra / 2f - (rotulo.descent() + rotulo.ascent()) / 2f
            when {
                xr - xl > anchoCompleto + 10f * densidad ->
                    canvas.drawText(completo, xl + 5f * densidad, centroY, rotulo)
                xr - xl > rotulo.measureText(t.letra) + 8f * densidad ->
                    canvas.drawText(t.letra, (xl + xr) / 2f - rotulo.measureText(t.letra) / 2f, centroY, rotulo)
            }
        }

        // ---- zona de la curva ----
        val arriba = yBarra + altoBarra + 5f * densidad
        val abajo = h - margen
        val alto = (abajo - arriba).coerceAtLeast(1f)
        fun y(win: Double): Float = arriba + (1.0 - win.coerceIn(0.0, 100.0) / 100.0).toFloat() * alto

        val yMedio = y(50.0)
        canvas.drawLine(margen, yMedio, w - margen, yMedio, lineaCentral)

        // separadores de fase en la curva
        if (b1 in 1 until n) canvas.drawLine(x(b1), arriba, x(b1), abajo, separador)
        if (b2 in 1 until n) canvas.drawLine(x(b2), arriba, x(b2), abajo, separador)

        // área: lo que está por encima de la mitad es ventaja blanca (claro), por debajo negra (oscuro)
        val area = Path().apply {
            moveTo(x(0), yMedio)
            for (i in puntos.indices) lineTo(x(i), y(puntos[i]))
            lineTo(x(n), yMedio)
            close()
        }
        canvas.save()
        canvas.clipRect(0f, arriba, w, yMedio)
        canvas.drawPath(area, claro)
        canvas.restore()
        canvas.save()
        canvas.clipRect(0f, yMedio, w, abajo)
        canvas.drawPath(area, oscuro)
        canvas.restore()

        // la curva
        val linea = Path().apply {
            moveTo(x(0), y(puntos[0]))
            for (i in 1 until puntos.size) lineTo(x(i), y(puntos[i]))
        }
        canvas.drawPath(linea, curva)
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
