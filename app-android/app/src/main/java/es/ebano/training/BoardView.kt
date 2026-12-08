package es.ebano.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.github.bhlangonijr.chesslib.File
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Rank
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import kotlin.math.hypot

/** Tablero dibujado a mano: toca origen y destino, y avisa al activity para que aplique la jugada. */
class BoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var sesion: Partida? = null
        set(value) {
            field = value
            seleccion = null
            destinos = emptySet()
            invalidate()
        }

    var girado = false
        set(value) {
            field = value
            invalidate()
        }

    /** Se llama cuando el usuario ha marcado un destino legal. */
    var alPedirJugada: ((Square, Square) -> Unit)? = null

    /** La coronación en el tablero, como en Lichess: cuatro piezas encima de la columna de destino. */
    data class Promocion(val desde: Square, val hasta: Square, val lado: com.github.bhlangonijr.chesslib.Side)

    /** Insignia de la jugada del alumno: casilla de destino y marca (!!, !, !?, ?!, ?, ??) . */
    var insigniaJugada: Pair<Square, String>? = null
        set(valor) {
            field = valor
            invalidate()
        }

    var promocion: Promocion? = null
        set(valor) {
            field = valor
            invalidate()
        }

    /** Se elige la pieza tocando su círculo: llega (desde, hasta, pieza). */
    var alElegirCorona: ((Square, Square, Piece) -> Unit)? = null

    private fun piezasDeCorona(): List<Pair<Piece, Square>> {
        val pr = promocion ?: return emptyList()
        val fila = pr.hasta.file
        val blancas = pr.lado == com.github.bhlangonijr.chesslib.Side.WHITE
        val piezas = if (blancas) listOf(
            Piece.WHITE_QUEEN, Piece.WHITE_KNIGHT, Piece.WHITE_ROOK, Piece.WHITE_BISHOP
        ) else listOf(
            Piece.BLACK_QUEEN, Piece.BLACK_KNIGHT, Piece.BLACK_ROOK, Piece.BLACK_BISHOP
        )
        // desde la última fila hacia el centro, como Lichess
        val base = if (blancas) 7 else 0
        val paso = if (blancas) -1 else 1
        return piezas.mapIndexed { i, pieza ->
            pieza to Square.encode(Rank.allRanks[(base + paso * i).coerceIn(0, 7)], fila)
        }
    }
    /** Se llama tras cambiar la selección (para repintar el estado de la app). */
    var alCambiarSeleccion: (() -> Unit)? = null

    var claro = Color.parseColor("#FFE8D6B3")
    var oscuro = Color.parseColor("#FFA97C50")
    var acento = Color.parseColor("#FFC8A24A")

    private var seleccion: Square? = null
    /** Casilla señalada por la pista (la bombilla). */
    var pista: Square? = null
        set(valor) { field = valor; invalidate() }
    private var destinos: Set<Square> = emptySet()

    /** Flechas de análisis que se dibujan con pulsación larga y arrastre. */
    private val flechas = ArrayList<Pair<Square, Square>>()
    private var flechaDesde: Square? = null
    private var flechaHasta: Square? = null
    private var pulsacionLarga = false

    /** Arrastre de una pieza con el dedo. */
    private var arrastreDesde: Square? = null
    private var arrastreEnCurso = false
    private var arrastreX = 0f
    private var arrastreY = 0f
    private var abajoX = 0f
    private var abajoY = 0f
    private val umbral: Float by lazy {
        android.view.ViewConfiguration.get(context).scaledTouchSlop * 1.5f
    }

    private val pCasilla = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pMarca = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pPunto = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pBandera = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * resources.displayMetrics.scaledDensity
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val pFlecha = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cache = HashMap<Piece, Drawable?>()
    private val caja = Rect()
    private var lado = 0f
    private val LARGO = 350L          // ms de pulsación para empezar una flecha

    val seleccionada: Square? get() = seleccion

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val ancho = MeasureSpec.getSize(widthSpec)
        val alto = if (MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED) ancho
        else MeasureSpec.getSize(heightSpec)
        val franja = (ancho * 0.055f).toInt()        // tira para letras (abajo) y números (derecha)
        var ladoCalculado = ancho - franja
        if (alto > franja) ladoCalculado = minOf(ladoCalculado, alto - franja)
        lado = ladoCalculado.coerceAtLeast(1).toFloat()
        setMeasuredDimension(lado.toInt() + franja, lado.toInt() + franja)
    }

    override fun onDraw(canvas: Canvas) {
        val celda = lado / 8f
        val s = sesion
        val ultima = s?.actual?.jugada
        val reyEnJaque = s?.board?.isKingAttacked == true

        for (fila in 0 until 8) {
            for (col in 0 until 8) {
                val x = col * celda
                val y = fila * celda
                val esClara = (fila + col) % 2 == 0
                pCasilla.color = if (esClara) claro else oscuro
                canvas.drawRect(x, y, x + celda, y + celda, pCasilla)

                val sq = casillaEn(col, fila)
                if (ultima != null && (sq == ultima.from || sq == ultima.to)) {
                    // sombreado de la última jugada, como en Lichess
                    pMarca.color = conAlfa(0xFF9BC700.toInt(), 0.42f)
                    canvas.drawRect(x, y, x + celda, y + celda, pMarca)
                }
                if (pista != null && sq == pista) {
                    pBorde.color = acento
                    pBorde.strokeWidth = celda * 0.07f
                    canvas.drawRoundRect(
                        x + celda * 0.06f, y + celda * 0.06f,
                        x + celda * 0.94f, y + celda * 0.94f, celda * 0.14f, celda * 0.14f, pBorde
                    )
                }
                if (sq == seleccion) {
                    pMarca.color = conAlfa(acento, 0.55f)
                    canvas.drawRect(x, y, x + celda, y + celda, pMarca)
                }
                if (sq in destinos) {
                    val pieza = s?.board?.getPiece(sq)
                    if (pieza != null && pieza != Piece.NONE) {
                        pMarca.color = conAlfa(acento, 0.30f)
                        canvas.drawRect(x, y, x + celda, y + celda, pMarca)
                    } else {
                        pPunto.color = conAlfa(0xFF000000.toInt(), 0.30f)
                        canvas.drawCircle(x + celda / 2f, y + celda / 2f, celda * 0.11f, pPunto)
                    }
                }
                val piezaAqui = s?.board?.getPiece(sq) ?: Piece.NONE
                if (piezaAqui != null && piezaAqui.pieceType == PieceType.KING && s != null) {
                    val mated = s.board.isMated
                    val tablas = !mated && (s.board.isDraw || s.board.isStaleMate || s.board.isInsufficientMaterial)
                    when {
                        // rey en jaque o mate: rojo
                        (reyEnJaque && piezaAqui.pieceSide == s.turno) || (mated && piezaAqui.pieceSide == s.turno) -> {
                            pMarca.color = conAlfa(0xFFD24B3F.toInt(), 0.55f)
                            canvas.drawRect(x, y, x + celda, y + celda, pMarca)
                        }
                        // rey del que gana: verde
                        mated -> {
                            pMarca.color = conAlfa(0xFF3FA34D.toInt(), 0.38f)
                            canvas.drawRect(x, y, x + celda, y + celda, pMarca)
                        }
                        // tablas: los dos en gris
                        tablas -> {
                            pMarca.color = conAlfa(0xFF9A9AA6.toInt(), 0.35f)
                            canvas.drawRect(x, y, x + celda, y + celda, pMarca)
                        }
                    }
                }
            }
        }

        // piezas
        for (fila in 0 until 8) {
            for (col in 0 until 8) {
                if (arrastreEnCurso && casillaEn(col, fila) == arrastreDesde) continue
                val pieza = piezasEdicion?.get(casillaEn(col, fila))
                    ?: sesion?.board?.getPiece(casillaEn(col, fila)) ?: continue
                if (pieza == Piece.NONE) continue
                val d = dibujable(pieza) ?: continue
                val margen = (celda * 0.06f).toInt()
                val x = (col * celda).toInt()
                val y = (fila * celda).toInt()
                caja.set(x + margen, y + margen, x + celda.toInt() - margen, y + celda.toInt() - margen)
                d.bounds = caja
                d.draw(canvas)
            }
        }

        // insignia de la jugada del alumno, en la esquina de la casilla de destino
        insigniaJugada?.let { (casilla, marca) ->
            val c = centro(casilla, celda)
            val color = when (marca) {
                "!!" -> 0xFF1BACA6
                "!" -> 0xFF2E7D32
                "!?" -> 0xFF5C6BC0
                "?!" -> 0xFFE6A100
                "?" -> 0xFFEF6C00
                else -> 0xFFC62828
            }.toInt()
            // tinte suave en toda la casilla
            pMarca.color = conAlfa(color, 0.20f)
            canvas.drawRect(
                c.x - celda / 2, c.y - celda / 2, c.x + celda / 2, c.y + celda / 2, pMarca
            )
            // el círculo, dentro de los bordes: nunca se sale del tablero
            val radio = celda * 0.19f
            val bx = (c.x + celda / 2 - radio).coerceIn(radio, lado - radio)
            val by = (c.y - celda / 2 + radio).coerceIn(radio, lado - radio)
            pBorde.color = color
            pBorde.style = Paint.Style.FILL
            canvas.drawCircle(bx, by, radio, pBorde)
            pBorde.color = 0xFFFFFFFF.toInt()
            pBorde.style = Paint.Style.STROKE
            pBorde.strokeWidth = celda * 0.025f
            canvas.drawCircle(bx, by, radio, pBorde)
            pBorde.style = Paint.Style.FILL
            pTexto.color = 0xFFFFFFFF.toInt()
            pTexto.textAlign = Paint.Align.CENTER
            pTexto.textSize = radio * 1.5f
            pTexto.isFakeBoldText = true
            canvas.drawText(marca, bx, by + radio * 0.5f, pTexto)
            pTexto.isFakeBoldText = false
            pTexto.textAlign = Paint.Align.LEFT
        }

        // coronación: los cuatro círculos con la pieza, encima de la columna de destino
        if (promocion != null) {
            for ((pieza, casilla) in piezasDeCorona()) {
                val c = centro(casilla, celda)
                pMarca.color = 0xEEF0F0F0.toInt()
                canvas.drawCircle(c.x, c.y, celda * 0.44f, pMarca)
                dibujable(pieza)?.let { d ->
                    val ancho = celda * 0.82f
                    caja.set(
                        (c.x - ancho / 2).toInt(), (c.y - ancho / 2).toInt(),
                        (c.x + ancho / 2).toInt(), (c.y + ancho / 2).toInt()
                    )
                    d.bounds = caja
                    d.draw(canvas)
                }
            }
            // la casilla elegida no se resalta con el sombreado de destinos
            destinos = emptySet()
        }

        // pieza que se está arrastrando: se dibuja bajo el dedo
        if (arrastreEnCurso) {
            val origen = arrastreDesde ?: edicionDesde
            val pieza = origen?.let { piezasEdicion?.get(it) ?: sesion?.board?.getPiece(it) }
            if (pieza != null && pieza != Piece.NONE) {
                dibujable(pieza)?.let { d ->
                    val ancho = celda * 1.18f
                    caja.set(
                        (arrastreX - ancho / 2).toInt(), (arrastreY - ancho / 2).toInt(),
                        (arrastreX + ancho / 2).toInt(), (arrastreY + ancho / 2).toInt()
                    )
                    d.alpha = 230
                    d.bounds = caja
                    d.draw(canvas)
                    d.alpha = 255
                }
            }
        }

        // fin de partida: bandera roja al que pierde y verde al que gana (como Lichess)
        if (s != null && s.acabada) {
            val tablas = !s.board.isMated
            if (tablas) {
                bandera(canvas, s.board.getKingSquare(com.github.bhlangonijr.chesslib.Side.WHITE), celda, 0xFF9A9AA6.toInt())
                bandera(canvas, s.board.getKingSquare(com.github.bhlangonijr.chesslib.Side.BLACK), celda, 0xFF9A9AA6.toInt())
            } else {
                bandera(canvas, s.board.getKingSquare(s.turno), celda, 0xFFD24B3F.toInt())
                bandera(canvas, s.board.getKingSquare(s.turno.flip()), celda, 0xFF3FA34D.toInt())
            }
        }

        // flechas de análisis (pulsación larga + arrastre)
        if (flechas.isNotEmpty() || (flechaDesde != null && flechaHasta != null)) {
            pFlecha.color = conAlfa(acento, 0.85f)
            pFlecha.strokeWidth = celda * 0.11f
            flechas.forEach { (a, b) -> dibujarFlecha(canvas, a, b, celda) }
            if (flechaDesde != null && flechaHasta != null) {
                pFlecha.color = conAlfa(acento, 0.55f)
                dibujarFlecha(canvas, flechaDesde!!, flechaHasta!!, celda)
            }
        }

        // coordenadas fuera del tablero: letras abajo, números a la derecha
        val franjaX = width - lado
        val franjaY = height - lado
        pTexto.color = 0xFF9A9AA6.toInt()
        pTexto.textAlign = Paint.Align.CENTER
        for (col in 0 until 8) {
            val letra = (if (girado) 'h' - col else 'a' + col).toString()
            canvas.drawText(letra, col * celda + celda / 2f,
                lado + franjaY * 0.72f + pTexto.textSize * 0.35f, pTexto)
        }
        for (fila in 0 until 8) {
            val numero = if (girado) (fila + 1) else (8 - fila)
            canvas.drawText(numero.toString(), lado + franjaX * 0.5f,
                fila * celda + celda / 2f + pTexto.textSize * 0.35f, pTexto)
        }
        pTexto.textAlign = Paint.Align.LEFT
    }

    /** casilla que corresponde a columna/fila de pantalla. */
    private fun casillaEn(col: Int, fila: Int): Square {
        val c = if (girado) 7 - col else col
        val f = if (girado) 7 - fila else fila
        return Square.encode(Rank.allRanks[7 - f], File.allFiles[c])
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // modo edición: tocar cambia el color, arrastrar mueve la pieza
        if (modoEdicion) {
            val celdaEd = lado / 8f
            if (celdaEd <= 0f) return true
            val sq = casillaDe(event.x, event.y, celdaEd)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    edicionDesde = sq
                    abajoX = event.x
                    abajoY = event.y
                    arrastreX = event.x
                    arrastreY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    if (edicionDesde != null && hypot(event.x - abajoX, event.y - abajoY) > celdaEd * 0.3f) {
                        arrastreEnCurso = true
                    }
                    if (arrastreEnCurso) {
                        arrastreX = event.x
                        arrastreY = event.y
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val desde = edicionDesde
                    val arrastro = arrastreEnCurso
                    edicionDesde = null
                    arrastreEnCurso = false
                    if (desde != null) {
                        val hayPieza = piezasEdicion?.get(desde) != null
                        if (arrastro && sq != desde && hayPieza) {
                            alMoverPieza?.invoke(desde, sq)
                        } else if (!arrastro) {
                            if (piezasEdicion?.get(sq) != null) alTocarPieza?.invoke(sq)
                            else alTocarCasilla?.invoke(sq)
                        }
                    }
                    invalidate()
                }
            }
            return true
        }
        val s = sesion ?: return true
        if (lado <= 0f) return true
        val celda = lado / 8f
        val fuera = event.x > lado || event.y > lado

        // eligiendo pieza de coronación: el toque va a los cuatro círculos y nada más
        if (promocion != null) {
            if (event.action == MotionEvent.ACTION_DOWN) {
                val pr = promocion
                val sq = if (fuera) null else casillaDe(event.x, event.y, celda)
                val elegida = piezasDeCorona().firstOrNull { it.second == sq }
                promocion = null
                if (pr != null && elegida != null) {
                    alElegirCorona?.invoke(pr.desde, pr.hasta, elegida.first)
                }
            }
            invalidate()
            return true
        }

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                pulsacionLarga = false
                flechaDesde = null
                flechaHasta = null
                arrastreEnCurso = false
                arrastreDesde = null
                abajoX = event.x
                abajoY = event.y
                if (!fuera) {
                    val sq = casillaDe(event.x, event.y, celda)
                    flechaDesde = sq
                    val pieza = s.board.getPiece(sq) ?: Piece.NONE
                    if (pieza != null && pieza != Piece.NONE && pieza.pieceSide == s.turno) {
                        // posible arrastre: se marca la pieza y sus jugadas
                        arrastreDesde = sq
                        seleccion = sq
                        destinos = s.legalesDesde(sq).map { it.to }.toSet()
                        invalidate()
                    }
                    postDelayed({
                        if (flechaDesde != null && !arrastreEnCurso) {
                            pulsacionLarga = true
                            flechaHasta = flechaDesde
                            invalidate()
                        }
                    }, LARGO)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (arrastreDesde != null && !pulsacionLarga && !arrastreEnCurso) {
                    if (hypot(event.x - abajoX, event.y - abajoY) > umbral) {
                        arrastreEnCurso = true
                        flechaDesde = null          // si arrastras, ya no es una flecha
                        invalidate()
                    }
                }
                if (arrastreEnCurso) {
                    arrastreX = event.x
                    arrastreY = event.y
                    invalidate()
                    return true
                }
                if (pulsacionLarga && !fuera) {
                    val hasta = casillaDe(event.x, event.y, celda)
                    if (hasta != flechaHasta) {
                        flechaHasta = hasta
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (arrastreEnCurso) {
                    val desde = arrastreDesde
                    val hasta = if (fuera) null else casillaDe(event.x, event.y, celda)
                    arrastreEnCurso = false
                    arrastreDesde = null
                    flechaDesde = null
                    flechaHasta = null
                    pulsacionLarga = false
                    invalidate()
                    if (desde != null && hasta != null && hasta != desde) {
                        // al soltar la pieza se quitan las marcas: la jugada ya está pedida
                        seleccion = null
                        destinos = emptySet()
                        alPedirJugada?.invoke(desde, hasta)
                        invalidate()
                    }
                    return true
                }

                val desde = flechaDesde
                if (pulsacionLarga && desde != null) {
                    val hasta = if (fuera) desde else casillaDe(event.x, event.y, celda)
                    if (hasta == desde) flechas.clear() else flechas.add(desde to hasta)
                    pulsacionLarga = false
                    flechaDesde = null
                    flechaHasta = null
                    invalidate()
                    return true
                }
                flechaDesde = null
                flechaHasta = null
                if (fuera) return true
                toque(event.x, event.y, celda)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pulsacionLarga = false
                flechaDesde = null
                flechaHasta = null
                arrastreEnCurso = false
                arrastreDesde = null
                invalidate()
                return true
            }
        }
        return true
    }

    private fun casillaDe(x: Float, y: Float, celda: Float): Square {
        val col = (x / celda).toInt().coerceIn(0, 7)
        val fila = (y / celda).toInt().coerceIn(0, 7)
        return casillaEn(col, fila)
    }

    /** Un toque normal: seleccionar pieza o jugar al destino marcado. */
    /** Modo edición: los toques colocan piezas en vez de mover. */
    var modoEdicion: Boolean = false
    var alTocarCasilla: ((Square) -> Unit)? = null
    /** En el editor: tocar una pieza cambia su color y arrastrarla la mueve. */
    var alTocarPieza: ((Square) -> Unit)? = null
    var alMoverPieza: ((Square, Square) -> Unit)? = null
    private var edicionDesde: Square? = null
    /** Piezas que se dibujan en modo edición (independiente de la partida). */
    var piezasEdicion: Map<Square, Piece>? = null

    private fun toque(x: Float, y: Float, celda: Float) {
        val sq = casillaDe(x, y, celda)
        if (modoEdicion) {
            alTocarCasilla?.invoke(sq)
            invalidate()
            return
        }
        val s = sesion ?: return

        if (seleccion != null && sq in destinos) {
            val desde = seleccion!!
            seleccion = null
            destinos = emptySet()
            invalidate()
            alPedirJugada?.invoke(desde, sq)
            return
        }

        val pieza = s.board.getPiece(sq)
        if (pieza != null && pieza != Piece.NONE && pieza.pieceSide == s.turno) {
            seleccion = sq
            destinos = s.legalesDesde(sq).map { it.to }.toSet()
        } else {
            seleccion = null
            destinos = emptySet()
        }
        invalidate()
        alCambiarSeleccion?.invoke()
    }

    private fun centro(sq: Square, celda: Float): PointF {
        val col = if (girado) 7 - sq.file.ordinal else sq.file.ordinal
        val fila = if (girado) sq.rank.ordinal else 7 - sq.rank.ordinal
        return PointF(col * celda + celda / 2f, fila * celda + celda / 2f)
    }

    private fun dibujarFlecha(canvas: Canvas, desde: Square, hasta: Square, celda: Float) {
        val a = centro(desde, celda)
        val b = centro(hasta, celda)
        val dx = b.x - a.x
        val dy = b.y - a.y
        val largo = hypot(dx, dy)
        if (largo < celda * 0.25f) return
        val ux = dx / largo
        val uy = dy / largo
        val cabeza = celda * 0.36f
        canvas.drawLine(
            a.x + ux * celda * 0.10f, a.y + uy * celda * 0.10f,
            b.x - ux * cabeza * 0.9f, b.y - uy * cabeza * 0.9f, pFlecha
        )
        val px = -uy
        val py = ux
        val base = PointF(b.x - ux * cabeza, b.y - uy * cabeza)
        val camino = Path().apply {
            moveTo(b.x, b.y)
            lineTo(base.x + px * cabeza * 0.55f, base.y + py * cabeza * 0.55f)
            lineTo(base.x - px * cabeza * 0.55f, base.y - py * cabeza * 0.55f)
            close()
        }
        val relleno = Paint(pFlecha).apply { style = Paint.Style.FILL }
        canvas.drawPath(camino, relleno)
    }

    /** Una banderita en la esquina de la casilla: roja al que pierde, verde al que gana. */
    private fun bandera(canvas: Canvas, sq: com.github.bhlangonijr.chesslib.Square?, celda: Float, color: Int) {
        if (sq == null || sq == com.github.bhlangonijr.chesslib.Square.NONE) return
        val centro = centro(sq, celda)
        val alto = celda * 0.34f
        val ancho = celda * 0.22f
        val x = centro.x + celda * 0.22f
        val y = centro.y - celda * 0.36f
        pBandera.color = color
        pBandera.strokeWidth = celda * 0.045f
        canvas.drawLine(x, y, x, y + alto, pBandera)
        val camino = android.graphics.Path()
        camino.moveTo(x, y)
        camino.lineTo(x + ancho, y + alto * 0.22f)
        camino.lineTo(x, y + alto * 0.44f)
        camino.close()
        pBandera.style = android.graphics.Paint.Style.FILL
        canvas.drawPath(camino, pBandera)
        pBandera.style = android.graphics.Paint.Style.STROKE
    }

    /** Dibuja una flecha (para la pista o el análisis). */
    fun mostrarFlecha(desde: Square, hasta: Square) {
        flechas.clear()
        flechas.add(desde to hasta)
        invalidate()
    }

    fun limpiarFlechas() {
        if (flechas.isNotEmpty() || flechaHasta != null) {
            flechas.clear()
            flechaHasta = null
            invalidate()
        }
    }

    private fun dibujable(pieza: Piece): Drawable? = cache.getOrPut(pieza) {
        val id = when (pieza) {
            Piece.WHITE_PAWN -> R.drawable.piece_white_pawn
            Piece.WHITE_KNIGHT -> R.drawable.piece_white_knight
            Piece.WHITE_BISHOP -> R.drawable.piece_white_bishop
            Piece.WHITE_ROOK -> R.drawable.piece_white_rook
            Piece.WHITE_QUEEN -> R.drawable.piece_white_queen
            Piece.WHITE_KING -> R.drawable.piece_white_king
            Piece.BLACK_PAWN -> R.drawable.piece_black_pawn
            Piece.BLACK_KNIGHT -> R.drawable.piece_black_knight
            Piece.BLACK_BISHOP -> R.drawable.piece_black_bishop
            Piece.BLACK_ROOK -> R.drawable.piece_black_rook
            Piece.BLACK_QUEEN -> R.drawable.piece_black_queen
            Piece.BLACK_KING -> R.drawable.piece_black_king
            else -> return@getOrPut null
        }
        context.getDrawable(id)
    }

    private fun conAlfa(color: Int, alfa: Float): Int =
        Color.argb((alfa * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
}
