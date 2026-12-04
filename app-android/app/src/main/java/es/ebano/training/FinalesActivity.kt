package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Practicar posiciones: primero montar la tuya, y debajo los finales de listudy.org
 * con la misma organización — categorías que se despliegan y, dentro, las posiciones.
 */
class FinalesActivity : Activity() {

    private lateinit var contenedor: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_finales)
        contenedor = findViewById(R.id.lista)
        findViewById<Button>(R.id.btnMontar).setOnClickListener {
            startActivity(Intent(this, EditorActivity::class.java))
        }
        pintar()
    }

    private fun pintar() {
        contenedor.removeAllViews()

        // los 10 de siempre, primero
        val clasicos = Ejercicios.finales(this)
        if (clasicos.isNotEmpty()) {
            val posiciones = clasicos.map {
                Finales.Posicion(it.nombre, it.fen, true, it.idea)
            }
            añadirCategoria(Finales.Categoria("Los de siempre", "Los finales básicos del club.", posiciones))
        }
        val categorias = Finales.categorias(this)
        categorias.forEach { añadirCategoria(it) }

        if (categorias.isEmpty() && clasicos.isEmpty()) {
            contenedor.addView(TextView(this).apply {
                text = "No hay finales cargados."
                setTextColor(getColor(R.color.texto_suave))
                textSize = 13f
            })
        }
    }

    private fun añadirCategoria(cat: Finales.Categoria) {
        val cabecera = LinearLayout(this)
        cabecera.orientation = LinearLayout.HORIZONTAL
        cabecera.gravity = Gravity.CENTER_VERTICAL
        cabecera.setPadding(dp(10), dp(12), dp(10), dp(12))
        cabecera.setBackgroundColor(getColor(R.color.superficie))

        val titulo = TextView(this)
        titulo.text = cat.nombre
        titulo.setTextColor(getColor(R.color.texto))
        titulo.textSize = 15f
        titulo.setTypeface(null, Typeface.BOLD)
        titulo.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        cabecera.addView(titulo)

        val cuerpo = LinearLayout(this)
        cuerpo.orientation = LinearLayout.VERTICAL
        cuerpo.visibility = View.GONE

        cat.posiciones.forEach { p ->
            cuerpo.addView(TextView(this).apply {
                text = "   " + p.nombre + (if (p.ganan) "" else "  ·  tablas")
                setTextColor(getColor(R.color.texto))
                textSize = 13f
                setPadding(dp(10), dp(11), dp(10), dp(11))
                setOnClickListener { elegir(p) }
            })
            cuerpo.addView(View(this).apply {
                setBackgroundColor(getColor(R.color.borde))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
            })
        }

        val cuenta = TextView(this)
        cuenta.text = "${cat.posiciones.size}  ▾"
        cuenta.setTextColor(getColor(R.color.acento))
        cuenta.textSize = 13f
        cabecera.addView(cuenta)

        cabecera.setOnClickListener {
            val abrir = cuerpo.visibility != View.VISIBLE
            cuerpo.visibility = if (abrir) View.VISIBLE else View.GONE
            cuenta.text = "${cat.posiciones.size}  " + (if (abrir) "▴" else "▾")
        }

        contenedor.addView(cabecera)
        contenedor.addView(cuerpo)
        contenedor.addView(View(this).apply {
            setBackgroundColor(getColor(R.color.borde))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        })
    }

    private fun elegir(p: Finales.Posicion) {
        AlertDialog.Builder(this)
            .setTitle(p.nombre)
            .setMessage(p.idea)
            .setPositiveButton(R.string.jugar_contra_motor) { _, _ ->
                val i = Intent(this, JugarActivity::class.java)
                i.putExtra("fen", p.fen)
                i.putExtra("titulo", p.nombre)
                // en los finales se juega contra el motor, que no regala nada
                i.putExtra("oponente", "stockfish")
                startActivity(i)
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
