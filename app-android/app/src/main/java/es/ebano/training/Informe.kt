package es.ebano.training

import com.github.bhlangonijr.chesslib.Side

/** Texto del informe, en castellano llano, a partir de los números del análisis. */
object Informe {

    fun markdown(
        r: Analisis.Resultado,
        cabeceras: Map<String, String>,
        jugador: Side = Side.WHITE
    ): String {
        val blancas = cabeceras["White"] ?: "Blancas"
        val negras = cabeceras["Black"] ?: "Negras"
        val mios = r.jugadas.filter { it.color == jugador }
        val suyos = r.jugadas.filter { it.color != jugador }
        val errores = mios.filter { it.clasificacion == "error" || it.clasificacion == "error grave" }
        val graves = mios.filter { it.clasificacion == "error grave" }
        val rival = if (jugador == Side.WHITE) negras else blancas
        val yo = if (jugador == Side.WHITE) blancas else negras
        // solo se analiza al alumno: la precisión del rival no existe (no se evalúa)
        val miPrecision = r.precisionUsuario
        val suPrecision = 0.0
        val resultado = cabeceras["Result"] ?: "*"
        val gano = (resultado == "1-0" && jugador == Side.WHITE) || (resultado == "0-1" && jugador == Side.BLACK)

        // a partir de medio peón perdido, para que la lista no llene de ruido
        val peores = mios.sortedByDescending { it.pierde }.filter { it.pierde >= 50 }.take(3)
        val buenas = mios.count { it.clasificacion == "buena" }
        val brillantes = mios.count { it.clasificacion == "brillante" }
        val grandes = mios.count { it.clasificacion == "gran jugada" }
        val tenaces = mios.count { it.clasificacion == "defensa tenaz" }

        val sb = StringBuilder()
        sb.appendLine("# Informe: $blancas – $negras")
        sb.appendLine()
        sb.appendLine("**${cabeceras["Event"] ?: "Partida"}** · ${cabeceras["Date"] ?: ""}  ")
        sb.appendLine("**Resultado:** $resultado")
        sb.appendLine()
        sb.appendLine("## Cómo fue, en una frase")
        sb.appendLine()
        sb.appendLine(cuandoGano(yo, miPrecision, graves, gano))
        sb.appendLine()
        sb.appendLine("## Los números")
        sb.appendLine()
        val imprecisiones = mios.count { it.clasificacion == "imprecisión" }
        // la barra y la precisión se miden en los dos lados; las notas y marcas, solo en las tuyas
        val precisionRival = if (jugador == Side.WHITE) r.precisionNegras else r.precisionBlancas
        sb.appendLine("| | Jugadas | Precisión | Imprecisiones | Errores | Graves |")
        sb.appendLine("|---|---|---|---|---|---|")
        sb.appendLine("| **$yo (tú)** | ${mios.size} | **${miPrecision.toInt()} %** | $imprecisiones | " +
            "${errores.size} | ${graves.size} |")
        sb.appendLine("| $rival | ${suyos.size} | ${precisionRival.toInt()} % | " +
            "${suyos.count { it.clasificacion == "imprecisión" }} | " +
            "${suyos.count { it.clasificacion == "error" || it.clasificacion == "error grave" }} | " +
            "${suyos.count { it.clasificacion == "error grave" }} |")
        sb.appendLine()
        sb.appendLine("*Precisión con la fórmula de Lichess, para que los números te suenen. Las marcas " +
            "(!!, ?, ??) solo se ponen en tus jugadas.*")
        sb.appendLine()
        if (brillantes + grandes + tenaces > 0) {
            sb.appendLine("**Aciertos:** " + listOfNotNull(
                if (brillantes > 0) "$brillantes brillante(s) !!" else null,
                if (grandes > 0) "$grandes gran(des) jugada(s) !" else null,
                if (tenaces > 0) "$tenaces defensa(s) tenaz(es) !?" else null
            ).joinToString(" · "))
            sb.appendLine()
            mios.filter { it.marca.isNotEmpty() && it.clasificacion != "error" &&
                it.clasificacion != "error grave" && it.clasificacion != "imprecisión" }
                .take(6)
                .forEach { j ->
                    sb.appendLine("- ${j.numero}${if (j.color == Side.WHITE) "." else "..."} " +
                        "${Simbolos.san(j.san, j.color == Side.BLACK)} **${j.marca}** · " +
                        "${j.clasificacion} · ${"%.0f".format(j.precision)} %")
                }
            sb.appendLine()
        }

        sb.appendLine("## Los momentos que más costaron")
        sb.appendLine()
        if (peores.isEmpty()) {
            sb.appendLine("Ninguno: no hay una jugada que se pueda señalar como el error de la partida.")
        } else {
            for (j in peores) {
                val jugada = Simbolos.san(j.san, j.color == Side.BLACK)
                val marca = if (j.marca.isEmpty()) "" else " ${j.marca}"
                sb.appendLine(
                    "### ${j.numero}${if (j.color == Side.WHITE) "." else "..."} $jugada$marca · ${j.clasificacion}"
                )
                sb.appendLine()
                // en peones, como se dice en el club: +3,2 o −1,5, no tanto por ciento
                sb.appendLine("De ${formatear(j.cpAntes)} a ${formatear(j.cpDespues)} " +
                    "(se pierden ${String.format("%.1f", j.pierde / 100.0)} peones).")
                if (j.mejor != null && j.mejor != j.san && j.detalle.isEmpty()) {
                    sb.appendLine("Lo que pedía la posición era **${Simbolos.san(j.mejor, j.color == Side.BLACK)}**.")
                }
                if (j.detalle.isNotEmpty()) sb.appendLine("- ${j.detalle}")
                j.motivo?.let { sb.appendLine("- ${it.replaceFirstChar { c -> c.uppercase() }}.") }
                sb.appendLine("- Quedó en ${formatear(j.cpDespues)} para ti (${j.fase}).")
                sb.appendLine("- Precisión de esta jugada: **${"%.0f".format(j.precision)} %**.")
                sb.appendLine()
            }
        }

        sb.appendLine("## Lo que hiciste bien")
        sb.appendLine()
        sb.appendLine(
            when (buenas) {
                0 -> "- Ninguna jugada entra en «buena» de ${mios.size}: hoy no salió."
                1 -> "- 1 jugada correcta de ${mios.size}: la base está."
                else -> "- $buenas jugadas correctas de ${mios.size}: la base está."
            }
        )
        val finalLimpio = mios.any { it.fase == "final" } &&
            mios.none { it.fase == "final" && it.clasificacion != "buena" && it.pierde >= 8 }
        if (finalLimpio) sb.appendLine("- El final, limpio: ahí se nota el trabajo de técnica.")
        sb.appendLine()

        sb.appendLine("## Tu patrón de error")
        sb.appendLine()
        sb.appendLine(patron(mios, errores))
        sb.appendLine()

        sb.appendLine("## Plan para la próxima semana")
        sb.appendLine()
        plan(errores, mios).forEach { sb.appendLine("- $it") }
        sb.appendLine()
        sb.appendLine("---")
        sb.appendLine()
        sb.appendLine("*Informe hecho con Stockfish en el propio teléfono, sin conexión.*")
        return sb.toString()
    }

    private fun cuandoGano(
        yo: String,
        miPrecision: Double,
        graves: List<Analisis.Eval>,
        gano: Boolean
    ): String = when {
        graves.isNotEmpty() ->
            "La partida se decidió en la jugada ${graves.first().numero}: un error grave cambió el signo. " +
                "Tu precisión fue del ${miPrecision.toInt()} %."
        gano -> "Partida controlada: ${miPrecision.toInt()} % de precisión y ningún error grave."
        miPrecision >= 70 ->
            "Jugaste con un ${miPrecision.toInt()} % de precisión y sin errores graves: se escapó por " +
                "detalles, no por el juego."
        else -> "Partida igualada que se escapó: ${miPrecision.toInt()} % de precisión y un error de más " +
            "en los momentos que no admitían uno."
    }

    /** De qué tipo fue cada error: para que se vea el patrón, no solo el número. */
    private fun causa(j: Analisis.Eval): String {
        val texto = ((j.motivo ?: "") + " " + j.detalle).lowercase()
        return when {
            texto.contains("sin defensa") || texto.contains("colgad") -> "Piezas que se quedan sin defensa"
            texto.contains("había una captura") || texto.contains("captura a mano") ->
                "Capturas que estaban a mano y no se vieron"
            texto.contains("material") -> "Pérdidas de material"
            texto.contains("rey seguía en el centro") || texto.contains("enroque") ->
                "Rey sin poner a salvo"
            j.fase == "final" -> "Técnica de final"
            j.clasificacion == "error grave" -> "Errores de cálculo"
            else -> "Imprecisiones de plan"
        }
    }

    private fun patron(mios: List<Analisis.Eval>, errores: List<Analisis.Eval>): String {
        if (errores.isEmpty()) return "Ningún error que analizar. Repite lo que has hecho aquí."
        val porCausa = errores.groupBy { causa(it) }.entries.sortedByDescending { it.value.size }
        val lineas = ArrayList<String>()
        porCausa.take(3).forEach { (causa, lista) ->
            val ejemplo = lista.first()
            lineas.add("- **$causa** (${lista.size} ${if (lista.size == 1) "vez" else "veces"}), " +
                "por ejemplo en la jugada ${ejemplo.numero}… ${Simbolos.san(ejemplo.san, ejemplo.color == Side.BLACK)}.")
        }
        val porFase = mios.groupBy { it.fase }
        val peor = porFase.entries.maxByOrNull {
            it.value.count { j -> j.clasificacion == "error" || j.clasificacion == "error grave" }
        }?.key ?: "medio juego"
        lineas.add("- El peso se concentra en el **$peor**.")
        return lineas.joinToString("\n")
    }

    private fun plan(errores: List<Analisis.Eval>, mios: List<Analisis.Eval>): List<String> {
        val tareas = ArrayList<String>()
        if (errores.any { it.motivo?.contains("sin defensa") == true || it.motivo?.contains("captura") == true }) {
            tareas.add("**Antes de mover, cuenta las piezas colgadas**: 10 ejercicios de «pieza colgada» " +
                "y «captura gratis».")
        }
        if (errores.any { it.fase == "final" }) {
            tareas.add("**Finales básicos**: rey y peón, Lucena y Philidor, jugados contra Maia.")
        }
        if (errores.any { it.fase == "apertura" }) {
            tareas.add("**Repasar la salida**: fija la línea de tu repertorio y juega cinco partidas seguidas con ella.")
        }
        val peor = mios.groupBy { it.fase }.maxByOrNull { e ->
            e.value.count { it.clasificacion == "error" || it.clasificacion == "error grave" }
        }?.key ?: "medio juego"
        tareas.add("**Partidas lentas en $peor**: 15+10 contra Maia en tu nivel, una al día.")
        if (tareas.size < 3) {
            tareas.add("**La comprobación de diez segundos** antes de cada jugada: ¿jaque?, " +
                "¿capturas?, ¿qué amenaza el rival?")
        }
        return tareas.take(4)
    }

    private fun formatear(cp: Int): String = when {
        cp >= 9000 -> "mate a favor"
        cp <= -9000 -> "mate en contra"
        else -> (if (cp > 0) "+" else "") + String.format("%.1f", cp / 100.0)
    }
}
