package es.ebano.training

import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.style.CharacterStyle
import com.github.bhlangonijr.chesslib.Side

/** Marca de una jugada dentro del texto: guarda su nodo para poder tocarla o mantenerla pulsada. */
class SpanJugada(val nodo: Partida.Nodo, val esActual: Boolean) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) {
        tp.color = if (esActual) 0xFFC8A24A.toInt() else 0xFFEDEDF2.toInt()
        tp.isFakeBoldText = esActual
    }
}

/**
 * La partida entera como texto con variantes (como el movetext del PGN pero con figurinas),
 * cada jugada enlazada a su nodo del árbol.
 */
object ListaJugadas {

    fun construir(partida: Partida, marcas: Map<Partida.Nodo, String> = emptyMap()): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        partida.raiz.hijos.firstOrNull()?.let { escribir(partida, it, sb, true, false, marcas) }
        return sb
    }

    private fun escribir(
        partida: Partida,
        nodo: Partida.Nodo,
        sb: SpannableStringBuilder,
        inicioDeLinea: Boolean,
        esVariante: Boolean,
        marcas: Map<Partida.Nodo, String> = emptyMap()
    ) {
        var n: Partida.Nodo? = nodo
        var primero = inicioDeLinea
        var primeraDeVariante = esVariante
        while (n != null) {
            if (n.color == Side.WHITE) sb.append("${n.numero}. ")
            else if (primero) sb.append("${n.numero}... ")

            val texto = Notacion.figurina(n.san, n.color == Side.WHITE)
            val desde = sb.length
            sb.append(texto)
            sb.setSpan(
                SpanJugada(n, n === partida.actual),
                desde, sb.length, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            // la marca del análisis (!!, !, ??...) va pegada a la jugada, como en Lichess
            marcas[n]?.let { if (it.isNotEmpty()) sb.append(it) }
            sb.append(' ')
            primero = false

            if (!primeraDeVariante) {
                val padre = n.padre!!
                val siguiente = padre.hijos.indexOf(n) + 1
                for (i in siguiente until padre.hijos.size) {
                    while (sb.isNotEmpty() && sb[sb.length - 1] == ' ') sb.delete(sb.length - 1, sb.length)
                    sb.append(" (")
                    escribir(partida, padre.hijos[i], sb, true, true, marcas)
                    while (sb.isNotEmpty() && sb[sb.length - 1] == ' ') sb.delete(sb.length - 1, sb.length)
                    sb.append(") ")
                    primero = true
                }
            }
            primeraDeVariante = false
            n = n.hijos.firstOrNull()
        }
    }
}
