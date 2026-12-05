# ÉbanoTraining · app Android (fase 0)

APK de ajedrez **100 % sin conexión** para el club. Esta primera entrega es el esqueleto con el
**tablero virtual**: meter partidas a mano, validarlas con las reglas completas, guardarlas y
compartirlas en PGN.

## Cómo está organizada (0.7.0)

Inicio con tres entradas, en este orden: **Jugar contra Maia** · **Ejercicios** · **Registra tus
partidas**. Dentro de *Registra tus partidas* están las dos formas de meter una partida —**Importar
PGN** y **Escribir en el tablero**— y la lista de las ya registradas. Al abrir cualquiera, el tablero
trae el botón **Analizar**, igual que cuando se juega contra Maia.

## Qué hace ya

- Tablero táctil: eliges pieza, se marcan sus jugadas legales (punto) y las capturas (recuadro).
- Reglas completas: enroques, captura al paso, promoción con diálogo, jaque, mate, ahogado y tablas.
- **Meter una partida** jugando las dos partes; notación algebraica calculada sola.
- **Deshacer** y **girar tablero**, con letras de columna debajo y números de fila a la derecha.
- **Mover de dos maneras**: tocando origen y destino, o **arrastrando la pieza** con el dedo.
- **Navegar por la partida**: ⏮ ◀ ▶ ⏭ con contador «jugada N de M», y tocando cualquier jugada de la
  lista (también las de una variante) para saltar a ella.
- **Variantes (líneas)**: si mueves en una posición anterior, la jugada entra como **variante** y la
  línea original se conserva; el contador avisa «· var» cuando estás dentro de una. La lista muestra
  el árbol completo con las variantes entre paréntesis.
- **Menú por jugada** (pulsación larga en la lista, como en Lichess): ir a esa jugada · subir la
  variante a línea principal · fusionar (quitar solo esa jugada y empalmar lo que venía después) ·
  borrar desde ahí.
- **PGN con variantes** al exportar: `1. e4 (1. d4) 1... e5` — y al importar, las variantes del PGN
  se reconstruyen en el árbol.
- **Flechas de análisis**: pulsación larga y arrastre de una casilla a otra; se borran solas al
  cambiar de posición (pulsación larga sin arrastrar las quita todas).
- **Notación con figurinas** (♘ ♗ ♖ ♕ ♔ / ♞ ♝ ♜ ♛ ♚) en pantalla, que es idioma-neutral; el PGN se
  guarda y se comparte con letras (N, B, R, Q, K), como manda el estándar.
- **Guardar** en la app (archivos `.pgn`) y lista de partidas con fecha.
- **Importar PGN** desde el selector de archivos (limpia comentarios y variantes).
- **Compartir PGN** con cualquier otra app (Lichess, ChessBase, WhatsApp, correo) o **copiar** al
  portapapeles.
- Sin permisos, sin internet, sin telemetría.

## Jugar contra Maia

- Botón **Jugar contra Maia** en la pantalla de inicio, con selector de nivel (600-2400).
- **Maia-3 23M o 5M** en ONNX, en el propio móvil, sin conexión.
- El modelo **no va dentro del APK**: se importa una vez como archivo `.onnx` (con el selector de
  archivos) y se queda en el almacenamiento privado de la app. Así el APK es de 36 MB en vez de 130.
- Maia responde en segundo plano; el tiempo por jugada se muestra arriba a la derecha.

Medido en el emulador Android 14 (x86_64 con gráficos por software): **34 ms por jugada con el 5M y
53 ms con el 23M**. En un móvil ARM real debería ir igual o mejor.

## Biblioteca de Lichess (0.15.0)

- **188.000 posiciones** y **51 MB** en SQLite, sacadas de la base pública de Lichess (CC0), con
  filtros de calidad y reparto por dificultad (74.000 fáciles, 76.000 medias, 38.000 difíciles).
- Pantalla **Biblioteca** con el **árbol de los 73 temas**: Mates (mate en 1…5, coz, pasillo, Boden,
  árabe, ópera, Pillsbury…), Táctica (horquilla, clavada, rayos X, desvío, sacrificio…), Finales
  (peones, torres, alfiles…), Aperturas y Otros, cada uno con su número de posiciones.
- Se elige tema y dificultad, y salen 30 posiciones al azar para resolver con el mismo tablero de los
  ejercicios (lado correcto, jugada previa sombreada, pista y solución).
- El `.db` no va en el APK: se importa una vez (`Ejercicios → Biblioteca → Importar`), como los modelos.

## Análisis con tablero (0.12.0)

- Al **terminar una partida contra Maia**, la app pregunta «¿Ver el análisis?». También está el botón
  **Analizar** siempre, en la partida y en las registradas.
- La pantalla de análisis trae el **tablero** con la partida, las flechas **⏮ ◀ ▶ ⏭** para ir y volver
  jugada a jugada y, a la izquierda del tablero, la **barra de evaluación** (blanco abajo, negro
  arriba), que se mueve con la jugada que estás viendo.
- Debajo, el comentario de esa jugada: número, jugada en figurinas, **marca de Lichess** (?!, ?, ?? en
  ámbar/rojo; !, !! en verde), la probabilidad de ganar antes y después y, si falló, lo que pedía la
  posición.
- Botones **◀ Momento / Momento ▶**: saltan de una jugada marcada a la siguiente, sin ir una a una.
- El **número exacto** de la evaluación (+5.3, −4.5, Mate) va encima de la barra.
- El botón **Informe** abre el informe completo (el de siempre) para leerlo, guardarlo o compartirlo.

## Gamificación y FIDE por nombre (0.30.0)

- **EBANELO** (800 de salida): +8 por ejercicio resuelto (+4 con pista), −3 al fallar, partida ganada
  +15 y el nivel del rival, tablas +5, derrota −5, finales ×1,5 y análisis +5. Se guarda el máximo.
- **Peones, caballo y estrella**: 3 peones al día (partida, 5 ejercicios, análisis) dan el caballo
  (+10); tres días seguidos con caballo dan la estrella (+50). Racha visible en la portada.
- **Límite de una hora**: `Sesion` cuenta el tiempo en primer plano con `ActivityLifecycleCallbacks`;
  a los 60 minutos abre `LimiteActivity` (descansar o cinco minutos más, dos veces).
- **FIDE por nombre**: `Fide.buscarPorNombre` usa `incl_search_l.php` de ratings.fide.com (hay que
  mandar `Referer` y `X-Requested-With`), normaliza a mayúsculas sin tildes y devuelve id, nombre,
  federación y los tres Elo.
- Pantalla `ProgresoActivity` con EBANELO, peones, racha, tiempo y los últimos días.

## Solo biblioteca, sin límite de tanda (0.27.0)

- Fuera los paquetes de ejercicios que venían dentro del APK: **todos los ejercicios salen de la
  biblioteca** (387.000). Si aún no está descargada, la pantalla de Ejercicios ofrece el botón para
  descargarla.
- Al llegar al final de una tanda de 40 **se piden más** automáticamente y no se repiten los vistos
  (comprobado en el emulador: «43 de 79» tras pasar de la primera tanda).
- Verificado en una instalación limpia: se descargan los **tres archivos** (Maia 92 MB, red de
  Stockfish 98 MB, biblioteca 129 MB), la app dice «Todo listo» y después Maia carga y los ejercicios
  salen de la base.

## Arreglo de los ejercicios (0.26.1)

- La posición del ejercicio se montaba mal cuando la biblioteca venía del **CSV**: el FEN del CSV es
  el de antes de la jugada del rival y el código comprobaba que coincidiera con el de después, así que
  se caía otra vez a la posición previa (turno del rival). Ahora se aplica la jugada del rival y se
  juega desde ahí: la bombilla y «Ver solución» vuelven a funcionar.
- Comprobado en el emulador con Mate en 1 (promoción de dama con mate) y Mate en 2 (línea completa
  hasta el mate), y con 300 posiciones por tema verificadas aparte: `mateIn1` → 1 jugada, `mateIn2` →
  3, `mateIn3` → 5, todas terminando en mate.

## Aprende con packs de verdad (0.26.0)

- Dentro del APK van **7 packs en castellano** con texto largo, elegidos de los estudios públicos de
  Lichess (270 capítulos en total):
  - *100 Finales que hay que saber 3* (64 cap.)
  - *Finales Torre: 100 Finales que hay que saber* (64 cap.)
  - *Motivos y temas tácticos · 1ra parte* (55 cap.)
  - *ATAQUES AL ENROQUE* (26 cap.)
  - *Ejercicios de trampas de apertura* (25 cap.)
  - *Apertura Bird* (24 cap.)
  - *A3. 1. e4 contra la Francesa* (10 cap.)
- **Añadir un PGN propio**: botón arriba; el archivo se copia a `files/aprende/` y sale como un pack
  más, con todos sus capítulos. Manteniendo pulsado un pack añadido se puede quitar.
- El generador (`tools/estudios.py` + `tools/estudios_elegir.py`) puntúa los estudios por cantidad de
  texto y porcentaje de castellano, y guarda como mucho dos por tema.

## Instalación automática (0.25.0)

- Al abrir la app por primera vez se baja sola **Maia, la red de análisis y la biblioteca** (unos
  300 MB), con barra de progreso. Nada de importar archivos a mano: si se corta, se reintenta desde
  Ajustes ⚙; y hay un «Seguir sin descargar» para entrar sin conexión.
- La biblioteca llega como **CSV** y la app la convierte a SQLite **en el propio teléfono**
  (`Biblioteca.instalar`): se guardan las jugadas en UCI y al cargar cada ejercicio se pasan a
  notación. En el emulador: 49 MB descargados y base de 129 MB lista en minuto y medio.
- En Ejercicios desaparece «Importar biblioteca»: se entra y ya está Mate en 1, Mate en 2…

## Ejercicios por tipo (0.24.0)

- Fuera la mezcla. La pantalla de Ejercicios es una lista por tipos, con su recuento:
  **MATES** (Mate en 1, 2, 3, 4 y 5 o más) → **PATRONES DE MATE** (Anastasia, Boden, cola de milano,
  charreteras, pasillo, coz…) → **TÁCTICA** → **FINALES EN EJERCICIO** → **FINALES DE VERDAD**.
- Cada fila pregunta la dificultad (todas, fácil, medio, difícil) y arranca la práctica.
- Arriba sigue **Importar biblioteca (.db)**, como antes. Sin biblioteca se usan los paquetes del APK.
- Todos los temas de Lichess con nombre en castellano (73 de 73).

## Aprende por packs (0.23.0)

- En la portada, **Aprende** va debajo de «Practicar posiciones». Los ejercicios vuelven a su menú
  de siempre (mates, patrones, táctica, biblioteca, finales).
- Dentro de Aprende se ve cada **pack** —un archivo PGN— con su nombre de estudio y el nombre del
  archivo («torre-peon-contra-torre.pgn · 40 capítulos»); se despliega y salen todos los capítulos
  numerados. Cada capítulo abre el tablero con ⏮◀▶⏭ y el comentario del autor.
- Para añadir packs: deja el `.pgn` en `assets/aprende/` (los que viajan con el APK) o en
  `files/aprende/` del teléfono. El nombre del pack sale de la cabecera `StudyName`.

## Ajustes y FIDE (0.22.0)

- **Ajustes** (engranaje ⚙ arriba a la derecha, en la portada): nombre y apellidos, **FIDE ID** con
  botón **Buscar** que trae de la ficha oficial el nombre y los Elo de **clásico, rápido y blitz**;
  sonidos on/off; y **Descargar todo** (Maia 23M + red de análisis + biblioteca del club) con barra de
  progreso. Lo que se pone aquí es el nombre que va luego en las cabeceras de los PGN.
- **Aprende**: los estudios de Lichess en PGN, capítulo a capítulo, con el tablero, flechas ⏮◀▶⏭ y el
  comentario del autor debajo. Viene incluido el estudio de finales de torre y peón contra torre
  (40 capítulos); basta con dejar más `.pgn` en `assets/aprende/` o en `files/aprende/`.

## Oponente, mezcla y variantes (0.21.0)

- En «Practicar posiciones» se juega **contra Stockfish** (juego exacto, que es lo que enseña un final),
  y el botón **Oponente** de la partida cambia a **Maia** cuando quieras. El nivel también manda en el
  motor: 600 → profundidad 1, 2400 → profundidad 14.
- **Ejercicios → Mezcla (todo al azar)**: 30 posiciones de todos los paquetes (mates, patrones,
  táctica) más 20 al azar de la biblioteca grande, mezcladas y barajadas.
- **Análisis con variantes**: en la pantalla de análisis puedes **mover las piezas**. Se crea una
  variante en la lista (entre paréntesis) y Stockfish evalúa la posición al momento: barra, número,
  flecha con la mejor jugada y el SAN recomendado. Con ⏮ ◀ vuelves a la partida.

## Finales de listudy.org (0.20.0)

- «Practicar posiciones» mantiene arriba **Montar una posición** y debajo el **árbol de finales**
  con la misma organización que listudy.org: 12 categorías que se despliegan (Jaque mate, Rey y peón,
  Alfiles y peones, …) y dentro cada posición con su número y el lado que mueve.
- **87 posiciones** descargadas de listudy.org y **verificadas una a una con Stockfish**
  (si el motor no confirma «ganan»/«tablas», la posición se descarta). Generador: `tools/finales_listudy.py`.
- Al tocar una posición: idea en una línea y **Jugar contra Maia** desde ahí.

## Ejercicios con motor (0.19.0)

- En cada ejercicio hay **«Flechas: sí/no»**: dibuja la **flecha de la jugada buena** antes de que muevas.
- Botón **«Analizar»**: lleva la línea que llevas hecha al análisis completo — **barra de evaluación**,
  **lista de jugadas** (tocable, como en una partida), comentario de cada jugada, momentos y, si
  activas **Stockfish**, sus flechas.
- Arreglado el sonido de **captura** en las jugadas de Maia (el SAN se calculaba después de mover).
- Arreglado el análisis de posiciones que **no empiezan en la posición inicial** (ejercicios y
  finales): el PGN lleva `SetUp`/`FEN` y el análisis arranca desde ahí.

## Montar posiciones y motor a la vista (0.17.0)

- En **Practicar posiciones** hay un botón **«Montar una posición (tablero o FEN)»**: un tablero
  virtual con la paleta de piezas (con sus dibujos, blancas y negras bien distintas). Se toca una
  casilla vacía y se coloca la pieza elegida; **tocar una pieza ya puesta le cambia el color**, y
  **arrastrarla la mueve** a otra casilla. Debajo sale el **FEN** que se está construyendo, y hay
  **«Pegar FEN»** para traer una posición de un estudio o de cualquier sitio.
- Desde ahí, **Jugar contra Maia** arranca la partida en esa posición exacta.
- En el análisis, botón **«Stockfish: sí/no»**: al activarlo dibuja una **flecha con la jugada que
  propone el motor** en la posición que estés viendo, y la actualiza al moverte por la partida.

## Menú y sonidos (0.16.0)

- Inicio: **Jugar contra Maia · Ejercicios · Practicar posiciones · Registra tus partidas**.
- **Ejercicios** abre directamente la **biblioteca de Lichess** (árbol de temas); los packs pequeños
  siguen accesibles desde ahí («usar los ejercicios incluidos»).
- **Practicar posiciones**: **10 finales** (rey y peón, oposición, torre y peón, dama contra peón,
  alfiles del mismo color, dos contra uno…) para jugarlos contra Maia desde la posición. Los finales
  son lo único que se queda de la lista; las estructuras de medio juego se han quitado.
- **Sonidos**: el jaque y el mate ahora suenan de verdad (los de Lichess para esos dos son un enlace a
  un archivo de silencio; se han generado dos avisos propios).
- **Fin de partida en el tablero**: el rey del que pierde queda en rojo con **bandera roja**, el del
  que gana en verde con bandera verde, y en tablas los dos en gris.

## Sonidos (0.11.0)

- Los sonidos son los de **Lichess** (mover, comer, jaque, mate, error), copiados de su repositorio
  y convertidos a OGG: van en `res/raw`, pesan 45 KB entre todos y se cargan con `SoundPool`.
- Suenan en todas las pantallas con tablero: partidas, Maia, ejercicios y al mover en las variantes.

## El análisis necesita la red de Stockfish

- El motor va dentro del APK, pero **su red neuronal (94 MB) no**. Antes, si faltaba, el motor moría
  y el análisis daba «Stream closed» / «EPIPE (Broken pipe)».
- Ahora, al pulsar **Analizar** sin red, la app ofrece **descargarla** (94 MB, una vez), con progreso y
  comprobación SHA-256. Si el motor se cae por falta de memoria, el mensaje lo dice en castellano.

## El modelo de Maia se descarga solo (0.9.0)

- La primera vez que se pulsa **Jugar contra Maia** ofrece **descargar** el modelo: 23M (88 MB,
  recomendado) o 5M (21 MB, para móviles modestos), con barra de progreso, cancelación y
  **comprobación de la huella SHA-256** antes de usarlo.
- Se baja **una sola vez** y queda en el teléfono: a partir de ahí todo funciona sin conexión.
- La app solo pide permiso de **INTERNET** para esto; jugar, analizar y los ejercicios no tocan la red.
- Sigue estando la opción de **importar un .onnx** que ya se tenga en el móvil.
- Dirección de descarga en `Modelos.CATALOGO`: hoy es el sitio público donde están publicados
  (Hugging Face, sin registro). Cuando el proyecto esté en GitHub se cambia esa constante por la
  dirección de la release.

## Ejercicios (0.8.0)

- **Mate en 1 · 150**, **Mate en 2 · 150**, **Mate en 3 · 100**, **Patrones · 200** (pasillo, coz,
  árabe, opera, Pillsbury…), **Táctica · 400** (horquilla, clavada, rayos X, desvío, atracción, pieza
  colgada…): 1.000 posiciones.
- Todos los puzzles vienen de la **base pública de Lichess (CC0)**, ya verificados por ellos: se
  convierten a SAN y se meten en el APK como JSON (76 KB en total). No hace falta conexión ni motor.
- La **última jugada va sombreada en verde** (como en Lichess), también la del rival que creó la
  posición del ejercicio.
- En los de varios movimientos se juega **jugada a jugada**: tú mueves, la app contesta con la
  defensa y sigues tú («te toca 2 de 2»). Si te equivocas, solo se deshace esa jugada.
- Botón **💡**: la primera pulsación marca la pieza, la segunda dibuja la jugada entera con una flecha.
- Cada ejercicio guarda los datos de Lichess (`id`, `rating`, `temas`, `url` de la partida), la
  posición y la jugada previa del rival.
- Hay mates **de blancas y de negras** (más o menos mitad y mitad): se juega siempre con el lado que
  mueve y, si son las negras, el tablero se gira para verlo desde tu lado.
- **Finales típicos · 8** (rey y peón, oposición, torre y peón, dama contra peón, alfiles del mismo
  color, dos contra uno…): se lee la idea y se juega **contra Maia desde esa posición**.

## Analizar la partida

- Botón **Analizar** en el tablero (también en la pantalla de Maia).
- **Stockfish 19** compilado para Android y ejecutado como proceso UCI, a profundidad 12, en el propio
  teléfono.
- Las jugadas salen con los **símbolos de las piezas** (♘f3, ♗xd7) también en el informe; el PGN
  que se comparte sigue en letras, como manda el estándar.
- Calcula precisión con la fórmula de Lichess, clasifica cada jugada (buena / imprecisión / error /
  error grave), enseña los momentos que más costaron y escribe el **informe humano**: cómo fue, los
  números, dónde falló el rival, lo que hiciste bien, tu patrón de error y el plan de la semana.
- Medido en el emulador: una partida de liga de **38 jugadas (75 plies) se analiza en ~30 s**.
- La red de Stockfish (`nn-1a298aa575a0.nnue`, 94 MB) va como **paquete**: se copia una vez a la app,
  igual que el modelo de Maia. El binario del motor, sin la red, pesa **1,4 MB**.

## Qué no hace todavía

- Sin análisis con Stockfish, sin ejercicios y sin seguimiento (fases 2-4).
- Sin reloj, sin posiciones de salida guardadas (siguiente paso) y sin terminar la partida por
  abandono (se guarda sola al salir).

## Comprobado

- 8 pruebas JUnit en verde (`./gradlew :app:testDebugUnitTest`).
- Instalada y probada en un emulador Android 14 (Pixel 5): partida metida a mano
  (1.e4 e5 2.Nf3), guardada, reabierta, girada, compartida y un PGN importado desde Descargas.
- Capturas en `../capturas/`.

## Compilar

Necesita JDK 17 y el SDK de Android (compileSdk 34).

```bash
export JAVA_HOME=/ruta/al/jdk-17
export ANDROID_HOME=/ruta/al/Android/Sdk
./gradlew :app:assembleDebug          # APK en app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # 8 pruebas de reglas y PGN
```

`local.properties` debe apuntar al SDK (`sdk.dir=...`).

## Estructura

| Archivo | Papel |
|---|---|
| `ChessSession.kt` | Estado de la partida: reglas, jugadas, SAN, resultado |
| `Pgn.kt` | Escribir y leer PGN (cabeceras, números, comentarios, variantes) |
| `GameStore.kt` | Partidas guardadas como `.pgn` en el almacenamiento privado |
| `BoardView.kt` | Tablero dibujado a mano (Canvas), selección y jugadas legales |
| `MainActivity.kt` | Inicio: nueva partida, importar, lista de partidas |
| `BoardActivity.kt` | Tablero, deshacer, girar, guardar, compartir, copiar |
| `tools/svg2vector.py` | Convierte las piezas SVG de Lichess a `VectorDrawable` |
| `app/src/test/...` | 8 pruebas JUnit de reglas, notación y PGN |

## Dependencias

- [chesslib](https://github.com/bhlangonijr/chesslib) 1.3.3 (Apache 2.0): reglas, FEN y notación.
- Piezas: conjunto `cburnett` de Lichess (Colin M.L. Burnett, GPLv2+), convertidas a vectorial.

Licencia del proyecto: **AGPL-3.0**.
