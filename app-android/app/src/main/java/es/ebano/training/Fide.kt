package es.ebano.training

import java.net.HttpURLConnection
import java.net.URL

/**
 * Consulta de la ficha FIDE a partir del ID. Solo se usa cuando el jugador pulsa
 * «Buscar en FIDE» en los ajustes: el resto de la app sigue funcionando sin conexión.
 */
object Fide {

    data class Ficha(val nombre: String, val clasico: Int, val rapido: Int, val blitz: Int)

    /** Saca los datos de la ficha oficial (ratings.fide.com). Null si no hay red o no existe. */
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

            // los elos salen como texto: «Blitz | 2644 | Rapid | 2682 ... Standard | 2748»
            val texto = html
                .replace(Regex("<script.*?</script>", RegexOption.DOT_MATCHES_ALL), " ")
                .replace(Regex("<style.*?</style>", RegexOption.DOT_MATCHES_ALL), " ")
                .replace(Regex("data:[^\"]{40,}"), " ")
                .replace(Regex("<[^>]+>"), " | ")
                .replace(Regex("(\\s*\\|\\s*)+"), " | ")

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

    private fun bajar(url: String): String? {
        val conexion = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (EbanoTraining)")
        }
        return try {
            if (conexion.responseCode !in 200..299) null
            else conexion.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conexion.disconnect()
        }
    }
}
