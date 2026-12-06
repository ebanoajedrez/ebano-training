package es.ebano.training

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * La biblioteca grande (50 MB, base de Lichess): se importa como archivo y se consulta por tema y
 * nivel. Va en SQLite para no cargar nada en memoria.
 */
object Biblioteca {

    private const val TAMANO_MINIMO = 1_000_000L

    fun ruta(contexto: Context): File = File(contexto.filesDir, "biblioteca.db")

    fun existe(contexto: Context): Boolean {
        val f = ruta(contexto)
        return f.exists() && f.length() > TAMANO_MINIMO
    }

    fun cuantas(contexto: Context): Int = try {
        abrir(contexto).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM puzzles", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
    } catch (e: Exception) {
        0
    }

    private fun abrir(contexto: Context): SQLiteDatabase =
        SQLiteDatabase.openDatabase(ruta(contexto).absolutePath, null, SQLiteDatabase.OPEN_READONLY)

    /** Temas con su número de posiciones, de más a menos. */
    fun temas(contexto: Context): List<Pair<String, Int>> {
        val salida = ArrayList<Pair<String, Int>>()
        try {
            abrir(contexto).use { db ->
                db.rawQuery("SELECT tema, cuantos FROM temas ORDER BY cuantos DESC", null).use { c ->
                    while (c.moveToNext()) salida.add(c.getString(0) to c.getInt(1))
                }
            }
        } catch (e: Exception) {
        }
        return salida
    }

    /**
     * Instala la biblioteca desde un archivo: si ya es SQLite (.db) se copia; si es el CSV de
     * Lichess (`PuzzleId,FEN,Moves,Rating,…`) se convierte aquí dentro, sin conexión.
     */
    fun instalar(contexto: Context, origen: File): Boolean {
        val destino = ruta(contexto)
        return try {
            val cabecera = ByteArray(16)
            origen.inputStream().use { it.read(cabecera) }
            if (String(cabecera, Charsets.US_ASCII).startsWith("SQLite format 3")) {
                if (destino.exists()) destino.delete()
                origen.copyTo(destino, overwrite = true)
                existe(contexto)
            } else {
                desdeCsv(contexto, origen)
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Convierte el CSV de Lichess en la base SQLite que usa la app. */
    private fun desdeCsv(contexto: Context, origen: File): Boolean {
        val destino = ruta(contexto)
        val temporal = File(destino.parentFile, "biblioteca.nueva")
        if (temporal.exists()) temporal.delete()
        if (destino.exists()) destino.delete()
        val temas = HashMap<String, Int>()
        var total = 0
        try {
            val db = SQLiteDatabase.openOrCreateDatabase(temporal, null)
            db.execSQL(
                "CREATE TABLE puzzles(id TEXT PRIMARY KEY, fen TEXT, fen_antes TEXT, previa TEXT, " +
                    "moves TEXT, rating INTEGER, themes TEXT, url TEXT, dif TEXT)"
            )
            db.execSQL("CREATE TABLE temas(tema TEXT PRIMARY KEY, cuantos INTEGER)")
            origen.bufferedReader().use { lector ->
                db.beginTransaction()
                try {
                    var linea = lector.readLine()      // cabecera
                    while (linea != null) {
                        val trozos = linea.split(',')
                        if (trozos.size >= 6) {
                            val id = trozos[0]
                            val fen = trozos[1]
                            val pasos = trozos[2].split(' ').filter { it.isNotBlank() }
                            val rating = trozos[3].toIntOrNull() ?: 0
                            val etiquetas = trozos[5].trim()
                            if (pasos.size >= 2 && fen.contains('/')) {
                                val dif = when {
                                    rating < 1200 -> "facil"
                                    rating < 1900 -> "medio"
                                    else -> "dificil"
                                }
                                db.execSQL(
                                    "INSERT OR REPLACE INTO puzzles VALUES (?,?,?,?,?,?,?,?,?)",
                                    arrayOf(
                                        id, fen, fen, pasos[0], pasos.drop(1).joinToString(" "),
                                        rating, etiquetas,
                                        "https://lichess.org/training/$id", dif
                                    )
                                )
                                total++
                                etiquetas.split(' ').filter { it.isNotBlank() }.forEach {
                                    temas[it] = (temas[it] ?: 0) + 1
                                }
                            }
                        }
                        linea = lector.readLine()
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
            db.beginTransaction()
            try {
                temas.entries.sortedByDescending { it.value }.forEach { (t, n) ->
                    db.execSQL("INSERT OR REPLACE INTO temas VALUES (?,?)", arrayOf(t, n))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            db.execSQL("CREATE INDEX idx_rating ON puzzles(rating)")
            db.execSQL("CREATE INDEX idx_temas ON puzzles(themes)")
            db.execSQL("CREATE INDEX idx_dif ON puzzles(dif)")
            db.close()
            temporal.renameTo(destino)
            return total > 1000 && existe(contexto)
        } catch (e: Exception) {
            temporal.delete()
            return false
        }
    }

    /**
     * Mezcla equilibrada de toda la biblioteca: un tercio fácil, un tercio medio y un tercio
     * difícil, de cualquier tema. Es el modo «de todo un poco».
     */
    fun aleatorios(contexto: Context, cuantos: Int = 24): List<Ejercicios.Puzzle> {
        val salida = ArrayList<Ejercicios.Puzzle>()
        val porTramo = cuantos / 3 + 1
        val tramos = listOf("fácil" to "dif = 'facil'", "medio" to "dif = 'medio'",
                            "difícil" to "dif = 'dificil'")
        try {
            abrir(contexto).use { db ->
                tramos.forEach { (_, filtro) ->
                    db.rawQuery(
                        "SELECT fen, fen_antes, previa, moves, rating, themes, id, url FROM puzzles " +
                            "WHERE $filtro ORDER BY RANDOM() LIMIT ?",
                        arrayOf(porTramo.toString())
                    ).use { c -> while (c.moveToNext()) leerFila(c)?.let { salida.add(it) } }
                }
            }
        } catch (e: Exception) {
        }
        return salida.shuffled().take(cuantos)
    }

    private fun esUci(t: String): Boolean =
        t.length in 4..5 && t[0] in 'a'..'h' && t[1] in '1'..'8' && t[2] in 'a'..'h' && t[3] in '1'..'8'

    /** Pasa una línea en UCI a notación normal, para poder compararla con la jugada del alumno. */
    private fun aSan(fen: String, previa: String, pasos: List<String>): List<String> {
        return try {
            val tablero = com.github.bhlangonijr.chesslib.Board().apply { loadFromFen(fen) }
            tablero.legalMoves().firstOrNull { it.toString() == previa }?.let { tablero.doMove(it) }
            val salida = ArrayList<String>()
            pasos.forEach { uci ->
                val m = tablero.legalMoves().firstOrNull { it.toString() == uci } ?: return salida
                val san = com.github.bhlangonijr.chesslib.move.MoveList(tablero.fen)
                    .apply { add(m) }.toSanArray().lastOrNull() ?: return salida
                salida.add(san)
                tablero.doMove(m)
            }
            salida
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Una fila de la base → posición de práctica. */
    private fun leerFila(c: android.database.Cursor): Ejercicios.Puzzle? {
        val crudos = c.getString(3).split(" ").filter { it.isNotBlank() }
        if (crudos.isEmpty()) return null
        // el CSV guarda las jugadas en UCI; la app trabaja en notación (SAN)
        val pasos = if (crudos.all { esUci(it) }) aSan(c.getString(0), c.getString(2), crudos) else crudos
        if (pasos.isEmpty()) return null
        val temas = c.getString(5).split(" ").filter { it.isNotBlank() }
        val mate = temas.firstOrNull { it.startsWith("mateIn") }
            ?.removePrefix("mateIn")?.toIntOrNull() ?: 0
        return Ejercicios.Puzzle(
            fen = c.getString(0),
            soluciones = listOf(pasos),
            tipo = temas.firstOrNull { NOMBRES.containsKey(it) }?.let { nombre(it) } ?: "",
            distancia = mate,
            id = c.getString(6),
            rating = c.getInt(4),
            temas = temas,
            url = c.getString(7),
            fenAntes = c.getString(1),
            previa = c.getString(2)
        )
    }

    /** Posiciones de un tema (y nivel), al azar. */
    fun ejercicios(
        contexto: Context,
        tema: String,
        dificultad: String?,
        cuantos: Int = 25,
        desplazamiento: Int = 0
    ): List<Ejercicios.Puzzle> {
        val salida = ArrayList<Ejercicios.Puzzle>()
        val conDif = dificultad != null && dificultad != "todas"
        // en orden fijo y por páginas: así se recorren TODOS los del tema, sin repetir
        val sql = buildString {
            append("SELECT fen, fen_antes, previa, moves, rating, themes, id, url FROM puzzles ")
            // se rodea de espacios: si el tema va al principio o al final de la lista, «% tema %» fallaba
            append("WHERE (' ' || themes || ' ') LIKE ? ")
            if (conDif) append("AND dif = ? ")
            append("ORDER BY rating, id LIMIT ? OFFSET ?")
        }
        try {
            abrir(contexto).use { db ->
                val args = if (conDif) arrayOf("% $tema %", dificultad!!, cuantos.toString(), desplazamiento.toString())
                else arrayOf("% $tema %", cuantos.toString(), desplazamiento.toString())
                db.rawQuery(sql, args).use { c ->
                    while (c.moveToNext()) {
                        val p = leerFila(c) ?: continue
                        val distancia = if (tema.startsWith("mateIn")) {
                            tema.removePrefix("mateIn").toIntOrNull() ?: 0
                        } else 0
                        salida.add(p.copy(distancia = distancia))
                    }
                }
            }
        } catch (e: Exception) {
        }
        return salida
    }

    /** Cuántas posiciones tiene un tema. */
    fun cuantasDe(contexto: Context, tema: String): Int = try {
        abrir(contexto).use { db ->
            db.rawQuery("SELECT cuantos FROM temas WHERE tema = ?", arrayOf(tema)).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
    } catch (e: Exception) {
        0
    }

    /** Cuántas hay de un tema con una dificultad concreta (o todas). */
    fun cuantasDe(contexto: Context, tema: String, dificultad: String?): Int {
        val conDif = dificultad != null && dificultad != "todas"
        val sql = "SELECT COUNT(*) FROM puzzles WHERE (' ' || themes || ' ') LIKE ?" +
            if (conDif) " AND dif = ?" else ""
        return try {
            abrir(contexto).use { db ->
                val args = if (conDif) arrayOf("% $tema %", dificultad!!) else arrayOf("% $tema %")
                db.rawQuery(sql, args).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            }
        } catch (e: Exception) {
            0
        }
    }

    /** Nombre en castellano de un tema de Lichess. */
    fun nombre(tema: String): String = NOMBRES[tema] ?: tema

    /** En qué grupo del árbol cae cada tema. */
    fun grupo(tema: String): String = when {
        tema.contains("Mate") || tema.startsWith("mateIn") || tema == "mate" ||
            tema == "doubleCheck" -> "Mates"
        tema.endsWith("Endgame") || tema == "endgame" -> "Finales"
        tema == "opening" -> "Aperturas"
        tema in TACTICAS -> "Táctica"
        else -> "Otros"
    }

    private val TACTICAS = setOf(
        "fork", "pin", "skewer", "discoveredAttack", "xRayAttack", "deflection", "attraction",
        "clearance", "interference", "sacrifice", "hangingPiece", "trappedPiece",
        "capturingDefender", "intermezzo", "quietMove", "zugzwang", "promotion",
        "underPromotion", "enPassant", "castling", "advancedPawn", "defensiveMove",
        "collinearMove", "discoveredCheck", "attackingF2F7"
    )

    private val NOMBRES = mapOf(
        "mateIn1" to "Mate en 1", "mateIn2" to "Mate en 2", "mateIn3" to "Mate en 3",
        "mateIn4" to "Mate en 4", "mateIn5" to "Mate en 5 o más",
        "anastasiaMate" to "Mate de Anastasia", "arabianMate" to "Mate árabe",
        "backRankMate" to "Mate del pasillo", "bodenMate" to "Mate de Boden",
        "corridorMate" to "Mate del pasillo", "doubleBishopMate" to "Mate de los dos alfiles",
        "dovetailMate" to "Mate de cola de milano", "hookMate" to "Mate del gancho",
        "killBoxMate" to "Mate en caja", "lolliMate" to "Mate de Lolli",
        "morphysMate" to "Mate de Morphy", "operaMate" to "Mate de la ópera",
        "pillsburysMate" to "Mate de Pillsbury", "queensideCastleMate" to "Mate con enroque largo",
        "smotheredMate" to "Mate de la coz", "triangleMate" to "Mate del triángulo",
        "vukovicMate" to "Mate de Vukovic", "grecosMate" to "Mate de Greco",
        "fork" to "Horquilla", "pin" to "Clavada", "skewer" to "Rayos X",
        "discoveredAttack" to "Ataque descubierto", "xRayAttack" to "Ataque de rayos X",
        "doubleCheck" to "Jaque doble", "deflection" to "Desvío", "attraction" to "Atracción",
        "clearance" to "Despeje", "interference" to "Interferencia", "sacrifice" to "Sacrificio",
        "hangingPiece" to "Pieza colgada", "trappedPiece" to "Pieza atrapada",
        "capturingDefender" to "Quitar el defensor", "intermezzo" to "Jugada intermedia",
        "quietMove" to "Jugada tranquila", "zugzwang" to "Zugzwang",
        "promotion" to "Coronar", "underPromotion" to "Coronar a pieza menor",
        "enPassant" to "Al paso", "castling" to "Enroque", "advancedPawn" to "Peón pasado",
        "endgame" to "Finales", "pawnEndgame" to "Final de peones", "rookEndgame" to "Final de torres",
        "bishopEndgame" to "Final de alfiles", "knightEndgame" to "Final de caballos",
        "queenEndgame" to "Final de damas", "queenRookEndgame" to "Final de dama y torre",
        "rookPawnEndgame" to "Final de torre y peón",
        "opening" to "Aperturas", "middlegame" to "Medio juego", "advantage" to "Con ventaja",
        "equality" to "Igualdad", "crushing" to "Posición ganadora", "mate" to "Mate",
        "oneMove" to "De una jugada", "short" to "Cortas", "long" to "Largas",
        "veryLong" to "Muy largas", "master" to "De maestro", "masterVsMaster" to "Maestros",
        "superGM" to "SuperGM", "defensiveMove" to "Jugada defensiva",
        // los que faltaban por traducir
        "attackingF2F7" to "Ataque a f2/f7", "balestraMate" to "Mate balestra",
        "blindSwineMate" to "Mate del cerdo ciego", "collinearMove" to "Jugada en línea",
        "cornerMate" to "Mate de la esquina", "discoveredCheck" to "Jaque descubierto",
        "epauletteMate" to "Mate de las charreteras", "exposedKing" to "Rey expuesto",
        "kingsideAttack" to "Ataque al flanco de rey", "queensideAttack" to "Ataque al flanco de dama",
        "swallowstailMate" to "Mate de la cola de golondrina"
    )
}
