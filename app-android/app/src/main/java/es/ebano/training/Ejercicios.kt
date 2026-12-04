package es.ebano.training

import android.content.Context
import org.json.JSONObject

/** Ejercicios y finales que vienen dentro del APK, en la carpeta assets/ejercicios. */
object Ejercicios {

    data class Puzzle(
        val fen: String,
        val soluciones: List<List<String>>,
        val tipo: String = "",
        val distancia: Int = 0,
        val id: String = "",
        val rating: Int = 0,
        val temas: List<String> = emptyList(),
        val url: String = "",
        val fenAntes: String = "",
        val previa: String = ""
    )

    data class Final(
        val nombre: String,
        val fen: String,
        val idea: String,
        val blancasJuegan: Boolean
    )

    fun puzzles(contexto: Context, paquete: String): List<Puzzle> {
        val texto = leer(contexto, "$paquete.json") ?: return emptyList()
        val raiz = JSONObject(texto)
        val lista = raiz.optJSONArray("ejercicios") ?: return emptyList()
        val salida = ArrayList<Puzzle>(lista.length())
        for (i in 0 until lista.length()) {
            val o = lista.getJSONObject(i)
            val sols = ArrayList<List<String>>()
            val arr = o.optJSONArray("soluciones")
            if (arr != null) {
                for (j in 0 until arr.length()) {
                    val linea = arr.getJSONArray(j)
                    sols.add((0 until linea.length()).map { linea.getString(it) })
                }
            }
            val temas = ArrayList<String>()
            o.optJSONArray("temas")?.let { arr ->
                for (k in 0 until arr.length()) temas.add(arr.getString(k))
            }
            salida.add(
                Puzzle(
                    fen = o.getString("fen"),
                    soluciones = sols,
                    tipo = o.optString("tipo", ""),
                    distancia = o.optInt("distancia", raiz.optInt("nivel", 0)),
                    id = o.optString("id", ""),
                    rating = o.optInt("rating", 0),
                    temas = temas,
                    url = o.optString("url", ""),
                    fenAntes = o.optString("fen_antes", ""),
                    previa = o.optString("previa", "")
                )
            )
        }
        return salida
    }

    fun finales(contexto: Context): List<Final> {
        val texto = leer(contexto, "posiciones.json") ?: leer(contexto, "finales.json") ?: return emptyList()
        val lista = JSONObject(texto).optJSONArray("finales") ?: return emptyList()
        val salida = ArrayList<Final>(lista.length())
        for (i in 0 until lista.length()) {
            val o = lista.getJSONObject(i)
            salida.add(
                Final(
                    nombre = o.getString("nombre"),
                    fen = o.getString("fen"),
                    idea = o.optString("idea", ""),
                    blancasJuegan = o.optBoolean("blancas_juegan", true)
                )
            )
        }
        return salida
    }

    private fun leer(contexto: Context, nombre: String): String? = try {
        contexto.assets.open("ejercicios/$nombre").bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        null
    }
}
