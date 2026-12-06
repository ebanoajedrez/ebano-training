package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/**
 * La ventana que sale cuando se gana un peón, el caballo del día o una estrella:
 * dibujo grande, qué has conseguido y una frase para seguir.
 */
object Premios {

    fun mostrar(actividad: Activity, premio: Progreso.Premio?) {
        if (premio == null) return
        val hoy = Progreso.hoy(actividad)

        val (dibujo, titulo, texto) = when (premio) {
            Progreso.Premio.PEON -> Triple(
                "♟",
                "¡Peón conseguido!",
                "Llevas ${hoy.peones} de 3 peones hoy.\n" + siguientePaso(hoy)
            )
            Progreso.Premio.CABALLO -> Triple(
                "🐴",
                "¡Caballo del día!",
                "Los tres peones de hoy son tuyos: +5 EBANELO.\n" +
                    "Ya llevas ${Progreso.racha(actividad)} días seguidos entrenando. " +
                    "Con tres días te llevas la estrella."
            )
            Progreso.Premio.ESTRELLA -> Triple(
                "⭐",
                "¡Estrella!",
                "${Progreso.racha(actividad)} días seguidos con caballo: +25 EBANELO.\n" +
                    "Esto ya es constancia de verdad."
            )
        }

        val caja = LinearLayout(actividad).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 36, 48, 12)
        }
        caja.addView(TextView(actividad).apply {
            text = dibujo
            textSize = 64f
            gravity = Gravity.CENTER
        })
        caja.addView(TextView(actividad).apply {
            text = titulo
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#C8A24A"))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        })
        caja.addView(TextView(actividad).apply {
            text = texto
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        })
        caja.addView(TextView(actividad).apply {
            text = "${Progreso.ebanelo(actividad)} EBANELO"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        })

        AlertDialog.Builder(actividad)
            .setView(caja)
            .setPositiveButton("Seguir") { _, _ -> }
            .show()
    }

    private fun siguientePaso(hoy: Progreso.Dia): String = when {
        hoy.peones == 1 -> "Te faltan dos para el caballo del día."
        hoy.peones == 2 -> "Solo uno más para el caballo del día."
        else -> "¡A por el caballo del día!"
    }
}
