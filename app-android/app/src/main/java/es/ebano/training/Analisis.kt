package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList
import kotlin.math.exp

/**
 * Análisis de una partida con Stockfish.
 *
 * Regla de oro: **solo se evalúa al alumno**. Las jugadas de Maia, Stockfish o el rival no se evalúan,
 * no llevan marca y no entran en la precisión; solo sirven para colocar el tablero.
 *
 * Para las jugadas del alumno se piden las dos mejores (MultiPV = 2): así se sabe si era la única
 * buena, cuánto se separa de la segunda y si la jugada es un acierto de verdad o una simple captura.
 */
class Analisis(
    private val partida: Partida,
    private val motor: MotorStockfish,
    private val bandoUsuario: Side = Side.WHITE
) {

    data class Eval(
        val numero: Int,
        val color: Side,
        val san: String,
        val fase: String,
        val ganAntes: Double,
        val ganDespues: Double,
        val pierde: Double,
        val precision: Double,
        val clasificacion: String,
        val mejor: String?,
        val cpAntes: Int,
        val cpDespues: Int,
        /** Jugadas para el mate (negativo si es mate contra quien mueve); null si no hay mate. */
        val mate: Int? = null,
        val motivo: String?,
        /** Marca: ??, ?, ?!, !, !!, !? (vacío si no lleva). Solo en las jugadas del alumno. */
        val marca: String = "",
        /** Los hechos de la jugada, en frases cortas. */
        val detalle: String = "",
        /** Casilla de destino de la jugada (para la insignia sobre la pieza). */
        val destino: Square? = null,
        /** false en las jugadas del rival, que no se evalúan. */
        val esUsuario: Boolean = true
    )

    data class Resultado(
        val jugadas: List<Eval>,
        val evaluaciones: List<Int>,       // centipeones tras cada jugada, desde el punto de vista de las blancas
        val evalInicial: Int,
        val precisionBlancas: Double,
        val precisionNegras: Double,
        val bandoUsuario: Side = Side.WHITE,
        val precisionUsuario: Double = 0.0
    )

    fun ejecutar(progreso: (Int, Int) -> Unit = { _, _ -> }): Resultado {
        val linea = partida.lineaPrincipal
        val total = linea.size
        val jugadas = ArrayList<Eval>()
        val evaluaciones = ArrayList<Int>()
        val delUsuario = ArrayList<Eval>()

        // centipeones de la posición, desde el punto de vista del ALUMNO
        var cpUsuario: Int? = null
        var evalInicial = 0
        // si la primera jugada es del rival, la posición inicial se evalúa una vez
        if (linea.isNotEmpty() && linea.first().color != bandoUsuario) {
            val ev = motor.evaluar(partida.inicio)
            cpUsuario = cpDesde(ev, bandoUsuario)      // el motor da centipeones de las blancas
            evalInicial = fromWhite(cpUsuario, bandoUsuario)
            evaluaciones.add(evalInicial)
        }

        for ((i, nodo) in linea.withIndex()) {
            progreso(i, total)
            val tablero = tableroAntes(nodo)
            val esUsuario = nodo.color == bandoUsuario

            if (!esUsuario) {
                // jugada del rival: cuenta para la BARRA (se evalúa la posición a la que llega),
                // pero no lleva nota, ni marca, ni entra en la precisión del alumno
                val cpAntes = cpUsuario ?: 0
                tablero.doMove(nodo.jugada!!)
                val cpDespues = when {
                    tablero.isMated -> if (tablero.sideToMove == bandoUsuario) -MATE else MATE
                    tablero.isDraw || tablero.isStaleMate -> 0
                    else -> cpDesde(motor.evaluar(tablero.fen), bandoUsuario)
                }
                cpUsuario = cpDespues
                evaluaciones.add(fromWhite(cpDespues, bandoUsuario))
                // para el rival, lo que pierde es lo que el alumno gana
                val perdida = (cpDespues - cpAntes).coerceAtLeast(0).toDouble()
                // la precisión de Lichess se mide en puntos de probabilidad, no en centipeones
                // desde el punto de vista del RIVAL (-cp, porque cpAntes/cpDespues son del alumno)
                val perdidaWin = (ganancia(-cpAntes) - ganancia(-cpDespues)).coerceAtLeast(0.0)
                jugadas.add(
                    Eval(
                        numero = nodo.numero, color = nodo.color, san = nodo.san,
                        fase = fase(tablero, i),
                        ganAntes = ganancia(fromWhite(cpAntes, bandoUsuario)),
                        ganDespues = ganancia(fromWhite(cpDespues, bandoUsuario)),
                        pierde = perdida, precision = precision(perdidaWin),
                        clasificacion = "", mejor = null,
                        cpAntes = fromWhite(cpAntes, bandoUsuario),
                        cpDespues = fromWhite(cpDespues, bandoUsuario),
                        mate = null, motivo = null,
                        marca = "", detalle = "", destino = nodo.jugada?.to, esUsuario = false
                    )
                )
                continue
            }

            // ---- jugada del alumno: las dos mejores jugadas de la posición de antes ----
            val lista = try {
                motor.evaluarMultiPv(tablero.fen, 2)
            } catch (e: Exception) {
                listOf(motor.evaluar(tablero.fen))
            }
            val pv1 = lista.getOrNull(0)
            val pv2 = lista.getOrNull(1)
            val cpPv1 = pv1?.let { cpDesde(it, bandoUsuario) } ?: (cpUsuario ?: 0)
            val cpPv2 = pv2?.let { cpDesde(it, bandoUsuario) }
            cpUsuario = cpPv1

            if (i == 0) {
                evalInicial = fromWhite(cpPv1, bandoUsuario)
                if (evaluaciones.isEmpty()) evaluaciones.add(evalInicial)
            }

            val cpAntesBlancas = fromWhite(cpPv1, bandoUsuario)
            val uciHecha = nodo.jugada?.toString() ?: ""
            val esPv1 = pv1?.mejor != null && pv1.mejor == uciHecha
            val esPv2 = pv2?.mejor != null && pv2.mejor == uciHecha

            val antesBoard = Board().apply { loadFromFen(tablero.fen) }
            val fenAntes = antesBoard.fen
            val materialAntes = materialDe(tablero, bandoUsuario)
            tablero.doMove(nodo.jugada!!)

            // ---- nota de después: sin llamar al motor si la jugada era de las dos mejores ----
            val cpDespues: Int = when {
                tablero.isMated -> if (tablero.sideToMove == bandoUsuario) -MATE else MATE
                tablero.isDraw || tablero.isStaleMate -> 0
                esPv1 -> cpPv1
                esPv2 && cpPv2 != null -> cpPv2
                else -> cpDesde(motor.evaluar(tablero.fen), bandoUsuario)
            }
            cpUsuario = cpDespues
            evaluaciones.add(fromWhite(cpDespues, bandoUsuario))

            val materialDespues = materialDe(tablero, bandoUsuario)
            val sacrificio = materialDespues < materialAntes - 100

            val perdida = (cpPv1 - cpDespues).coerceAtLeast(0).toDouble()
            val unicaLegal = antesBoard.legalMoves().size <= 1
            val movRival = nodo.padre?.jugada
            val recaptura = movRival != null && nodo.jugada!!.to == movRival.to &&
                antesBoard.getPiece(nodo.jugada!!.to) != Piece.NONE
            val capturaColgada = !recaptura && capturaSimple(antesBoard, nodo.jugada!!) && !sacrificio

            val juicio = juzgar(
                cpPv1 = cpPv1, cpPv2 = cpPv2, cpDespues = cpDespues, numero = nodo.numero,
                unicaLegal = unicaLegal, recaptura = recaptura, capturaColgada = capturaColgada,
                sacrificio = sacrificio
            )

            val ganAntes = ganancia(cpAntesBlancas)
            val ganDespues = ganancia(fromWhite(cpDespues, bandoUsuario))
            // puntos de probabilidad perdidos: es lo que come la fórmula de precisión
            // ojo: se mide con los centipeones del ALUMNO, no de las blancas (con negras, al revés)
            val perdidaWin = (ganancia(cpPv1) - ganancia(cpDespues)).coerceAtLeast(0.0)
            // el SAN de la mejor jugada se lee en la posición de ANTES de mover
            val mejor = pv1?.mejor?.let { uciASan(fenAntes, it) }
            val motivo = motivoDe(tablero, pv1?.respuesta, nodo.jugada!!, cpDespues)
            val detalle = try {
                Explicar.comentario(antesBoard, nodo.jugada!!, tablero, mejor, juicio.clasificacion)
            } catch (e: Exception) {
                ""
            }

            val eval = Eval(
                numero = nodo.numero,
                color = nodo.color,
                san = nodo.san,
                fase = fase(tablero, i),
                ganAntes = ganAntes,
                ganDespues = ganDespues,
                pierde = perdida,
                precision = precision(perdidaWin),
                clasificacion = juicio.clasificacion,
                mejor = mejor,
                cpAntes = cpAntesBlancas,
                cpDespues = fromWhite(cpDespues, bandoUsuario),
                // el mate, contado desde el lado del alumno (igual que cpAntes/cpDespues)
                mate = pv1?.mate?.let { if (bandoUsuario == Side.WHITE) it else -it },
                motivo = motivo,
                marca = juicio.marca,
                detalle = detalle,
                destino = nodo.jugada!!.to,
                esUsuario = true
            )
            jugadas.add(eval)
            delUsuario.add(eval)
        }
        progreso(total, total)

        // la barra necesita una nota por media jugada; el último tramo del rival se rellena con la última
        while (evaluaciones.size < linea.size) evaluaciones.add(evaluaciones.lastOrNull() ?: 0)

        val blancas = jugadas.filter { it.color == Side.WHITE }
        val negras = jugadas.filter { it.color == Side.BLACK }
        fun media(l: List<Eval>) = if (l.isEmpty()) 0.0 else l.sumOf { it.precision } / l.size

        return Resultado(
            jugadas = jugadas,
            evaluaciones = evaluaciones,
            evalInicial = evalInicial,
            precisionBlancas = media(blancas),
            precisionNegras = media(negras),
            bandoUsuario = bandoUsuario,
            precisionUsuario = media(delUsuario)
        )
    }

    private fun fromWhite(cpUsuario: Int, lado: Side): Int =
        if (lado == Side.WHITE) cpUsuario else -cpUsuario

    private fun tableroAntes(nodo: Partida.Nodo): Board {
        // la partida puede empezar en una posición montada (FEN), no siempre en la inicial
        val t = Board().apply { loadFromFen(partida.inicio) }
        partida.camino(nodo).dropLast(1).forEach { t.doMove(it.jugada!!) }
        return t
    }

    private fun fase(tablero: Board, indice: Int): String {
        if (tablero.moveCounter * 2 < 24) return "apertura"
        val piezas = tablero.boardToArray().count { it != Piece.NONE }
        val damas = tablero.boardToArray().count { it.pieceType == PieceType.QUEEN }
        return if (piezas <= 12 || (damas == 0 && piezas <= 16)) "final" else "medio juego"
    }

    /** Material del alumno menos el del rival, en centipeones (reyes fuera). */
    private fun materialDe(board: Board, lado: Side): Int {
        var mio = 0
        var suyo = 0
        for (sq in Square.values()) {
            if (sq == Square.NONE) continue
            val p = board.getPiece(sq) ?: continue
            if (p == Piece.NONE) continue
            val v = when (p.pieceType) {
                PieceType.PAWN -> 100
                PieceType.KNIGHT, PieceType.BISHOP -> 300
                PieceType.ROOK -> 500
                PieceType.QUEEN -> 900
                else -> 0
            }
            if (p.pieceSide == lado) mio += v else suyo += v
        }
        return mio - suyo
    }

    /** Captura de una pieza de 3 puntos o más que estaba sin defensa. */
    private fun capturaSimple(antes: Board, jugada: Move): Boolean {
        val presa = antes.getPiece(jugada.to) ?: Piece.NONE
        if (presa == Piece.NONE || presa.pieceSide == antes.sideToMove) return false
        val valor = when (presa.pieceType) {
            PieceType.KNIGHT, PieceType.BISHOP -> 300
            PieceType.ROOK -> 500
            PieceType.QUEEN -> 900
            else -> 0
        }
        if (valor < 300) return false
        // si después de la captura el rival puede recapturar allí, la pieza no estaba colgada
        val copia = Board().apply { loadFromFen(antes.fen) }
        return try {
            copia.doMove(jugada)
            copia.legalMoves().none { it.to == jugada.to }
        } catch (e: Exception) {
            false
        }
    }

    private fun motivoDe(tablero: Board, respuesta: String?, jugada: Move, cpDespues: Int): String? {
        if (respuesta == null) return null
        return try {
            val r = uciAMovimiento(respuesta) ?: return null
            val san = uciASan(tablero.fen, respuesta)
                ?.let { Simbolos.san(it, tablero.sideToMove == Side.BLACK) } ?: respuesta
            val pieza = tablero.getPiece(r.to) ?: Piece.NONE
            if (pieza != Piece.NONE && pieza.pieceType != PieceType.KING) {
                val valor = when (pieza.pieceType) {
                    PieceType.PAWN -> 1
                    PieceType.KNIGHT, PieceType.BISHOP -> 3
                    PieceType.ROOK -> 5
                    PieceType.QUEEN -> 9
                    else -> 0
                }
                if (r.to == jugada.to) "la pieza que acabas de mover se quedó sin defensa" +
                    " ($san la captura, $valor puntos)"
                else "había una captura a mano: $san"
            } else if (cpDespues <= -9000) {
                "la posición entraba en mate forzado"
            } else null
        } catch (e: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------- juicios

    data class Juicio(val clasificacion: String, val marca: String)

    companion object {

        const val MATE = 10000

        fun ganancia(cp: Int): Double {
            val c = cp.coerceIn(-1000, 1000)
            return 50 + 50 * (2 / (1 + exp(-0.00368208 * c)) - 1)
        }

        fun precision(pierde: Double): Double {
            val a = 103.1668 * exp(-0.04354 * pierde.coerceAtLeast(0.0)) - 3.1669
            return a.coerceIn(0.0, 100.0)
        }

        /** Centipeones desde el punto de vista de un bando, con el mate convertido en ±10000. */
        fun cpDesde(ev: MotorStockfish.Evaluacion?, lado: Side): Int {
            if (ev == null) return 0
            val m = ev.mate
            if (m != null) {
                val v = if (m > 0) (MATE - m * 10).coerceAtLeast(9000)
                else (-MATE - m * 10).coerceAtMost(-9000)
                return if (lado == Side.WHITE) v else -v
            }
            val cp = ev.cp ?: 0
            return if (lado == Side.WHITE) cp else -cp
        }

        /**
         * Cómo se juzga una jugada del alumno. Todo en centipeones desde SU punto de vista.
         *
         * Errores: ?? tres peones o tirar una ganada o entrar en mate; ? 1,5-2,99; ?! 0,8-1,49.
         * Aciertos: !! brillante (con sacrificio), ! gran jugada, !? defensa tenaz; y nunca premia lo
         * obvio (única jugada legal, recaptura, capturar una pieza colgada).
         */
        fun juzgar(
            cpPv1: Int,
            cpPv2: Int?,
            cpDespues: Int,
            numero: Int,
            unicaLegal: Boolean,
            recaptura: Boolean,
            capturaColgada: Boolean,
            sacrificio: Boolean
        ): Juicio {
            val perdida = (cpPv1 - cpDespues).coerceAtLeast(0)
            val brecha = if (cpPv2 != null) cpPv1 - cpPv2 else 0

            // 1) posiciones ya decididas: no se regañan
            val muyPerdida = cpPv1 <= -350 && !(cpPv1 > -9000 && cpDespues <= -9960)
            val sigueGanando = cpPv1 >= 350 && cpDespues >= 250
            val mateCambiado = cpPv1 >= 9000 && cpDespues >= 350
            if (muyPerdida || sigueGanando || mateCambiado) return Juicio("buena", "")

            // 2) errores
            if (perdida >= 300 ||
                (cpPv1 > -9000 && cpDespues <= -9000) ||
                (cpPv1 >= 350 && cpDespues <= 50)
            ) return Juicio("error grave", "??")
            if (perdida >= 150) return Juicio("error", "?")
            if (perdida >= 80) return Juicio("imprecisión", "?!")

            // 3) aciertos: solo si no es algo obvio
            val obvio = unicaLegal || recaptura || capturaColgada || (numero <= 4 && cpDespues < 300)
            if (!obvio && cpPv2 != null && perdida <= 25) {
                if (perdida <= 20 && cpDespues >= -50 && brecha >= 150 && sacrificio) {
                    return Juicio("brillante", "!!")
                }
                val remate = cpDespues >= 300 && cpPv2 <= 130 && brecha >= 150
                val unicaBuena = cpDespues >= -100 && cpDespues <= 299 && brecha >= 150
                val salvacion = cpDespues in -250..-101 && cpPv2 <= -400
                if (remate || unicaBuena || salvacion) return Juicio("gran jugada", "!")
                if (cpPv1 in -350..-150 && perdida <= 15 && brecha >= 100) {
                    return Juicio("defensa tenaz", "!?")
                }
            }
            return Juicio("buena", "")
        }

        fun uciAMovimiento(uci: String): Move? {
            return try {
                if (uci.length < 4) return null
                val desde = Square.fromValue(uci.substring(0, 2).uppercase())
                val hasta = Square.fromValue(uci.substring(2, 4).uppercase())
                if (desde == Square.NONE || hasta == Square.NONE) return null
                // quién corona lo dice la fila de llegada: las negras llegan a la primera fila
                val blancas = hasta.rank != com.github.bhlangonijr.chesslib.Rank.RANK_1
                val promo = if (uci.length > 4) {
                    when (uci[4].lowercaseChar()) {
                        'q' -> if (blancas) Piece.WHITE_QUEEN else Piece.BLACK_QUEEN
                        'r' -> if (blancas) Piece.WHITE_ROOK else Piece.BLACK_ROOK
                        'b' -> if (blancas) Piece.WHITE_BISHOP else Piece.BLACK_BISHOP
                        else -> if (blancas) Piece.WHITE_KNIGHT else Piece.BLACK_KNIGHT
                    }
                } else Piece.NONE
                Move(desde, hasta, promo)
            } catch (e: Exception) {
                null
            }
        }

        fun uciASan(fen: String, uci: String): String? {
            return try {
                val m = uciAMovimiento(uci) ?: return null
                MoveList(fen).apply { add(m) }.toSanArray().firstOrNull()
            } catch (e: Exception) {
                null
            }
        }
    }
}
