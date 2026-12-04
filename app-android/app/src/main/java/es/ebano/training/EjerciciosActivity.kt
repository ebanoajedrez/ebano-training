package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Ejercicios por tipo: primero los mates en 1, 2, 3, 4 y 5; luego los patrones de mate,
 * después la táctica y los finales. Todo sale de la biblioteca importada; si no está,
 * de los paquetes que vienen dentro del APK. Arriba, el botón para importarla.
 */
class EjerciciosActivity : Activity() {

    private lateinit var contenedor: LinearLayout
    private lateinit var cuenta: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ejercicios)
        contenedor = findViewById(R.id.lista)
        cuenta = findViewById(R.id.cuenta)
        pintar()
    }

    private fun pintar() {
        contenedor.removeAllViews()
        val conBiblioteca = Biblioteca.existe(this) && Biblioteca.cuantas(this) > 0
        if (conBiblioteca) {
            cuenta.text = "${Biblioteca.cuantas(this)} posiciones · elige el tipo de ejercicio"
            val temas = Biblioteca.temas(this)

            seccion("MATES")
            listOf("mateIn1", "mateIn2", "mateIn3", "mateIn4", "mateIn5").forEach { t ->
                val cuantos = temas.firstOrNull { it.first == t }?.second ?: 0
                if (cuantos > 0) fila(Biblioteca.nombre(t), "$cuantos posiciones", t)
            }

            val patrones = temas
                .filter {
                    it.first !in setOf("mateIn1", "mateIn2", "mateIn3", "mateIn4", "mateIn5", "mate") &&
                        Biblioteca.grupo(it.first) == "Mates"
                }
                .sortedBy { Biblioteca.nombre(it.first) }
            if (patrones.isNotEmpty()) {
                seccion("PATRONES DE MATE")
                patrones.forEach { fila(Biblioteca.nombre(it.first), "${it.second} posiciones", it.first) }
            }

            val tactica = temas.filter { Biblioteca.grupo(it.first) == "Táctica" }
                .sortedByDescending { it.second }
            if (tactica.isNotEmpty()) {
                seccion("TÁCTICA")
                tactica.forEach { fila(Biblioteca.nombre(it.first), "${it.second} posiciones", it.first) }
            }

            val finales = temas.filter { Biblioteca.grupo(it.first) == "Finales" }
                .sortedByDescending { it.second }
            if (finales.isNotEmpty()) {
                seccion("FINALES EN EJERCICIO")
                finales.forEach { fila(Biblioteca.nombre(it.first), "${it.second} posiciones", it.first) }
            }
        } else {
            cuenta.text = "Los paquetes que vienen dentro de la app. " +
                "Con la biblioteca importada salen todos los tipos."
            seccion("MATES")
            paquete("mate1", "Mate en 1")
            paquete("mate2", "Mate en 2")
            paquete("mate3", "Mate en 3")
            seccion("TÁCTICA")
            paquete("patrones", "Patrones de mate")
            paquete("tactica", "Táctica")
        }

        seccion("FINALES DE VERDAD")
        val cuantosFinales = Finales.cuantas(this) + Ejercicios.finales(this).size
        filaAccion("Finales típicos · $cuantosFinales", "Jugar contra el motor desde la posición") {
            startActivity(Intent(this, FinalesActivity::class.java))
        }
    }

    // ---------- piezas de la pantalla ----------

    private fun seccion(titulo: String) {
        contenedor.addView(TextView(this).apply {
            text = titulo
            setTextColor(getColor(R.color.acento))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(4), dp(18), dp(4), dp(6))
        })
    }

    private fun fila(titulo: String, pie: String, tema: String) {
        filaAccion(titulo, pie) { elegirNivel(tema, titulo) }
    }

    private fun paquete(paquete: String, titulo: String) {
        val cuantos = Ejercicios.puzzles(this, paquete).size
        if (cuantos == 0) return
        filaAccion(titulo, "$cuantos posiciones") {
            startActivity(Intent(this, PracticaActivity::class.java).putExtra("paquete", paquete))
        }
    }

    private fun filaAccion(titulo: String, pie: String, alTocar: () -> Unit) {
        val caja = LinearLayout(this)
        caja.orientation = LinearLayout.HORIZONTAL
        caja.setPadding(dp(10), dp(12), dp(10), dp(12))
        caja.setBackgroundColor(getColor(R.color.superficie))

        val textos = LinearLayout(this)
        textos.orientation = LinearLayout.VERTICAL
        textos.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        textos.addView(TextView(this).apply {
            text = titulo
            setTextColor(getColor(R.color.texto))
            textSize = 15f
        })
        textos.addView(TextView(this).apply {
            text = pie
            setTextColor(getColor(R.color.texto_suave))
            textSize = 11f
        })
        caja.addView(textos)
        caja.addView(TextView(this).apply {
            text = "›"
            setTextColor(getColor(R.color.acento))
            textSize = 18f
        })

        caja.setOnClickListener { alTocar() }
        contenedor.addView(caja)
        contenedor.addView(View(this).apply {
            setBackgroundColor(getColor(R.color.borde))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        })
    }

    private fun elegirNivel(tema: String, titulo: String) {
        val opciones = arrayOf(
            "Todas las dificultades", "Fácil (menos de 1200)",
            "Medio (1200-1900)", "Difícil (más de 1900)"
        )
        val valores = arrayOf("todas", "facil", "medio", "dificil")
        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setItems(opciones) { _, i ->
                startActivity(
                    Intent(this, PracticaActivity::class.java)
                        .putExtra("dbTema", tema)
                        .putExtra("dbDif", valores[i])
                )
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
