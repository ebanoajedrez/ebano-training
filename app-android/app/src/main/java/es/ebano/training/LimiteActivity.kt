package es.ebano.training

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView

/**
 * Pantalla del descanso: aparece al llevar una hora con la app. Se puede seguir cinco minutos más
 * (dos veces como mucho), pero lo que se propone es parar y hacer otra cosa.
 */
class LimiteActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_limite)

        val hoy = Progreso.hoy(this)
        findViewById<TextView>(R.id.restante).text = buildString {
            append("Hoy llevas ${hoy.minutos} minutos. ")
            if (hoy.caballo) append("Caballo del día conseguido 🐴")
            else append("Peones de hoy: ${hoy.peones} de 3")
        }

        findViewById<Button>(R.id.btnDescansar).setOnClickListener {
            finishAffinity()
        }

        val cinco = findViewById<Button>(R.id.btnCincoMinutos)
        if (hoy.extras >= Progreso.EXTRAS_MAXIMOS) {
            cinco.visibility = View.GONE
        } else {
            cinco.text = "Cinco minutos más (queda ${Progreso.EXTRAS_MAXIMOS - hoy.extras})"
            cinco.setOnClickListener {
                if (Progreso.darExtra(this)) {
                    Sesion.reiniciarAviso()
                    finish()
                } else {
                    cinco.visibility = View.GONE
                }
            }
        }
    }

    @Deprecated("API antigua a propósito: sin AndroidX")
    override fun onBackPressed() {
        // no se puede esquivar con «atrás»: o se descansa o se piden cinco minutos
    }
}
