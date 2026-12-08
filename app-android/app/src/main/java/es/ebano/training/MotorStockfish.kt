package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Stockfish por UCI, hablando con el binario como proceso (igual que en el escritorio).
 * En Android el binario se empaqueta en jniLibs como `libstockfish.so` para que quede ejecutable.
 */
class MotorStockfish(ruta: String, var profundidad: Int = 12, red: String? = null) : AutoCloseable {

    private val proceso: Process
    private val entrada: BufferedReader
    private val salida: OutputStreamWriter

    init {
        try {
            val pb = ProcessBuilder(ruta).redirectErrorStream(true)
            proceso = pb.start()
            entrada = BufferedReader(InputStreamReader(proceso.inputStream))
            salida = OutputStreamWriter(proceso.outputStream)

            enviar("uci")
            if (esperar("uciok") == null) {
                throw IllegalStateException("Stockfish no arranca en este teléfono")
            }
            if (red != null && File(red).exists()) {
                // la red neuronal va aparte (94 MB): se le pasa al motor por UCI
                enviar("setoption name EvalFile value $red")
            }
            enviar("setoption name Threads value 2")
            enviar("setoption name Hash value 32")
            enviar("isready")
            if (esperar("readyok") == null) {
                throw IllegalStateException(
                    if (red == null) "Falta la red de Stockfish (el motor no puede evaluar sin ella)"
                    else "La red de Stockfish no se pudo cargar"
                )
            }
        } catch (e: Exception) {
            close()
            throw if (e is IllegalStateException) e
            else IllegalStateException("No se pudo arrancar el motor: ${e.message}")
        }
    }

    data class Evaluacion(
        val cp: Int?,
        val mate: Int?,
        val mejor: String?,
        /** Segunda jugada de la línea principal (para MultiPV). */
        val respuesta: String? = null
    )

    private fun enviar(linea: String) {
        try {
            if (!proceso.isAlive) throw IllegalStateException("El motor se cerró")
            salida.write(linea + "\n")
            salida.flush()
        } catch (e: java.io.IOException) {
            throw IllegalStateException("El motor se cerró mientras analizaba (memoria insuficiente)")
        }
    }

    private fun esperar(prefijo: String): String? {
        var linea: String?
        while (true) {
            linea = entrada.readLine() ?: return null
            if (linea.startsWith(prefijo)) return linea
        }
    }

    /** Evalúa una posición y devuelve centipeones desde el punto de vista de quien mueve. */
    /** verdadero si en esa posición mueven las negras: Stockfish puntúa desde su lado. */
    private fun muevenNegras(fen: String): Boolean =
        fen.split(' ').getOrNull(1)?.equals("b", ignoreCase = true) == true

    fun evaluar(fen: String): Evaluacion {
        val negras = muevenNegras(fen)
        enviar("position fen $fen")
        enviar("go depth $profundidad")
        var cp: Int? = null
        var mate: Int? = null
        var mejor: String? = null
        var linea: String?
        try {
        while (true) {
            linea = entrada.readLine() ?: break
            when {
                linea.startsWith("info ") && linea.contains(" score ") -> {
                    val trozos = linea.split(" ")
                    for (i in trozos.indices) {
                        if (trozos[i] == "cp" && i + 1 < trozos.size) {
                            val v = trozos[i + 1].toIntOrNull()
                            if (v != null) {
                                cp = if (negras) -v else v
                                mate = null
                            }
                        } else if (trozos[i] == "mate" && i + 1 < trozos.size) {
                            val v = trozos[i + 1].toIntOrNull()
                            if (v != null) {
                                mate = if (negras) -v else v
                                cp = if (mate!! > 0) 10000 else -10000
                            }
                        }
                    }
                }
                linea.startsWith("bestmove") -> {
                    mejor = linea.split(" ").getOrNull(1)
                    if (mejor == "(none)") mejor = null
                    return Evaluacion(cp, mate, mejor)
                }
            }
        }
        } catch (e: java.io.IOException) {
            throw IllegalStateException("El motor se cerró durante el análisis (poca memoria libre)")
        }
        if (cp == null && mejor == null) {
            throw IllegalStateException("El motor no respondió")
        }
        return Evaluacion(cp, mate, mejor)
    }

    /**
     * Las dos mejores jugadas de una posición (MultiPV = 2): sirve para saber si la jugada del alumno
     * era la única buena y cuánto se separa de la segunda.
     */
    fun evaluarMultiPv(fen: String, multiPv: Int = 2): List<Evaluacion> {
        val negras = muevenNegras(fen)
        enviar("setoption name MultiPV value $multiPv")
        enviar("isready")
        esperar("readyok")
        enviar("position fen $fen")
        enviar("go depth $profundidad")
        val porLinea = HashMap<Int, Evaluacion>()
        try {
            while (true) {
                val linea = entrada.readLine() ?: break
                if (linea.startsWith("bestmove")) break
                if (!linea.startsWith("info ") || !linea.contains(" score ")) continue
                val trozos = linea.split(" ").filter { it.isNotBlank() }
                val indice = trozos.indexOf("multipv").let { if (it >= 0) trozos.getOrNull(it + 1)?.toIntOrNull() ?: 1 else 1 }
                var cp: Int? = null
                var mate: Int? = null
                val iScore = trozos.indexOf("score")
                // como en evaluar(): los números salen siempre desde las blancas
                fun signo(v: Int) = if (negras) -v else v
                if (iScore >= 0) {
                    when (trozos.getOrNull(iScore + 1)) {
                        "cp" -> cp = trozos.getOrNull(iScore + 2)?.toIntOrNull()?.let { signo(it) }
                        "mate" -> mate = trozos.getOrNull(iScore + 2)?.toIntOrNull()?.let { signo(it) }
                    }
                }
                val iPv = trozos.indexOf("pv")
                val jugadas = if (iPv >= 0) trozos.drop(iPv + 1) else emptyList()
                porLinea[indice] = Evaluacion(
                    cp = cp,
                    mate = mate,
                    mejor = jugadas.firstOrNull(),
                    respuesta = jugadas.getOrNull(1)
                )
            }
        } catch (e: java.io.IOException) {
            throw IllegalStateException("El motor se cerró durante el análisis (poca memoria libre)")
        } finally {
            enviar("setoption name MultiPV value 1")
            enviar("isready")
            esperar("readyok")
        }
        return (1..multiPv).mapNotNull { porLinea[it] }
    }

    override fun close() {
        try {
            enviar("quit")
        } catch (e: Exception) {
        }
        try {
            proceso.destroy()
        } catch (e: Exception) {
        }
    }

    companion object {
        /** Busca el binario: en Android va en nativeLibraryDir como libstockfish.so. */
        fun rutaEnAndroid(dirLibrerias: String): String? {
            val f = File(dirLibrerias, "libstockfish.so")
            return if (f.exists()) f.absolutePath else null
        }
    }
}
