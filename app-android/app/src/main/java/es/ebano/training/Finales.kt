package es.ebano.training

import android.content.Context
import org.json.JSONObject

/**
 * Los finales de listudy.org (AGPL-3), organizados igual que allí:
 * categorías → posiciones. Se generan con `tools/finales_listudy.py`
 * y se empaquetan en `assets/finales/finales.json`.
 */
object Finales {

    data class Posicion(
        val nombre: String,
        val fen: String,
        val ganan: Boolean,
        val idea: String
    )

    data class Categoria(
        val nombre: String,
        val descripcion: String,
        val posiciones: List<Posicion>
    )

    /** Todas las categorías, en el orden del paquete. */
    fun categorias(context: Context): List<Categoria> {
        val texto = try {
            context.assets.open("finales/finales.json").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            return emptyList()
        }
        val salida = ArrayList<Categoria>()
        try {
            val raiz = JSONObject(texto)
            val arr = raiz.optJSONArray("categorias") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                val lista = ArrayList<Posicion>()
                val fs = c.optJSONArray("finales") ?: continue
                for (j in 0 until fs.length()) {
                    val f = fs.getJSONObject(j)
                    val fen = f.optString("fen")
                    if (fen.isBlank()) continue
                    lista.add(
                        Posicion(
                            nombre = f.optString("nombre", "Final"),
                            fen = fen,
                            ganan = f.optString("meta", "w") == "w",
                            idea = f.optString("idea", "")
                        )
                    )
                }
                if (lista.isNotEmpty()) {
                    salida.add(
                        Categoria(
                            nombre = c.optString("nombre", "Finales"),
                            descripcion = c.optString("descripcion", ""),
                            posiciones = lista
                        )
                    )
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return salida
    }

    /** Cuántas posiciones hay en total. */
    fun cuantas(context: Context): Int = categorias(context).sumOf { it.posiciones.size }
}
