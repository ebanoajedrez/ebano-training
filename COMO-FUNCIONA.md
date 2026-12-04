# Cómo funciona por dentro

App Android nativa en **Kotlin**, sin AndroidX ni Compose: vistas clásicas y un `Activity` por
pantalla. 40 ficheros, unas 6.200 líneas. Compila con Gradle 8.9 y JDK 17; `minSdk 24`,
`targetSdk 34`. Paquete `es.ebano.training`.

## Las piezas

| Fichero | Qué hace |
|---|---|
| `BoardView.kt` | El tablero: dibuja, gira, arrastra, flechas, sombreado de la jugada previa, promoción |
| `Partida.kt` | Modelo de partida en **árbol**: línea principal y variantes, navegación, PGN |
| `Pgn.kt` | Leer y escribir PGN (cabeceras, `SetUp`/`FEN`, comentarios) |
| `MotorMaia.kt` | Maia por ONNX Runtime: la red recibe la posición y devuelve probabilidad por jugada |
| `MotorStockfish.kt` | Stockfish por UCI como proceso; `libstockfish.so` en `jniLibs` |
| `Analisis.kt` | Precisión por jugada (fórmula de Lichess), clasificación y errores por fase |
| `Explicar.kt` | Hechos medidos de cada jugada: material, piezas colgadas, jaques, enroques, centro |
| `Informe.kt` | El texto del informe en castellano, por secciones |
| `Biblioteca.kt` | La base SQLite de 387.000 ejercicios: consultas por tema y nivel, importación |
| `Aprende.kt` | Parser de PGN de estudios: capítulos, jugadas y comentarios |
| `Finales.kt` | Los 87 finales de listudy, agrupados en 12 categorías |
| `Preparacion.kt` / `Descargas.kt` | La descarga inicial: modelos, red del motor y biblioteca |
| `Perfil.kt` / `Fide.kt` | Nombre, FIDE ID y Elo; consulta de la ficha oficial |
| `Sonidos.kt` | Sonidos de Lichess (movimiento, captura, jaque, mate, error) con `SoundPool` |

## Decisiones que importan

**Maia en el móvil, no en un servidor.** El modelo se pasa a ONNX con pesos int32 y se ejecuta con
ONNX Runtime. El de 23M ocupa 88 MB y tarda ~53 ms por jugada en el emulador. Se descarga aparte para
que el APK se quede en 17 MB.

**Stockfish compilado para Android.** Se compila con el NDK y `-DNNUE_EMBEDDING_OFF` (sin la red
embebida) y se le pasa la red `.nnue` por UCI. Así el binario baja de 96 MB a **1,4 MB**.

**El análisis no usa IA generativa.** Cada jugada se explica con hechos que se pueden comprobar
(material antes y después, piezas atacadas sin defender, jaques, enroques detectados por el movimiento
del rey) y plantillas en castellano. Se probó un modelo de lenguaje y se descartó: inventaba amenazas.

**La biblioteca es SQLite, no CSV.** 387.000 posiciones con índice por `rating`, `dif` y `themes`.
El CSV de origen (50 MB) se convierte **en el teléfono** al instalarlo; las jugadas se guardan en UCI
y se pasan a notación al cargar cada ejercicio.

**El FEN de Lichess es el de antes de la jugada del rival.** Es la causa del error más difícil que he
tenido: hay que aplicar esa jugada y jugar desde la posición resultante. Lo comprueba
`tools/comprobar_temas.py` (300 posiciones por tema).

**Todo el estado del alumno vive en el teléfono**: partidas en `files/partidas/`, perfil en
`SharedPreferences`, biblioteca en `files/biblioteca.db`. No hay cuentas ni sincronización.

## Los generadores (Python)

| Script | Qué produce |
|---|---|
| `tools/generar-ejercicios.py` | Los paquetes del APK (mates, patrones, táctica) desde la base de Lichess |
| `tools/biblioteca.py` | La biblioteca de 50 MiB con reparto 25/50/25 por dificultad y round-robin por tema |
| `tools/db_desde_csv.py` | Convierte cualquier CSV de Lichess en la base SQLite de la app |
| `tools/finales_listudy.py` | Descarga los finales de listudy y los verifica uno a uno con Stockfish |
| `tools/estudios.py` + `estudios_elegir.py` | Busca estudios en castellano, puntúa texto y los empaqueta |
| `tools/informe.py` | El mismo informe del análisis, pero en el ordenador |
| `tools/comprobar_temas.py` | Verifica que cada tema es lo que dice ser |

## Pruebas

- `app-android/app/src/test/` — `PartidaTest` (árbol, variantes, PGN) y `AnalisisTest` (análisis real
  contra el Stockfish de escritorio: número de jugadas, secciones y cifras del informe).
- `tools/comprobar_temas.py` — 300 posiciones por tema, sin fallos.
- Pruebas a mano en emulador con capturas: cada versión se comprueba así antes de publicarse.
