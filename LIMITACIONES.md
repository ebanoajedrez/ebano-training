# Limitaciones

Lo que la app **no** hace bien todavía, sin adornos. Es la lista que yo miraría antes de fiarme.

## Del análisis

- **No explica estrategia.** El comentario dice hechos que se pueden medir (material, piezas
  colgadas, jaques, enroques, centro), no «esto es una debilidad de casillas claras». Se intentó con
  un modelo de lenguaje y se descartó porque inventaba amenazas.
- **Precisión aproximada.** La fórmula es la de Lichess (variación de la evaluación jugada a jugada).
  Sirve para comparar tus partidas entre sí, no como número absoluto.
- **Profundidad 12 por defecto.** En un móvil modesto el análisis puede tardar más que los ~30 s
  medidos en el emulador. No lo he medido en un teléfono real.
- **Los informes son en castellano y solo en castellano.**

## De los ejercicios

- **Dependen de la base de Lichess**: 387.000 posiciones de un paquete de 50 MB preparado aparte. Si
  alguien quiere el paquete completo de Lichess (millones), tiene que generarlo con `tools/biblioteca.py`.
- **La solución es la de Lichess**, una sola línea principal. Si el motor encuentra otra jugada que
  también gana en un ejercicio de táctica, la app la marca como incorrecta.
- **Los temas son los de Lichess**: un ejercicio puede estar etiquetado `mateIn2` y `fork` a la vez y
  salir en los dos sitios.

## De los estudios (Aprende)

- **Solo se recorre la línea principal.** Las variantes que el autor mete entre paréntesis no se
  pueden navegar: se descartan al leer el PGN.
- **Sin flechas ni colores del autor.** Los `[%cal …]` y `[%csl …]` de Lichess se quitan del texto y
  no se dibujan en el tablero.
- **Los textos son de sus autores** (no míos): pueden tener erratas, emojis o quedarse a medias. Se
  incluyen con enlace a cada estudio en Lichess.

## De la app en general

- **Solo Android**, y solo en castellano. No hay versión iOS ni web.
- **Sin cuentas ni sincronización**: si se pierde el móvil, se pierden las partidas guardadas. La
  exportación es PGN a mano.
- **La primera descarga depende de terceros**: los modelos están en Hugging Face y la biblioteca en
  Google Drive. Si esos enlaces cambian, hay que tocar `Modelos.kt` y `Preparacion.kt`.
- **El buscador de FIDE lee la ficha pública** de ratings.fide.com. Si cambian el HTML, deja de
  funcionar (y entonces se escriben los Elo a mano).
- **Maia juega, no explica**: no dice por qué mueve.
- **No hay control de tiempo** (reloj) ni partidas contra otra persona en el mismo móvil, más allá de
  lo que se puede montar en el tablero de registrar partidas.

## De la calidad del código

- Hecho por encargo, no por un equipo: hay clases grandes (`BoardView`, `PracticaActivity`) que
  agradecerían dividirse, y el estilo es el que ha salido de iterar sobre la app funcionando.
- **Las pruebas automáticas son pocas**: cubren el modelo de partida y el análisis, no la interfaz. La
  interfaz se prueba a mano en el emulador con capturas (están en `capturas/`).
- **Medido solo en emulador** (Android 14, x86_64): latencia de Maia, tiempos de análisis y consumo de
  memoria no están medidos en móviles reales de gama baja.

Si encuentras algo de esta lista que ya no es verdad, abre un *issue*: la lista también sirve para
quitar cosas.
