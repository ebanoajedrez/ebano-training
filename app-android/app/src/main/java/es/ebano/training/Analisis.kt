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
        val precisionUsuario: Double = 0.0,
        // --- estadísticas al estilo de Lichess ---
        val exactitudBlancas: Double = 0.0,
        val exactitudNegras: Double = 0.0,
        val acplBlancas: Int = 0,          // pérdida media en centipeones
        val acplNegras: Int = 0,
        val faseMedio: Int? = null,        // ply en el que empieza el medio juego
        val faseFinal: Int? = null,        // ply en el que empieza el final
        val exactitudFaseBlancas: Map<String, Double> = emptyMap(),
        val exactitudFaseNegras: Map<String, Double> = emptyMap()
    )

    /**
     * Lo mismo que hace Lichess en su informe (scalachess/Divider y lila/AccuracyPercent):
     *  - Divide la partida en apertura / medio juego / final por lo que hay en el tablero.
     *  - Exactitud global = media entre la media ponderada por volatilidad y la media armónica.
     *  - Pérdida media en centipeones (ACPL) con las evaluaciones limitadas a ±10 peones.
     */
    object Metricas {

        /** Rasgos del tablero que usa Lichess para separar las fases. */
        data class Rasgo(val mayoresYMenores: Int, val traseraVacia: Boolean, val mezcla: Int)

        data class Division(val medio: Int?, val final: Int?)

        fun rasgo(t: Board): Rasgo {
            var mm = 0
            var traseraBlanca = 0
            var traseraNegra = 0
            for (sq in Square.values()) {
                if (sq == Square.NONE) continue
                val p = t.getPiece(sq) ?: continue
                if (p == Piece.NONE) continue
                val tipo = p.pieceType
                if (tipo != PieceType.PAWN && tipo != PieceType.KING) mm++
                if (sq.rank == com.github.bhlangonijr.chesslib.Rank.RANK_1 && p.pieceSide == Side.WHITE) traseraBlanca++
                if (sq.rank == com.github.bhlangonijr.chesslib.Rank.RANK_8 && p.pieceSide == Side.BLACK) traseraNegra++
            }
            return Rasgo(mm, traseraBlanca < 4 || traseraNegra < 4, mezcla(t))
        }

        /** Peones repartidos de cualquier manera (calco de mixedness de scalachess). */
        private fun mezcla(t: Board): Int {
            var acc = 0
            for (y in 0..6) {
                for (x in 0..6) {
                    var w = 0
                    var b = 0
                    for (dy in 0..1) for (dx in 0..1) {
                        val casilla = Square.values()[((y + dy) * 8) + (x + dx)]
                        val p = t.getPiece(casilla) ?: continue
                        if (p == Piece.NONE) continue
                        if (p.pieceSide == Side.WHITE) w++ else b++
                    }
                    acc += puntuacion(y + 1, w, b)
                }
            }
            return acc
        }

        private fun puntuacion(y: Int, white: Int, black: Int): Int = when (white) {
            0 -> when (black) {
                1 -> 1 + y
                2 -> if (y < 6) 2 + (6 - y) else 0
                3 -> if (y < 7) 3 + (7 - y) else 0
                4 -> if (y < 7) 3 + (7 - y) else 0
                else -> 0
            }
            1 -> when (black) {
                0 -> 1 + (8 - y)
                1 -> 5 + Math.abs(4 - y)
                2 -> 4 + (7 - y)
                3 -> 5 + (7 - y)
                else -> 0
            }
            2 -> when (black) {
                0 -> if (y > 2) 2 + (y - 2) else 0
                1 -> 4 + (y - 1)
                2 -> 7
                else -> 0
            }
            3 -> when (black) {
                0 -> if (y > 1) 3 + (y - 1) else 0
                1 -> 5 + (y - 1)
                else -> 0
            }
            4 -> when (black) {
                0 -> if (y > 1) 3 + (y - 1) else 0
                else -> 0
            }
            else -> 0
        }

        /** Índices en plies (1..n) donde empiezan el medio juego y el final, o null si no llegan. */
        fun dividir(rasgos: List<Rasgo>): Division {
            val iMedio = rasgos.indexOfFirst { it.mayoresYMenores <= 10 || it.traseraVacia || it.mezcla > 150 }
            if (iMedio < 0) return Division(null, null)
            val iFinal = rasgos.indexOfFirst { it.mayoresYMenores <= 6 }
            val medio = iMedio + 1
            val fin = if (iFinal >= 0 && iFinal + 1 > medio) iFinal + 1 else null
            return Division(medio, fin)
        }

        fun fase(ply: Int, d: Division): String = when {
            d.medio == null -> "apertura"          // la partida no llegó a salir de la apertura
            ply < d.medio -> "apertura"
            d.final != null && ply >= d.final -> "final"
            else -> "medio juego"
        }

        /**
         * Exactitud de un bando al estilo de Lichess: media entre la media ponderada por lo que
         * se movía la evaluación alrededor de cada jugada y la media armónica de las jugadas.
         * [ganancias] son las probabilidades de ganar de las blancas en cada posición (0 = inicial).
         */
        fun exactitud(colores: List<Side>, ganancias: List<Double>, lado: Side): Double? {
            val n = colores.size
            if (n == 0 || ganancias.size != n + 1) return null
            val ventana = ((ganancias.size - 1) / 10).coerceIn(2, 8).coerceAtMost(ganancias.size)
            val relleno = (minOf(ventana, ganancias.size) - 2).coerceAtLeast(0)
            val primera = ganancias.take(ventana)
            val ventanas = ArrayList<List<Double>>()
            repeat(relleno) { ventanas.add(primera) }
            for (i in 0..ganancias.size - ventana) ventanas.add(ganancias.subList(i, i + ventana))
            val pesos = DoubleArray(n) { i ->
                desviacion(ventanas.getOrElse(i) { primera }).coerceIn(0.5, 12.0)
            }

            val exactitudes = ArrayList<Double>()
            val conPeso = ArrayList<Double>()
            for (i in 0 until n) {
                if (colores[i] != lado) continue
                val antes = ganancias[i]
                val despues = ganancias[i + 1]
                val perdida = if (lado == Side.WHITE) antes - despues else despues - antes
                exactitudes.add(precision(perdida))
                conPeso.add(precision(perdida) * pesos[i])
            }
            if (exactitudes.isEmpty()) return null
            val sumaPesos = pesos.sumOf { it } // solo para dimensión
            val totalPeso = (0 until n).filter { colores[it] == lado }.sumOf { pesos[it] }
            val ponderada = if (totalPeso > 0) conPeso.sum() / totalPeso else exactitudes.average()
            val armónica = armonica(exactitudes)
            return ((ponderada + armónica) / 2).coerceIn(0.0, 100.0)
        }

        private fun armonica(v: List<Double>): Double {
            val validas = v.filter { it > 0 }
            if (validas.isEmpty()) return 0.0
            return validas.size / validas.sumOf { 1.0 / it }
        }

        private fun desviacion(v: List<Double>): Double {
            if (v.size < 2) return 0.0
            val m = v.average()
            return Math.sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
        }

        /** Pérdida media en centipeones de un bando (ACPL), como Lichess. */
        fun acpl(cps: List<Int>, colores: List<Side>, lado: Side): Int {
            if (cps.size != colores.size + 1) return 0
            val diffs = ArrayList<Int>()
            for (i in colores.indices) {
                if (colores[i] != lado) continue
                val a = cps[i].coerceIn(-1000, 1000)
                val b = cps[i + 1].coerceIn(-1000, 1000)
                val perdida = if (lado == Side.WHITE) a - b else b - a
                diffs.add(perdida.coerceAtLeast(0))
            }
            return if (diffs.isEmpty()) 0 else Math.round(diffs.average()).toInt()
        }
    }

    fun ejecutar(progreso: (Int, Int) -> Unit = { _, _ -> }): Resultado {
        val linea = partida.lineaPrincipal
        val total = linea.size
        val jugadas = ArrayList<Eval>()
        val evaluaciones = ArrayList<Int>()
        val delUsuario = ArrayList<Eval>()
        val rasgos = ArrayList<Metricas.Rasgo>()

        // centipeones de la posición, desde el punto de vista del ALUMNO
        var cpUsuario: Int? = null
        var evalInicial = 0
        // si la primera jugada es del rival, la posición inicial se evalúa una vez
        if (linea.isNotEmpty() && linea.first().color != bandoUsuario) {
            val ev = motor.evaluar(partida.inicio)
            cpUsuario = cpDesde(ev, bandoUsuario)      // el motor da centipeones de las blancas
            evalInicial = fromWhite(cpUsuario, bandoUsuario)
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
                rasgos.add(Metricas.rasgo(tablero))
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

            if (i == 0) evalInicial = fromWhite(cpPv1, bandoUsuario)

            val cpAntesBlancas = fromWhite(cpPv1, bandoUsuario)
            val uciHecha = nodo.jugada?.toString() ?: ""
            val esPv1 = pv1?.mejor != null && pv1.mejor == uciHecha
            val esPv2 = pv2?.mejor != null && pv2.mejor == uciHecha

            val antesBoard = Board().apply { loadFromFen(tablero.fen) }
            val fenAntes = antesBoard.fen
            val materialAntes = materialDe(tablero, bandoUsuario)
            tablero.doMove(nodo.jugada!!)
            rasgos.add(Metricas.rasgo(tablero))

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

        // ---- fases al estilo de Lichess: apertura / medio juego / final ----
        val division = Metricas.dividir(rasgos)
        for (k in jugadas.indices) {
            val nueva = Metricas.fase(k + 1, division)
            if (nueva != jugadas[k].fase) jugadas[k] = jugadas[k].copy(fase = nueva)
        }

        val blancas = jugadas.filter { it.color == Side.WHITE }
        val negras = jugadas.filter { it.color == Side.BLACK }
        fun media(l: List<Eval>) = if (l.isEmpty()) 0.0 else l.sumOf { it.precision } / l.size

        val colores = jugadas.map { it.color }
        val cps = ArrayList<Int>()
        cps.add(evalInicial)
        cps.addAll(evaluaciones.take(jugadas.size))
        while (cps.size < jugadas.size + 1) cps.add(cps.lastOrNull() ?: 0)
        val ganancias = cps.map { ganancia(it) }

        val exactitudB = Metricas.exactitud(colores, ganancias, Side.WHITE)
        val exactitudN = Metricas.exactitud(colores, ganancias, Side.BLACK)
        val exactitudU = Metricas.exactitud(colores, ganancias, bandoUsuario)

        // exactitud por fase (solo si la partida tiene medio juego, como hace Lichess)
        val porFaseB = HashMap<String, Double>()
        val porFaseN = HashMap<String, Double>()
        if (division.medio != null) {
            for (f in listOf("apertura", "medio juego", "final")) {
                val idx = jugadas.indices.filter { jugadas[it].fase == f }
                if (idx.isEmpty()) continue
                val desde = idx.first()
                val hasta = idx.last() + 1
                val coloresFase = colores.subList(desde, hasta)
                val ganFase = ganancias.subList(desde, hasta + 1)
                Metricas.exactitud(coloresFase, ganFase, Side.WHITE)?.let { porFaseB[f] = it }
                Metricas.exactitud(coloresFase, ganFase, Side.BLACK)?.let { porFaseN[f] = it }
            }
        }

        return Resultado(
            jugadas = jugadas,
            evaluaciones = evaluaciones,
            evalInicial = evalInicial,
            precisionBlancas = exactitudB ?: media(blancas),
            precisionNegras = exactitudN ?: media(negras),
            bandoUsuario = bandoUsuario,
            precisionUsuario = exactitudU ?: media(delUsuario),
            exactitudBlancas = exactitudB ?: media(blancas),
            exactitudNegras = exactitudN ?: media(negras),
            acplBlancas = Metricas.acpl(cps, colores, Side.WHITE),
            acplNegras = Metricas.acpl(cps, colores, Side.BLACK),
            faseMedio = division.medio,
            faseFinal = division.final,
            exactitudFaseBlancas = porFaseB,
            exactitudFaseNegras = porFaseN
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

        /** Exactamente la de Lichess (AccuracyPercent.scala): el +1 es el bonus por incertidumbre. */
        fun precision(pierde: Double): Double {
            if (pierde <= 0.0) return 100.0
            val a = 103.1668100711649 * exp(-0.04354415386753951 * pierde) - 3.166924740191411 + 1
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
