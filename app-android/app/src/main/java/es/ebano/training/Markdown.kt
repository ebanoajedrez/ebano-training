package es.ebano.training

import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan

/** Pinta el informe (markdown sencillo) para que se lea bien en pantalla. */
object Markdown {

    fun bonito(texto: String): SpannableStringBuilder {
        val salida = SpannableStringBuilder()
        for (linea in texto.split("\n")) {
            val limpia = linea.trimEnd()
            when {
                limpia.startsWith("### ") -> {
                    val ini = salida.length
                    salida.append(limpia.removePrefix("### ")).append('\n')
                    salida.setSpan(StyleSpan(Typeface.BOLD), ini, salida.length - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    salida.setSpan(RelativeSizeSpan(1.05f), ini, salida.length - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                limpia.startsWith("## ") -> {
                    salida.append('\n')
                    val ini = salida.length
                    salida.append(limpia.removePrefix("## ").uppercase()).append('\n')
                    salida.setSpan(StyleSpan(Typeface.BOLD), ini, salida.length - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    salida.setSpan(ForegroundColorSpan(Color.parseColor("#FFC8A24A")),
                        ini, salida.length - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                limpia.startsWith("# ") -> {
                    val ini = salida.length
                    salida.append(limpia.removePrefix("# ")).append('\n')
                    salida.setSpan(StyleSpan(Typeface.BOLD), ini, salida.length - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    salida.setSpan(RelativeSizeSpan(1.3f), ini, salida.length - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                limpia.startsWith("|") -> {
                    // fila de tabla: se aplana a "a · b · c"
                    val celdas = limpia.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                    if (celdas.all { it.matches(Regex("-+")) }) {
                        // línea separadora: se ignora
                    } else {
                        salida.append(celdas.joinToString("  ·  ")).append('\n')
                    }
                }
                limpia == "---" -> salida.append("\n")
                else -> salida.append(linea).append('\n')
            }
        }
        negritas(salida)
        cursivas(salida)
        return salida
    }

    /** Quita los asteriscos simples de *cursiva* (sin cambiar el estilo). */
    private fun cursivas(sb: SpannableStringBuilder) {
        val patron = Regex("\\*(.+?)\\*")
        var i = 0
        while (i < sb.length) {
            val m = patron.find(sb.substring(i)) ?: break
            val ini = i + m.range.first
            val fin = i + m.range.last + 1
            sb.replace(ini, fin, m.groupValues[1])
            sb.setSpan(StyleSpan(Typeface.ITALIC), ini, ini + m.groupValues[1].length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            i = ini + m.groupValues[1].length
        }
    }

    /** Convierte **texto** en negrita, dentro de lo que ya hay. */
    private fun negritas(sb: SpannableStringBuilder) {
        val patron = Regex("\\*\\*(.+?)\\*\\*")
        var i = 0
        while (i < sb.length) {
            val resto = sb.substring(i)
            val m = patron.find(resto) ?: break
            val ini = i + m.range.first
            val fin = i + m.range.last + 1
            sb.replace(ini, fin, m.groupValues[1])
            sb.setSpan(StyleSpan(Typeface.BOLD), ini, ini + m.groupValues[1].length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            i = ini + m.groupValues[1].length
        }
    }
}
