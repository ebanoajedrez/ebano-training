package es.ebano.training

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import java.util.concurrent.Executors

/**
 * Primera vez que se abre la app: se baja sola todo lo necesario (Maia, análisis y ejercicios)
 * con una barra de progreso. Se puede seguir sin descargar y hacerlo luego desde Ajustes.
 */
class PreparacionActivity : Activity() {

    private lateinit var tarea: TextView
    private lateinit var detalle: TextView
    private lateinit var barra: ProgressBar
    private lateinit var lista: TextView
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preparacion)
        tarea = findViewById(R.id.tarea)
        detalle = findViewById(R.id.detalle)
        barra = findViewById(R.id.barra)
        lista = findViewById(R.id.lista)

        val pendientes = Preparacion.pendientes(this)
        lista.text = "Se va a descargar: " + pendientes.joinToString(", ") +
            ".\nSon unos 300 MB en total y solo se hace una vez."

        findViewById<Button>(R.id.btnSeguir).setOnClickListener { terminar() }
        findViewById<Button>(R.id.btnEmpezar).setOnClickListener { terminar() }

        descargar()
    }

    private fun descargar() {
        val tareas = Preparacion.pendientes(this)
        if (tareas.isEmpty()) {
            terminar()
            return
        }
        tarea.text = "Empezando…"
        io.execute {
            Preparacion.ejecutar(
                this,
                progreso = { texto, hecho, total ->
                    runOnUiThread {
                        // sin el «Descargando» delante: el texto ya dice qué se está haciendo
                        tarea.text = texto
                        if (total > 0) {
                            barra.progress = (100.0 * hecho / total).toInt()
                            detalle.text = "%d de %d MB · %d %%".format(
                                hecho / 1048576, total / 1048576, (100 * hecho / total).toInt()
                            )
                        } else {
                            barra.progress = 0
                            detalle.text = "%d MB".format(hecho / 1048576)
                        }
                    }
                },
                fin = { fallos ->
                    runOnUiThread {
                        if (fallos == 0) {
                            tarea.text = "Todo listo"
                            detalle.text = "Ya se puede entrenar sin conexión."
                        } else {
                            tarea.text = "Alguna descarga no terminó"
                            detalle.text = "Revisa la conexión: puedes reintentarlo en Ajustes ⚙."
                        }
                        barra.progress = 100
                        findViewById<Button>(R.id.btnSeguir).visibility = View.GONE
                        findViewById<Button>(R.id.btnEmpezar).visibility = View.VISIBLE
                    }
                }
            )
        }
    }

    private fun terminar() {
        getSharedPreferences("ajustes", MODE_PRIVATE).edit()
            .putBoolean("preparacion_hecha", true).apply()
        finish()
    }

    @Deprecated("API antigua a propósito: sin AndroidX")
    override fun onBackPressed() {
        // no se sale a medias: o se espera o se pulsa «seguir sin descargar»
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }
}
