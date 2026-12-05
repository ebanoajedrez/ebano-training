package es.ebano.training

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Consulta de la FIDE: por número (ficha completa) y por apellidos y nombre (lista de candidatos).
 * Solo se usa cuando el jugador lo pide desde Ajustes; el resto de la app sigue sin conexión.
 */
object Fide {

    data class Ficha(val nombre: String, val clasico: Int, val rapido: Int, val blitz: Int)

    /** Un candidato de la búsqueda por nombre. */
    data class Candidato(
        val id: String,
        val nombre: String,
        val federacion: String,
        val clasico: Int,
        val rapido: Int,
        val blitz: Int
    ) {
        val etiqueta: String
            get() = buildString {
                append(nombre)
                if (federacion.isNotBlank()) append(" · $federacion")
                val elos = listOf(clasico, rapido, blitz).filter { it > 0 }
                if (elos.isNotEmpty()) append(" · ").append(elos.joinToString("/"))
            }
    }

    /** La ficha oficial a partir del número. Null si no hay red o no existe. */
    fun buscar(id: String): Ficha? {
        val limpio = id.trim()
        if (limpio.length !in 5..9 || limpio.any { !it.isDigit() }) return null
        return try {
            val html = bajar("https://ratings.fide.com/profile/$limpio") ?: return null
            if (!html.contains("FIDE Profile", ignoreCase = true)) return null

            // el nombre, del <title>: «Vallejo Pons, Francisco FIDE Profile»
            val titulo = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.get(1)?.trim().orEmpty()
            val nombre = titulo.substringBefore(" FIDE Profile").trim()

            val texto = sinEtiquetas(html)
            // en la ficha el número va unas veces antes («2644 STANDARD») y otras después
            fun elo(palabra: String): Int {
                val antes = Regex("(\\d{3,4})\\s*\\|\\s*$palabra", RegexOption.IGNORE_CASE)
                    .find(texto)?.groupValues?.get(1)?.toIntOrNull()
                if (antes != null && antes > 400) return antes
                return Regex("$palabra\\s*\\|\\s*(\\d{3,4})", RegexOption.IGNORE_CASE)
                    .find(texto)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            }

            Ficha(nombre, elo("Standard"), elo("Rapid"), elo("Blitz"))
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Búsqueda por apellidos y nombre, como los escribe la FIDE («APELLIDOS, NOMBRE»).
     * Devuelve los candidatos para que el jugador elija el suyo.
     */
    fun buscarPorNombre(texto: String): List<Candidato> {
        val consulta = normalizar(texto)
        if (consulta.length < 3) return emptyList()
        val intentos = listOf(consulta, consulta.replace(",", " "))
        for (intento in intentos) {
            val html = bajar(
                "https://ratings.fide.com/incl_search_l.php?search=" +
                    URLEncoder.encode(intento, "UTF-8") + "&simple=1",
                referer = "https://ratings.fide.com/"
            ) ?: continue
            val lista = parsear(html)
            if (lista.isNotEmpty()) return lista
        }
        return emptyList()
    }

    /** La tabla de resultados: FIDE ID, nombre, federación y los tres Elo. */
    private fun parsear(html: String): List<Candidato> {
        val salida = ArrayList<Candidato>()
        val filas = html.split("<tr").drop(1)
        for (fila in filas) {
            val id = Regex("""data-label="FIDEID"[^>]*>\s*(\d{5,9})""").find(fila)
                ?.groupValues?.get(1) ?: continue
            val nombre = Regex("""class="found_name">([^<]+)<""").find(fila)
                ?.groupValues?.get(1)?.trim() ?: continue
            val fed = Regex("""alt="([A-Z]{3})"""").find(fila)?.groupValues?.get(1) ?: ""
            val elos = Regex("""data-label="Rtg">\s*(\d{3,4})?\s*<""").findAll(fila)
                .map { it.groupValues[1].toIntOrNull() ?: 0 }.toList()
            salida.add(
                Candidato(
                    id = id,
                    nombre = nombre,
                    federacion = fed,
                    clasico = elos.getOrElse(0) { 0 },
                    rapido = elos.getOrElse(1) { 0 },
                    blitz = elos.getOrElse(2) { 0 }
                )
            )
            if (salida.size >= 25) break
        }
        return salida
    }

    /** Mayúsculas y sin tildes, que es como busca la FIDE. */
    private fun normalizar(texto: String): String {
        val limpio = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return limpio.uppercase().replace(Regex("\\s+"), " ")
    }

    private fun sinEtiquetas(html: String): String = html
        .replace(Regex("<script.*?</script>", RegexOption.DOT_MATCHES_ALL), " ")
        .replace(Regex("<style.*?</style>", RegexOption.DOT_MATCHES_ALL), " ")
        .replace(Regex("data:[^\"]{40,}"), " ")
        .replace(Regex("<[^>]+>"), " | ")
        .replace(Regex("(\\s*\\|\\s*)+"), " | ")

    private fun bajar(url: String, referer: String = "https://ratings.fide.com/profile/"): String? {
        val conexion = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) EbanoTraining")
            setRequestProperty("Referer", referer)
            setRequestProperty("X-Requested-With", "XMLHttpRequest")
        }
        return try {
            if (conexion.responseCode !in 200..299) null
            else conexion.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conexion.disconnect()
        }
    }
}
