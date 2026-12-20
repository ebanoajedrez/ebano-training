# Historial de cambios

Todo lo que cambia en ÉbanoTraining, de lo más nuevo a lo más viejo. Las versiones publicadas están
en [Releases](https://github.com/ebanoajedrez/ebano-training/releases).

## 0.63.1 — 20 de diciembre de 2026 · Barra de fases (A · M · F) e informe en orden

- **Barra de fases en la gráfica**: encima de la curva hay tres tramos con su letra y su nombre
  — **A · Apertura**, **M · Medio juego** y **F · Final** — cada uno con su color, y líneas
  verticales que cortan la curva donde empieza cada fase. Si un tramo es muy corto se queda en la
  letra (F). Las partidas que no salen de la apertura muestran un solo tramo: A · Apertura.
- **El informe va en orden de jugada**: los tres momentos que más costaron salen ahora por el orden
  en que se jugaron (primero el que vino antes), no del peor al menos malo; igual que el resto de
  listas. La frase «la partida se decidió en la jugada…» usa el error grave más gordo.
- Comprobado en el emulador con una partida de 32 jugadas: A · Apertura hasta la 11, M · Medio
  juego hasta la 29 y F · Final en las últimas; precisión 97 % / 98 % y 6 centipeones de pérdida.

## 0.63.0 — 19 de diciembre de 2026 · Gráfica de evaluación y porcentajes como Lichess

- **Gráfica de evaluación en el informe**, como la del análisis de Lichess: la probabilidad de ganar
  de las blancas a lo largo de la partida, con el área clara cuando va ganando el blanco y oscura
  cuando el negro, la línea naranja de la evaluación y las tres fases (apertura · medio juego · final)
  separadas por líneas con su nombre. **Tocando la gráfica se va a esa jugada** del análisis.
- **Porcentajes por jugador**: precisión global, **precisión por fase** (apertura / medio juego /
  final) y **pérdida media en centipeones** (ACPL), además de imprecisiones, errores y errores graves.
- **Fórmulas y cortes calcados de Lichess** (su `AccuracyPercent.scala` y `scalachess/Divider.scala`):
  - El +1 de bonificación por incertidumbre en la exactitud de cada jugada.
  - Exactitud global = media entre la media ponderada por volatilidad y la media armónica.
  - Fases según piezas menores y mayores que quedan, trasera desarrollada y peones dispersos.
  - ACPL con las evaluaciones limitadas a ±10 peones.
- **Botón «Revisar mis errores (blancas/negras)»**: salta a tu peor error y te deja el análisis puesto
  en esa jugada para repasarlo.
- **Arreglado de paso**: la lista de evaluaciones iba desfasada una jugada (llevaba la inicial dentro),
  así que la barra y la gráfica estaban corridas; ahora cada evaluación corresponde a su jugada.
- **Cinco pruebas nuevas** de las métricas (partida perfecta, error grave, ACPL, corte de fases,
  tablero tras la apertura): 51 en verde.

## 0.62.11 — 8 de diciembre de 2026 · Precisión de verdad y PGN que abre en cualquier sitio

- **La precisión estaba mal calculada**: se le pasaban centipeones a la fórmula de Lichess, que los
  espera en puntos de probabilidad. Por eso Maia sacaba un 45 % con jugadas normales. Ahora se mide
  sobre la probabilidad de ganar de antes y de después, y los números cuadran.
- **La pérdida se mide desde el que mueve**: si juegas con blancas y la valoración baja, es error tuyo;
  si juegas con negras y sube (a favor de las blancas), también es tuyo. Antes se medía siempre con los
  ojos de las blancas y con negras salía al revés.
- **Dos pruebas nuevas** que analizan una partida con negras y otra con blancas y fallan si se cruzan
  las precisiones o si el mate no se marca en contra (46 pruebas en verde).
- **El PGN del análisis ya no da problemas**: botón «Compartir PGN con las marcas» con dos opciones,
  **Guardar como .pgn** (fichero de verdad, el que abren Lichess, ChessBase y compañía) o compartir el
  texto. Se limpian las comillas y los saltos de línea de las cabeceras, las llaves de los comentarios,
  los NAG van como `$3`, `$4`… y el texto se ha validado con python-chess sin un solo aviso.
- Los decimates con coma (−1,4) y el espacio tras el paréntesis de las variantes, como pide el formato.

## 0.62.10 — 8 de diciembre de 2026 · Arreglado el signo de las valoraciones

- **El fallo gordo**: Stockfish da los centipeones desde el lado que mueve, no siempre desde las
  blancas, y la app a veces los daba la vuelta. Resultado: jugando con negras (y a veces con blancas)
  el informe te ponía un 99 % de precisión y «0 errores» justo en la partida en la que regalabas piezas,
  y a Maia le cargaba los errores. Ahora el signo se deduce del FEN en `evaluar` y en `evaluarMultiPv`,
  con un solo criterio: **todo se cuenta desde las blancas y luego se pasa a tu lado**.
- **La barra tampoco mentía menos**: con negras el número va con tu signo (si vas perdiendo, negativo).
- **Las precisiones son de cada uno**: la tuya en tu fila y la del rival en la suya, sin cruces. La del
  rival ya no sale como un 1 % absurdo.
- **Los decimales con coma**, como se escribe en español: «de −1,4 a −5,9».
- **El PGN del análisis lleva las marcas y los comentarios**: botón **«Compartir PGN con las marcas»**
  en el informe, con los NAG (`!!`, `?`, `??`) y una nota por jugada, listo para abrir en Lichess.
- **Las cabeceras dicen quién es quién**: `White`/`Black` con el nombre del alumno y `Maia 1500`, más
  `WhiteElo`/`BlackElo` y el `Result`, para que al importar la partida no se confundan los bandos.

## 0.62.9 — 8 de diciembre de 2026 · Todo se mira desde tu lado de la mesa

- **Con negras, el tablero del análisis va girado** y la barra y el número se leen desde tus negras:
  si vas ganando sale en positivo a tu favor, no a favor de las blancas.
- **El informe tiene los números en bloque**, sin columnas: «Tú · 24 jugadas · precisión 26 %» y debajo
  «Maia 1500 · 24 jugadas · precisión 74 %». Ya no se desalinea aunque los nombres midan distinto.
- **Orden del informe**: los números, los momentos que más costaron, **las que llevan marca** (!!, !,
  !?), **las correctas** (hasta diez, con su jugada) y el patrón de error.
- **Patrón de error con reparto por fase**: cuántos fallos en apertura, medio juego y final, además del
  tipo (piezas sin defensa, capturas a mano, material, rey, técnica).
- **Fuera los relojes del plan**: ya no dice «15+10»; ahora pide una partida al día contra Maia **sin
  reloj**, pensando cada jugada.
- **La ventaja en peones se cuenta desde tu lado**: si juegas negras y vas perdiendo, el número sale en
  negativo, como debe ser.
- Un resultado vacío ya no sale como «*»: pone «partida sin terminar».

## 0.62.8 — 8 de diciembre de 2026 · Los botones ⏮ ◀ ▶ ⏭ ya funcionan contra Maia

- **Arreglado**: en la partida contra Maia los botones de navegación no hacían nada. Se calculaban mal
  las posiciones (solo miraban hacia atrás), así que ⏭ y ▶ no llevaban a ninguna parte y ⏮ se quedaba
  en la primera jugada. Ahora mueven de verdad por el árbol: principio, jugada atrás, jugada adelante y
  final.
- Y lo importante: **se puede volver atrás y jugar otra cosa**. La jugada nueva queda como **variante**
  de la partida (aparece entre paréntesis en la lista, por ejemplo «1. c4 e5» junto a «1. d4 d5»), con
  Maia respondiendo igual que siempre.

## 0.62.7 — 8 de diciembre de 2026 · La barra mueve los dos lados y el informe dice más

- **El selector de color** se coloca de una vez sobre el tablero (entre las filas 4 y 5, algo más
  arriba del centro) y ya no aparece arriba para bajar después.
- **La barra de evaluación se mueve también con las jugadas del rival**: se evalúan las dos partes, así
  se ve cómo responde Maia. Las notas y las marcas siguen siendo solo del alumno.
- **El informe mide a los dos**: tabla con jugadas, precisión, imprecisiones, errores y graves de cada
  bando (por ejemplo «tú 26 % · rival 74 %»), y debajo de cada jugada señalada sale su precisión.
- **Lo que hiciste bien** ya no es un número suelto: lista las jugadas con marca buena (!!, !, !?) y su
  precisión.
- **Tu patrón de error** dice de qué tipo fallaste (piezas sin defensa, capturas a mano que no se
  vieron, pérdidas de material, rey sin poner a salvo, técnica de final, cálculo) con un ejemplo de cada
  uno, en vez de solo un recuento.
- En «Registra tus partidas», el botón pasa a llamarse **«Tablero virtual»**.

## 0.62.6 — 8 de diciembre de 2026 · Buscar en el nombre, mates en negativo y ventaja en peones

- **Ajustes**: el botón **Buscar** está al lado de «Nombre y apellidos» (y sigue el de FIDE). Se ha
  quitado la tercera franja de «buscar por apellidos»: se escribe el apellido en el nombre y se pulsa
  Buscar.
- **La barra de evaluación**: el mate se escribe siempre en negativo — `#-3`, `#-2`, `#-1` — y `#`
  cuando la posición es mate. Nunca en positivo.
- **El comentario de cada jugada** en el análisis ya no habla de probabilidad: «Ventaja: +0,3 → +0,2».
- **Ir atrás en una variante**: comprobado que ◀ deshace la jugada de prueba y deja volver a proponer
  otra (en la versión anterior también se podía; si en tu móvil no va, es otra cosa y la busco).

## 0.62.5 — 8 de diciembre de 2026 · Peones en el informe, marcas que no se quedan y color centrado

- **El selector de color sale sobre el centro del tablero**, no sobre la pantalla: ya no tapa los peones
  blancos de la fila 1.
- **El informe habla en peones**, como en el club: «De +3,2 a −1,4 (se pierden 4,6 peones)» en vez de
  «de 61 % a 22 %». La lista de momentos costosos pide al menos medio peón para no llenarse de ruido.
- **Las marcas ya no se quedan pegadas**: la insignia solo se pinta si el tablero está exactamente en la
  jugada analizada. Al ir atrás o adelante con los botones, o al salirse de una variante, desaparece.
- **Marcas también en las variantes**: cuando mueves tú en el análisis y la jugada pierde material o
  posición, se juzga con las mismas reglas y sale su símbolo sobre la casilla («En tu variante: ? se
  pierden 1,2 peones»).

## 0.62.4 — 8 de diciembre de 2026 · Estudios del club, sin nombres de autor

- **Seis estudios nuevos** con nombres del club, sacados de los que pediste (los públicos):
  | Pack | Capítulos |
  |---|---|
  | Apertura: cómo jugarla con criterio | 53 |
  | Estrategia de medio juego | 11 |
  | Finales de peones: los básicos | 12 |
  | Finales de peones: casillas y oposición | 61 |
  | Finales de torre: Philidor y Lucena | 64 |
  | Mates típicos: los patrones de siempre | 28 |
- **Sin nombres de autor ni marcas**: `tools/preparar_estudios.py` descarga de Lichess y limpia
  `[Annotator]`, `[Event]`, `[StudyName]` y las menciones en los comentarios («Rey Enigma»,
  «pikopetar», «de la Villa», «chess.com», «hackatón»…). La fuente queda en `[Source]` para que se
  sepa de dónde viene, sin nombres a la vista.
- **Los packs viejos se borran solos**: al abrir Aprende, la app quita del teléfono los estudios del
  catálogo que ya no están (antes se quedaban mezclados con los nuevos).
- Los dos estudios «100 TIPS» que proponías están privados en Lichess y no se pueden exportar; se
  cubren con los de apertura y estrategia que sí están abiertos.

## 0.62.3 — 8 de diciembre de 2026 · El selector de color, pequeño y como Lichess

- Ya no sale una ventana con título ni texto: es una **tira pequeña, redondeada y translúcida** con tres
  reyes en horizontal (blanco, mitad blanco/negro y negro). Se toca uno y empieza; tocar fuera la cierra.
- Los iconos son las piezas de verdad, no símbolos de texto: el rey negro sale negro con su perfil
  blanco y el del medio está partido en dos.

## 0.62.2 — 8 de diciembre de 2026 · Configuración al empezar, estudios descargados y práctica

- **Primera vez**: en lugar de rellenar campos a ciegas, se abre la **pantalla de Configuración** para
  buscar la ficha por apellidos y nombre (o por FIDE) y elegir la tuya de la lista.
- **Aprende arranca vacío**: los estudios ya no van dentro del APK. La app mira el catálogo del club al
  abrirse y **se descarga sola los seis** (175 capítulos). Fuera el pack de ejemplo «Mates básicos del
  club».
- **Botón «Practicar»** en cada capítulo: pasa la posición al tablero para jugarla. En los capítulos
  interactivos se juega la línea del estudio (tú mueves, la app contesta); si te equivocas te lo dice y
  vuelves atrás. Si un capítulo no tiene jugadas, avisa de que es solo texto.
- **Selector de color como en Lichess**: tres iconos en vertical — rey blanco, dos reyes (al azar) y rey
  negro. Se toca uno y empieza la partida.

## 0.62.1 — 8 de diciembre de 2026 · Quién entrena desde el primer minuto y los estudios buenos

**Las dos ventanas de la primera vez**
- Al instalar: sale la ventana de **preparación** que baja Maia, la red de análisis y los ejercicios
  (ya estaba; ahora es la primera parada obligatoria).
- Después, cuando ya hay datos, sale **«¿Quién va a entrenar?»**: nombre y apellidos y **FIDE ID**
  (opcional). Si pones el FIDE, la app busca la ficha, guarda los tres Elo y pone el **EBANELO en tu
  Elo** (si todavía no habías hecho nada). Probado con un FIDE real: trajo nombre y 2073/2028/2028.

**Aprende con los estudios del club**
- Se sustituyen los 7 packs antiguos por **6 estudios de Lichess** (175 capítulos) elegidos para
  canterano de ~1500:
  | Pack | Capítulos |
  |---|---|
  | Principios de apertura | 11 |
  | Cómo jugar la apertura de ajedrez (con tests) | 53 |
  | 15 Finales de PEONES | 22 |
  | Finales de peones — casillas críticas/oposición | 17 |
  | Rook Endgames: Philidor y Lucena | 14 |
  | Basic Checkmate Patterns (400-1400) | 49 |
- **Capítulos interactivos**: los que en Lichess son `gamebook`/`play` se abren en modo práctica: juegas
  tú las jugadas de tu bando y la app contesta con la línea del estudio; si te equivocas te lo dice y
  vuelves a la posición.

**Lo que no se pudo traer**
- Tres de los estudios que pediste (**10 Estrategias** `BH77hfeU`, **Finales de Torres interactivo**
  `ODogHzJ4` y **Patrones de mate típicos** `V3QYACxP`) son privados: la exportación pública devuelve
  la página de bloqueo de Lichess, no el PGN. Se han puesto equivalentes públicos (Philidor/Lucena y
  Basic Checkmate Patterns). Para tener los originales hay que exportarlos desde tu cuenta y pasarlos
  como PGN propio.

## 0.62.0 — 8 de diciembre de 2026 · El análisis evalúa solo al alumno

**Solo se analiza al alumno**
- El informe y el tablero juzgan **únicamente las jugadas del alumno**. Las de Maia, Stockfish o el
  rival no se evalúan, no llevan marca y no entran en la precisión (antes se medía a los dos).
- El color del alumno se detecta comparando las cabeceras White/Black con el nombre del perfil; si no
  coincide ninguno, la app pregunta «¿Con qué color jugaste?» antes de analizar.
- La tabla del informe pasa a una sola fila (jugadas, precisión, imprecisiones, errores y graves del
  alumno) con la nota «Solo se analiza tu juego».

**Motor**
- `evaluarMultiPv()`: se piden las **dos mejores jugadas** de cada posición (MultiPV = 2) y se restaura
  MultiPV a 1 al terminar.
- **Bug de mates**: cuando había mate, `cp` se tomaba como 0 y la jugada salía como un desastre. Ahora
  el mate se convierte en ±(10000 − jugadas×10); si tras mover hay mate o tablas se resuelve sin
  llamar al motor.
- **Coronación de negras** en el análisis: se devuelven piezas negras (antes siempre blancas).
- **La mitad de tiempo**: si la jugada es una de las dos mejores, se reutiliza su evaluación en vez de
  lanzar otra búsqueda.

**Errores y aciertos nuevos**
- Umbrales en centipeones desde el punto de vista del alumno: imprecisión 0,80-1,49 (`?!`), error
  1,50-2,99 (`?`), error grave 3,00 o más (`??`), entrar en mate forzado o tirar una partida ganada.
- **No se regañan** las posiciones ya decididas: muy perdida (≤ −3,50), simplificación ganando, o mate
  largo cambiado por ventaja clara.
- Aciertos con sentido: `!!` brillante (con sacrificio real), `!` gran jugada (remate, única que
  sostiene o salvación) y `!?` defensa tenaz. **Nunca** por lo obvio: única jugada legal, recaptura,
  capturar una pieza colgada o las cuatro primeras jugadas.

**En pantalla**
- **Insignia sobre la casilla**: círculo de color con `!!` (turquesa), `!` (verde), `!?` (índigo),
  `?!` (ámbar), `?` (naranja) o `??` (rojo), con un tinte suave en la casilla, sin cortarse en los
  bordes ni con el tablero girado.
- Las marcas salen pegadas a la jugada en la lista y como **NAG** al exportar el PGN, solo en las del
  alumno.

**Otros**
- **Copia de seguridad**: en Ajustes, «Exportar mis datos (.zip)» e «Importar mis datos (.zip)» con
  perfil, progreso, ajustes, partidas guardadas y PGN de Aprende.
- En la preparación inicial ya no pone «Descargando» delante de «Preparando los ejercicios».
- Créditos en el repositorio (no en el APK): **Juan Febles**, monitor y responsable de la Cantera del
  Club de Ajedrez Ébano. Las reglas del proyecto están en `REGLAS.md`.
- **44 tests** en verde, con 11 nuevos de juicios y 3 de descarga.

## 0.61.1 — 7 de diciembre de 2026 · Limpieza del repositorio y catálogo automático

- **Capturas en .webp y a la mitad de tamaño**: 13 MB → 2,5 MB. Las 12 más recientes se quedan en
  `capturas/`; el resto pasa a `capturas/historico/`. Referencias del README actualizadas.
- **`identidad/`**: los logos e iconos que estaban sueltos en la raíz (7 PNG y 5 SVG) se agrupan ahí.
- **Ajustes**: interruptor «Mirar los PGN nuevos del club al abrir Aprende (3 s como mucho)». Si está
  activado, la pantalla de Aprende consulta el catálogo al abrirse y se baja sola lo nuevo; si no hay
  red o tarda más de 3 segundos, se queda con lo que ya tiene.
- Comprobado en el emulador: borrado el pack descargado, al abrir Aprende volvió solo.

## 0.61.0 — 7 de diciembre de 2026 · Datos en GitHub, descarga reanudable y catálogo del club

**Los 300 MB salen de Drive**
- Los modelos de Maia (23M y 5M), la red de Stockfish y la biblioteca de ejercicios están publicados
  como adjuntos del release **`datos-v1`** del repositorio: hasta 2 GB por fichero y sin cuotas ni
  límites por IP. La app los pide a
  `https://github.com/ebanoajedrez/ebano-training/releases/download/datos-v1/<archivo>`.
- La biblioteca deja de depender de un enlace de Google Drive que se cerraba solo.

**Descarga pensada para el móvil del club**
- Se comprueba el **espacio libre** antes de empezar (con un 10 % de margen).
- Se baja sobre `<archivo>.part` y, si se corta el wifi, **se reanuda con la cabecera Range** donde se
  quedó; si el servidor no admite rangos, se empieza de cero sin dejar basura.
- Se verifica el **SHA-256 antes de renombrar**: si no cuadra, no queda un archivo malo con nombre bueno.
- Tres tests nuevos con un servidor local: descarga entera, reanudación desde medio archivo y huella
  incorrecta.

**Catálogo vivo del club**
- Carpeta `catalogo-club/aprende/` y script `tools/actualizar_catalogo.py`, que genera
  `catalogo-club/catalogo.json` (id, título, versión, bytes, sha256 y URL en raw.githubusercontent).
- En Aprende, botón **«Buscar nuevos del club ↻»**: compara versión con lo que ya hay en el teléfono y
  se baja solo lo nuevo o actualizado, sin publicar APK.
- Probado en el emulador: el pack de ejemplo «Mates básicos del club» (2 capítulos) entró a la lista en
  un toque.

**Repositorio**
- GitHub Actions: `./gradlew :app:testDebugUnitTest` en cada push y regeneración del catálogo cuando
  cambian los PGN del club.
- Comprobado que el APK `arm64` no lleva ninguna librería `x86_64` dentro (los splits por ABI ya lo
  hacían; 0 ficheros de emulador en el APK de móvil).

## 0.60.0 — 6 de diciembre de 2026 · EBANELO sobre el Elo FIDE, rangos, medallas y escudo

**Base del EBANELO**
- Todo perfil nuevo empieza en **1000** (antes 800).
- Si el alumno vincula su **ficha FIDE** en Ajustes, la base es su **Elo FIDE**: clásico; si no tiene,
  rápido; si no, blitz; y si no hay ninguno, 1000.
- Al vincular la ficha: si todavía no había hecho nada, se pone la base sin preguntar; si ya tenía
  partidas o ejercicios, sale el aviso «Tu Elo FIDE es XXXX. ¿Quieres actualizar tu EBANELO actual a
  XXXX?» y decide él.

**Que el progreso dure toda la temporada**
- **Ganancia ponderada por dificultad**: un ejercicio a tu nivel o más difícil cuenta entero; uno algo
  fácil, la mitad; uno mucho más fácil, nada. Con 1300 EBANELO, resolver problemas de 700 no suma.
  Igual en las partidas: ganar a un rival muy flojo cuenta menos.
- **Rangos del club** a la vista: Canterano → Tercera → Segunda → Primera → Preferente → Maestro Ébano.
- **Medallas pedagógicas**: *Cero colgadas* (analizar una partida de 10 jugadas o más sin ningún error
  grave tuyo), *Maestro de torres* (10 finales jugados) y *Autocrítica* (analizar una partida que has
  perdido). Se ven en «Tu progreso».
- **Escudo de torneo**: terminar el análisis de una partida propia da un escudo que protege la racha
  del día que no puedas entrenar (los sábados de competición). En «Tu progreso» sale 🛡 cuando lo
  tienes.

**Pruebas**: 31 tests en verde, con tres nuevos (base FIDE con prioridad, ponderación por dificultad
y rangos). Comprobado en el emulador: perfil sin FIDE arranca en 1000 y «Tu progreso» enseña el rango
Tercera y la línea de medallas.

**Pendiente para la siguiente** (es un bloque aparte, toca todo el almacenamiento): multiperfil local
para hermanos y la tarjeta semanal con QR para el monitor.

## 0.50.4 — 6 de diciembre de 2026 · El color se pregunta al entrar

- Al entrar en **Jugar con Maia** sale directamente el recuadro «¿Con qué color juegas?» con blancas o
  negras. Antes solo salía al pulsar «Nueva partida».
- Si se entra desde un ejercicio, un final o una posición montada, no pregunta: el color lo manda la
  posición.

## 0.50.3 — 6 de diciembre de 2026 · Pasar de ejercicio solo cuenta si estaba resuelto

- El botón **Siguiente** ya no apunta el avance por el mero hecho de pasar: la barra y el tanto por
  ciento solo suben cuando el ejercicio estaba **resuelto** (con la jugada buena o viendo la solución).
  Igual que fallar no suma para el peón del día, saltarse uno sin hacerlo no suma para la barra.

## 0.50.2 — 6 de diciembre de 2026 · La barra se mueve al volver

- La barra y el tanto por ciento de cada tipo se actualizan **al volver de hacer ejercicios**. Antes se
  calculaban solo al abrir la pantalla, así que parecía que no se movían aunque el avance sí se guardaba.

## 0.50.1 — 6 de diciembre de 2026 · La coronación, como en Lichess

- Al coronar ya no sale una ventana con una lista: las **cuatro piezas aparecen en el tablero**, sobre la
  columna de destino (dama, caballo, torre y alfil desde la última fila hacia el centro), y se elige
  tocando el dibujo. Vale en Práctica, Jugar, Análisis y el registro de partidas.
- Si se toca fuera de los círculos, la jugada se cancela y no se corona nada.

## 0.50.0 — 6 de diciembre de 2026 · Los fallos del informe, arreglados

Esta versión cierra el informe de revisión que trajo un probador. Los cuatro bloques que se acordaron:

**Lo que nota el alumno**
- **Coronar a pieza menor**: al llegar un peón a la última fila sale la ventana con Dama, Torre, Alfil
  o Caballo en Práctica, Jugar y Análisis. Antes siempre coronaba dama, y los 209 ejercicios de
  «Coronar a pieza menor» no se podían resolver.
- **Puntuación con negras**: el resultado se lee desde el lado del alumno. Jugando con negras, ganar
  suma 4 (o 5 contra 1800+) y perder resta 2, como con blancas. El PGN pone al alumno en su color y el
  informe de análisis ya sabe con qué lado jugaste (antes te atribuía las jugadas del rival).
- **Contadores del día**: «partidas de hoy» cuenta de verdad (siempre marcaba 0); **fallar un ejercicio
  ya no cuenta** como ejercicio hecho, así que el peón de «5 ejercicios» no se consigue fallando cinco
  veces el mismo; y si cambia el día con la app abierta se cierran los contadores de ayer (antes
  arrastraba peones, caballo, estrella y topes de puntos).
- **Mis partidas sin copias**: la partida se guarda siempre en el mismo archivo. Antes, cada vez que la
  pantalla pasaba a segundo plano (por ejemplo al abrir el análisis) se creaba una partida nueva.

**Motor y descarga**
- **Jugada del motor que llega tarde**: si empiezas otra partida o cambias de rival mientras piensa, su
  jugada se descarta. Antes se aplicaba a la partida nueva y podía dejar el tablero roto.
- **Descarga de Maia**: la huella SHA-256 de 92 MB se calcula fuera del hilo de la interfaz (congelaba
  la app y Android podía cerrarla) y la primera descarga automática ya comprueba la huella.

**Editor, PGN y análisis**
- **El editor comprueba la posición**: peones en la primera o última fila, bando que no mueve en jaque
  y posiciones ilegales se rechazan con un aviso (Stockfish podía colgarse con ellas).
- **El editor guarda los enroques** en el FEN: si reyes y torres están en su sitio, la posición sale
  con KQkq en vez de «-».
- **PGN con varias partidas**: al importar un archivo con varias, sale la lista para elegir una. Antes
  se mezclaban todas las cabeceras y todas las jugadas.
- **Barra de evaluación en variantes**: se gira cuando mueven negras (salía al revés).
- **Fuera «Fusionar»**: dejaba posiciones ilegales (tras quitar 1.e4 la línea empezaba por 1...e5). Se
  queda «Borrar desde esta jugada», que es lo que hace falta de verdad.
- **El análisis tarda la mitad**: no repite la evaluación de cada posición (la de después de una jugada
  es la de antes de la siguiente).

**Pruebas**: 28 tests en verde, con cinco nuevos de puntuación (blancas, negras, tablas, finales, 1800+)
y dos de partida (coronar a caballo y PGN de varias partidas). Comprobado en el emulador: jugar con
negras, empezar partida nueva mientras Maia piensa y coronar a caballo en un ejercicio de coronar a
pieza menor.

## 0.40.2 — 6 de diciembre de 2026 · Barras más grandes y con el tanto por ciento

- La barra de cada tipo de ejercicio pasa de 64×6 a 96×10 puntos: se ve de un vistazo.
- Encima de la barra, el **tanto por ciento hecho con dos decimales** y coma castellana: «0,34 %»,
  «33,96 %». Así se nota el avance incluso en los tipos grandes (Mate de Vukovic, 1.084 posiciones).

## 0.40.1 — 6 de diciembre de 2026 · Arreglados los tipos de mate que no cargaban

El fallo estaba en la consulta, no en la biblioteca. Los temas se buscaban con `themes LIKE '% tema %'`,
que solo encuentra el tema si va **en medio** de la lista de etiquetas. En los mates de patrón la etiqueta
suele ir al principio o al final («balestraMate …», «… anastasiaMate»), así que la consulta devolvía uno
o ningún ejercicio aunque la tabla dijera 106 o 143. Ahora se rodea la lista de espacios
(`' ' || themes || ' '`) y salen todos:

| Tipo | Antes | Ahora |
|---|---|---|
| Mate de balestra | 2 | 106 |
| Mate de Anastasia | 1 | 143 |
| Mate de Boden | 0 | 53 |
| Mate de Vukovic | 0 | 1.084 |
| Mate de cola de milano | 37 | 288 |
| Mate árabe | 2 | 257 |
| Mate de la coz | 45 | 3.775 |
| Horquilla (táctica) | 22.469 | 23.919 |

También se ha quitado una consulta que contaba 387.000 filas por cada tema y dejaba la pantalla de
ejercicios colgada (ANR), y el ejercicio ahora dice el tipo por el que has entrado («Tema: Mate de
Vukovic») en vez de una etiqueta sacada del montón.

## 0.40.0 — 6 de diciembre de 2026 · Jugar con negras, material, barras de progreso y premios

- **Jugar contra Maia con blancas o negras**: al empezar una partida se elige el color; si eliges
  negras, el tablero se gira y Maia mueve la primera.
- **Navegación en la partida**: botones ⏮ ◀ ▶ ⏭ como en el análisis. Fuera el botón «Deshacer», que
  hacía lo mismo.
- **Material capturado** en las dos franjas del tablero, como en Lichess: las piezas que te han comido
  arriba y las que has comido abajo, con la diferencia de puntos al lado de quien va por delante.
- **Barra de progreso por tipo de ejercicio**: una barra verde fina a la derecha de cada tema, con lo
  que llevas hecho; se guarda por dónde vas y al volver se empieza ahí. Al terminar todos, se vuelve
  al principio, la barra se pone a cero y aparece **×2**, **×3**… según las vueltas.
- **Todos los ejercicios de cada tipo**: ahora se recorren en orden y por páginas, así que se llega a
  los 23.298 de «Mate en 1» en vez de quedarse dando vueltas a los mismos 40.
- **La barra de evaluación** ya no dice «Mate»: muestra **#-1**, **#-2**, según las jugadas que faltan.
- **Ventanas de premio**: al ganar un peón, el caballo del día o una estrella sale un aviso con el
  dibujo, lo que llevas y una frase para seguir.
- En Ajustes se dice con qué está hecho: **Hermes Agent (Nous Research) con el modelo DeepSeek Flash**.

## 0.31.0 — 5 de diciembre de 2026 · Puntos más contenidos y con tope diario

Los números de la 0.30.0 eran demasiado generosos: en media hora se subía un curso entero. Ahora:

- **Ejercicios**: 2 puntos cada uno (**1** si se usa la pista), y fallar resta 2. Tope de
  **25 puntos al día** entre ejercicios y análisis.
- **Partidas**: ganar suma **4**, o **5** si el rival es de 1800 para arriba; tablas 2 y derrota −2.
  Tope de **50 puntos al día** entre partidas y finales.
- **Análisis**: 3 puntos (dentro del tope de ejercicios).
- **Caballo del día +5** y **estrella +25**, en proporción a la nueva escala.
- La pantalla de progreso enseña cuánto llevas hoy de cada tope.

## 0.30.0 — 5 de diciembre de 2026 · **Gamificación: EBANELO, peones y estrellas**

La versión más grande hasta ahora: la app deja de ser un entrenador y pasa a tener progreso propio.

**Tu identidad**
- Búsqueda en la FIDE **por apellidos y nombre**, como los escribe la federación («APELLIDOS, NOMBRE»):
  se escribe y sale la lista de candidatos con su federación y sus tres Elo; se elige el suyo y se
  rellenan nombre, FIDE ID y clásico/rápido/blitz. Sigue estando la búsqueda por número.
- Esa identidad es la que firma los PGN y la que acompaña al progreso.

**EBANELO**
- Puntuación propia del club. Empieza en 800 y se mueve con lo que haces:
  - ejercicio resuelto: **+8** (+4 con pista, +2 si es mate en 1 o 2); fallado: **−3**
  - partida ganada: **+15 y el nivel del rival**; tablas: **+5**; perdida: **−5 y poco más**
  - final jugado: **una vez y media** lo de una partida
  - análisis de una partida: **+5**
- Nunca baja de cero. Se guarda el máximo alcanzado.

**Peones, caballo y estrella**
- Cada día se pueden ganar **3 peones**: jugar una partida, resolver 5 ejercicios y analizar una
  partida.
- Los tres peones del día dan el **caballo del día** (+10).
- **Tres días seguidos** con caballo dan una **estrella** (+50). La racha se ve en la portada.

**Una hora y basta**
- La app cuenta el tiempo que está abierta. Al llegar a **60 minutos** sale una pantalla que invita a
  parar («levántate, mira por la ventana, deja el móvil»), con **Descansar** (cierra) o **cinco
  minutos más**, dos veces como mucho.
- Se reinicia cada día.

**Pantalla de progreso**
- EBANELO grande, máximo, estrellas, peones de hoy, racha, tiempo con la app, la tabla de cómo se
  gana y los últimos días apuntados.

## 0.27.0 — Ejercicios solo desde la biblioteca

- Fuera los paquetes de ejercicios que viajaban en el APK: todo sale de la biblioteca (387.000).
- Las tandas de 40 ya no se acaban: al llegar al final se piden más sin repetir los vistos.
- Si falta la biblioteca, la pantalla de Ejercicios ofrece descargarla.

## 0.26.1 — Arreglo de los ejercicios

- La posición se montaba una jugada antes cuando la biblioteca venía del CSV. La bombilla y la
  solución vuelven a funcionar.

## 0.26.0 — Aprende con packs

- 7 packs de estudios en castellano (270 capítulos), con tablero, navegación y comentario del autor.
- Botón para añadir PGN propios; mantener pulsado para quitarlos.

## 0.25.0 — Instalación automática

- Al abrir la app por primera vez se descarga sola: Maia, red de Stockfish y biblioteca.
- El CSV de la biblioteca se convierte en SQLite dentro del teléfono.

## 0.24.0 — Ejercicios por tipo

- Lista por tipos: Mate en 1 a 5, patrones de mate, táctica y finales, todos los temas en castellano.

## 0.23.0 — Aprende por packs

- Aprende en la portada; los ejercicios recuperan su menú de siempre.

## 0.22.0 — Ajustes y ficha FIDE

- Ajustes con nombre, FIDE ID y Elo (búsqueda en la ficha oficial), sonidos y descarga de todo.

## 0.21.0 — Oponente, variantes y mezcla

- Cambiar entre Maia y Stockfish en cualquier momento; variantes moviendo las piezas en el análisis.

## 0.20.0 — Finales de listudy

- 87 finales verificados con Stockfish, en árbol por categorías.

## 0.19.0 — Ejercicios con motor

- Flechas de la mejor jugada, análisis del ejercicio, sonido de captura arreglado.

## 0.18.0 — Editor de posición

- Paleta con dibujos de piezas, tocar cambia el color, arrastrar mueve.

## 0.17.0 — Practicar posiciones

- Tablero virtual y finales típicos desde el editor.

## 0.14.0 — Explicar

- Comentario de cada jugada con hechos medidos (material, piezas colgadas, jaques, enroques).

## 0.10.0 — Pistas y ejercicios

- Pista en dos toques (aro y flecha), contador de jugadas, tablero girado según el color.

## 0.6.0 — Análisis

- Stockfish compilado para Android (1,4 MB sin la red) y análisis con informe en castellano.

## 0.5.0 — Maia

- Maia 23M en ONNX dentro del móvil, con ritmo humano (1,5 s + azar).

## 0.4.0 — Árbol de variantes

- Modelo de partida en árbol, navegación y variantes estilo Lichess.

## 0.1.0 — Primera app

- Tablero con reglas completas, arrastre, coordenadas y PGN.
