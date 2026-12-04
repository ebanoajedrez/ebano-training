package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors

/** Diálogo de descarga con barra de progreso, compartido por modelos y red de Stockfish. */
object DescargaUI {

    fun descargar(actividad: Activity, remoto: Modelos.Remoto, alTerminar: (File?) -> Unit) {
        val caja = LinearLayout(actividad).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 8)
        }
        val texto = TextView(actividad).apply {
            text = "0 %"
            setTextColor(Color.parseColor("#FFEDEDF2"))
            textSize = 13f
        }
        val barra = ProgressBar(actividad, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        caja.addView(texto)
        caja.addView(barra)

        var cancelar = false
        val dialogo = AlertDialog.Builder(actividad)
            .setTitle("Descargando ${remoto.nombre}")
            .setMessage("Se baja una sola vez; después todo funciona sin conexión.")
            .setView(caja)
            .setCancelable(false)
            .setNegativeButton("Cancelar") { _, _ -> cancelar = true }
            .create()
        dialogo.show()

        val destino = File(Modelos.carpeta(actividad), remoto.archivo)
        Executors.newSingleThreadExecutor().execute {
            val fichero = Descargas.descargar(
                remoto.url, destino, remoto.bytes,
                progreso = { hecho, total ->
                    val pct = if (total > 0) ((hecho * 100) / total).toInt() else 0
                    actividad.runOnUiThread {
                        barra.progress = pct
                        texto.text = "$pct % · ${hecho / (1024 * 1024)} de ${total / (1024 * 1024)} MB"
                    }
                },
                cancelado = { cancelar }
            )
            val bueno = if (fichero == null) null else {
                val huella = Descargas.sha256(fichero)
                if (remoto.sha256.isNotEmpty() && huella.isNotEmpty() && huella != remoto.sha256) {
                    fichero.delete()
                    null
                } else fichero
            }
            actividad.runOnUiThread {
                dialogo.dismiss()
                if (bueno == null) {
                    android.widget.Toast.makeText(
                        actividad,
                        "No se pudo descargar. Comprueba la conexión e inténtalo otra vez.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
                alTerminar(bueno)
            }
        }
    }
}
