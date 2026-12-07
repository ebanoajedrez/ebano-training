package es.ebano.training

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/**
 * Tu progreso: EBANELO, los peones y el caballo del día, la racha y lo que has hecho estos días.
 */
class ProgresoActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_progreso)
        pintar()
    }

    override fun onResume() {
        super.onResume()
        pintar()
    }

    private fun pintar() {
        val perfil = Perfil.leer(this)
        findViewById<TextView>(R.id.nombre).text =
            if (perfil.nombre.isBlank()) "Sin nombre: ponlo en Ajustes ⚙"
            else perfil.nombre + (if (perfil.fide.isNotBlank()) " · FIDE ${perfil.fide}" else "")

        val ebanelo = Progreso.ebanelo(this)
        findViewById<TextView>(R.id.ebanelo).text = ebanelo.toString()
        findViewById<TextView>(R.id.rango).text =
            "▪ ${Progreso.rango(ebanelo)}" + if (Progreso.escudoHoy(this)) "   🛡 escudo de torneo hoy" else ""
        val maximo = Progreso.ebaneloMaximo(this)
        val estrellas = Progreso.estrellas(this)
        findViewById<TextView>(R.id.ebaneloDetalle).text =
            "máximo $maximo · $estrellas estrellas · " +
                "${Progreso.totalEjercicios(this)} ejercicios y ${Progreso.totalPartidas(this)} partidas"
        val medallas = Progreso.medallas(this)
        findViewById<TextView>(R.id.medallas).text = if (medallas.isEmpty()) {
            "Medallas: ninguna todavía (cero colgadas, maestro de torres, autocrítica)"
        } else {
            "Medallas: " + medallas.joinToString(" · ")
        }

        val hoy = Progreso.hoy(this)
        val peones = buildString {
            repeat(3) { i -> append(if (i < hoy.peones) "♟ " else "◦ ") }
        }
        findViewById<TextView>(R.id.hoyTexto).text = buildString {
            append(peones)
            append(if (hoy.caballo) "  🐴 caballo del día" else "  caballo: ${hoy.peones} de 3 peones")
            if (hoy.estrella) append("   ⭐ estrella")
            append("\n")
            append("racha: ${Progreso.racha(this@ProgresoActivity)} días seguidos con caballo")
        }
        findViewById<TextView>(R.id.hoyDetalle).text = buildString {
            append("hoy: ${hoy.ejercicios} ejercicios (${hoy.aciertos} bien) y ${hoy.partidas} partidas")
            append("\n")
            append("puntos de hoy: ${Progreso.puntosEjerciciosHoy(this@ProgresoActivity)} de " +
                "${Progreso.MAX_EJERCICIOS_DIA} en ejercicios y " +
                "${Progreso.puntosPartidasHoy(this@ProgresoActivity)} de " +
                "${Progreso.MAX_PARTIDAS_DIA} en partidas")
            append("\n")
            append("tiempo con la app: ${hoy.minutos} de ${Progreso.MINUTOS_LIMITE} minutos")
        }

        val dias = Progreso.historial(this)
        findViewById<TextView>(R.id.dias).text = if (dias.isEmpty()) {
            "Todavía no hay días apuntados."
        } else {
            dias.take(10).joinToString("\n") { d ->
                val caballo = if (d.optBoolean("caballo")) "🐴" else "  "
                "${d.optString("dia")}   $caballo   ${d.optInt("ebanelo")} EBANELO"
            }
        }
    }
}
