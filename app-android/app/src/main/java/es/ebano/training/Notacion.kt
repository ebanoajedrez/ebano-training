package es.ebano.training

/**
 * Notación algebraica con símbolos de pieza (figurinas) para mostrar en pantalla.
 * El PGN que se guarda y se comparte sigue usando letras (N, B, R, Q, K), como manda el estándar.
 */
object Notacion {

    private val BLANCAS = mapOf('K' to '♔', 'Q' to '♕', 'R' to '♖', 'B' to '♗', 'N' to '♘')
    private val NEGRAS = mapOf('K' to '♚', 'Q' to '♛', 'R' to '♜', 'B' to '♝', 'N' to '♞')

    fun figurina(san: String, blancas: Boolean): String {
        if (san.isEmpty()) return san
        val tabla = if (blancas) BLANCAS else NEGRAS
        var texto = san
        tabla[texto[0]]?.let { texto = it + texto.substring(1) }
        val igual = texto.indexOf('=')
        if (igual in 0 until texto.length - 1) {
            tabla[texto[igual + 1]]?.let {
                texto = texto.substring(0, igual + 1) + it + texto.substring(igual + 2)
            }
        }
        return texto
    }

    /** Lista de jugadas en figurinas, con el número de jugada delante de cada blanca. */
    fun linea(jugadas: List<String>, porLinea: Int = 3): String {
        val sb = StringBuilder()
        var parejas = 0
        jugadas.forEachIndexed { i, san ->
            if (i % 2 == 0) {
                if (i > 0 && parejas % porLinea == 0) sb.append('\n')
                sb.append("${i / 2 + 1}. ")
                parejas++
            }
            sb.append(figurina(san, i % 2 == 0)).append(' ')
        }
        return sb.toString().trim()
    }
}
