package es.ebano.training

/**
 * Jugadas con las figurinas en los textos (informes, pistas). Delega en Notacion, que distingue
 * piezas blancas (♘) de negras (♞). El PGN que se guarda sigue en letras.
 */
object Simbolos {

    fun san(jugada: String, negrasJuegan: Boolean = false): String =
        Notacion.figurina(jugada, !negrasJuegan)
}
