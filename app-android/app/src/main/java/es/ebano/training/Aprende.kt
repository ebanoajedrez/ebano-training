package es.ebano.training

import android.content.Context

/**
 * Estudios de Lichess en PGN (pantalla «Aprende»). Un estudio son varios capítulos y cada
 * capítulo una posición con sus jugadas y sus comentarios, como en la web.
 */
object Aprende {

    data class Jugada(val numero: Int, val blancas: Boolean, val san: String, val comentario: String)

    data class Capitulo(
        val estudio: String,
        val titulo: String,
        val url: String,
        val fen: String,
        val intro: String,
        val jugadas: List<Jugada>,
        /** «normal», «gamebook» o «play»: los interactivos se pueden practicar en el tablero. */
        val modo: String = "normal"
    ) {
        val interactivo: Boolean get() = (modo == "gamebook" || modo == "play") && jugadas.isNotEmpty()

        /** «1. e4 e5 2. Nf3 …» */
        val movetext: String
            get() = jugadas.joinToString(" ") {
                (if (it.blancas) "${it.numero}. " else "") + it.san
            }
    }

    /** Un pack = un archivo PGN de estudio, con sus capítulos dentro. */
    data class Pack(
        val nombre: String,
        val archivo: String,
        val capitulos: List<Capitulo>,
        val importado: Boolean = false
    )

    /** Los packs: los del APK (assets/aprende) y los que se hayan importado (files/aprende). */
    fun packs(context: Context): List<Pack> {
        val salida = ArrayList<Pack>()
        val ficheros = ArrayList<Pair<String, String>>()   // archivo a texto

        try {
            context.assets.list("aprende")
                ?.filter { it.endsWith(".pgn") }
                ?.sorted()
                ?.forEach { nombre ->
                    context.assets.open("aprende/$nombre").bufferedReader()
                        .use { ficheros.add(nombre to it.readText()) }
                }
        } catch (e: Exception) {
        }

        val propios = ArrayList<String>()
        val importados = java.io.File(context.filesDir, "aprende")
        importados.listFiles { f: java.io.File -> f.isFile && f.name.endsWith(".pgn") }
            ?.sortedBy { it.name }
            ?.forEach {
                try {
                    ficheros.add(it.name to it.readText())
                    propios.add(it.name)
                } catch (e: Exception) {
                }
            }

        ficheros.forEach { (archivo, texto) ->
            val capitulos = leer(texto)
            if (capitulos.isEmpty()) return@forEach
            val nombre = capitulos.firstOrNull()?.estudio?.ifBlank { null }
                ?: archivo.removeSuffix(".pgn").replace('-', ' ').replaceFirstChar { it.uppercase() }
            salida.add(Pack(nombre, archivo, capitulos, importado = archivo in propios))
        }
        return salida
    }

    /** Todos los capítulos de todos los packs, en orden. */
    fun capitulos(context: Context): List<Capitulo> = packs(context).flatMap { it.capitulos }

    /** Trocea un PGN de estudio en capítulos. */
    fun leer(pgn: String): List<Capitulo> {
        val bloques = ArrayList<StringBuilder>()
        val actual = StringBuilder()
        var empezado = false
        pgn.lineSequence().forEach { linea ->
            if (linea.startsWith("[Event ") && empezado) {
                bloques.add(StringBuilder(actual))
                actual.setLength(0)
            }
            if (linea.isNotBlank() || empezado) {
                actual.append(linea).append('\n')
                empezado = true
            }
        }
        if (actual.isNotBlank()) bloques.add(actual)

        return bloques.mapNotNull { leerCapitulo(it.toString()) }
    }

    private fun leerCapitulo(bloque: String): Capitulo? {
        val cabeceras = HashMap<String, String>()
        val resto = StringBuilder()
        var enCabeceras = true
        bloque.lineSequence().forEach { linea ->
            val m = Regex("""^\[(\w+)\s+"(.*)"\]\s*$""").find(linea)
            if (enCabeceras && m != null) {
                cabeceras[m.groupValues[1]] = m.groupValues[2]
            } else {
                if (linea.isNotBlank()) enCabeceras = false
                resto.append(linea).append('\n')
            }
        }
        val titulo = cabeceras["ChapterName"] ?: cabeceras["Event"] ?: "Capítulo"
        val estudio = cabeceras["StudyName"] ?: titulo
        val fen = cabeceras["FEN"] ?: FEN_INICIAL
        val url = cabeceras["ChapterURL"] ?: ""
        val modo = cabeceras["ChapterMode"] ?: "normal"

        val jugadas = ArrayList<Jugada>()
        val intro = StringBuilder()
        parsear(resto.toString(), jugadas, intro)

        if (jugadas.isEmpty() && intro.isBlank()) return null
        return Capitulo(estudio, titulo, url, fen, intro.toString().trim(), jugadas, modo)
    }

    /** Movetext → jugadas + comentarios (las variantes se descartan). */
    private fun parsear(texto: String, jugadas: MutableList<Jugada>, intro: StringBuilder) {
        var i = 0
        var numero = 0
        var blancas = true
        var comentario = StringBuilder()
        val pendiente = StringBuilder()

        fun cerrarComentario() {
            // los [%cal ...] de Lichess son flechas y colores: aqui solo se lee el texto
            val c = comentario.toString()
                .replace(Regex("\\[%[^\\]]*\\]"), "")
                .trim()
            if (c.isNotEmpty()) {
                if (jugadas.isEmpty()) {
                    if (intro.isNotEmpty()) intro.append("\n\n")
                    intro.append(c)
                } else {
                    val ultima = jugadas.removeAt(jugadas.size - 1)
                    jugadas.add(ultima.copy(comentario = c))
                }
            }
            comentario = StringBuilder()
        }

        while (i < texto.length) {
            val ch = texto[i]
            when {
                ch == '{' -> {
                    i++
                    while (i < texto.length && texto[i] != '}') {
                        comentario.append(texto[i]); i++
                    }
                    i++
                    cerrarComentario()
                }
                ch == ';' -> {
                    while (i < texto.length && texto[i] != '\n') i++
                }
                ch == '(' -> {
                    var nivel = 1
                    i++
                    while (i < texto.length && nivel > 0) {
                        when (texto[i]) {
                            '(' -> nivel++
                            ')' -> nivel--
                        }
                        i++
                    }
                }
                ch.isWhitespace() -> {
                    val t = pendiente.toString()
                    pendiente.setLength(0)
                    if (t.isEmpty()) {
                        i++
                        continue
                    }
                    if (t.endsWith(".")) {
                        // «12.» o «12...» marca el número de jugada
                        numero = t.takeWhile { it.isDigit() }.toIntOrNull() ?: numero
                        blancas = !t.contains("...")
                        i++
                        continue
                    }
                    if (t == "*" || t == "1-0" || t == "0-1" || t == "1/2-1/2") {
                        i++
                        continue
                    }
                    if (esJugada(t)) {
                        if (numero == 0) numero = 1
                        jugadas.add(Jugada(numero, blancas, t, ""))
                        if (!blancas) numero++
                        blancas = !blancas
                    }
                    i++
                }
                else -> {
                    pendiente.append(ch); i++
                }
            }
        }
        val t = pendiente.toString()
        if (t.isNotEmpty() && esJugada(t)) jugadas.add(Jugada(numero, blancas, t, ""))
    }

    private fun esJugada(t: String): Boolean {
        if (t.length < 2) return false
        return Regex("^(O-O(-O)?|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](=[QRBN])?)[+#]?[!?]*$")
            .matches(t)
    }
}
