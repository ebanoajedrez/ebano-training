# Manual de uso

La app tiene seis cosas: jugar, ejercicios, finales, aprender, registrar partidas y ajustes.
Todo en castellano y todo sin conexión (salvo las descargas que pidas tú).

## Portada

De arriba abajo: **⚙** (ajustes, arriba a la derecha), **Jugar contra Maia**, **Ejercicios**,
**Practicar posiciones**, **Aprende** y **Registra tus partidas**.

## Jugar contra Maia

- Eliges nivel con el botón **Nivel** (600 a 2400). Maia piensa ~1,5 s y a veces duda medio segundo
  más, para que no parezca una máquina.
- **Nueva partida** pregunta con qué color juegas: **blancas o negras**. Si eliges negras, el tablero
  se gira y Maia mueve la primera.
- Arriba y abajo del tablero se ve el **material capturado**, como en Lichess: las piezas que te han
  comido y las que has comido, con la diferencia de puntos (+3, −1…) al lado de quien va por delante.
- El botón **⚙ Oponente** cambia en cualquier momento entre **Maia** (ritmo humano) y **Stockfish**
  (juego exacto).
- Se mueve tocando origen y destino, o arrastrando. La jugada previa queda sombreada.
- **⏮ ◀ ▶ ⏭** para ir al principio, atrás, adelante y al final; la lista de jugadas de abajo es
  tocable y salta a esa jugada.
- Cuando un peón llega a la última fila aparecen **las cuatro piezas en el tablero**, como en Lichess: se
  toca la que quieras (dama arriba, luego caballo, torre y alfil) y la jugada se hace.
- **Analizar** abre el análisis de la partida; **Compartir** genera el PGN y lo manda a donde elijas.

## Ejercicios

La pantalla es una lista por tipos, con el número de posiciones al lado:

- **MATES**: Mate en 1, 2, 3, 4 y 5 o más.
- **PATRONES DE MATE**: Anastasia, Boden, la coz, cola de milano, charreteras, pasillo…
- **TÁCTICA**: horquilla, clavada, rayos X, desvío, pieza atrapada, zugzwang…
- **FINALES EN EJERCICIO** y **FINALES DE VERDAD**.

Cada tipo lleva a su derecha una **barra verde** con lo que llevas hecho y, si ya has dado una vuelta
completa, un **×2**, **×3**… Cuando terminas todas las posiciones de un tipo, se vuelve al principio con
la barra a cero y el contador de vueltas sube. Se guarda por dónde vas: al volver, sigues donde lo
dejaste.

Al tocar un tipo pregunta la dificultad: todas, fácil (menos de 1200), medio (1200-1900) o difícil
(más de 1900). Dentro del ejercicio, si el peón corona, elige la pieza en la ventana que sale:

| Botón | Qué hace |
|---|---|
| 💡 **Pista** | primer toque: aro en la pieza; segundo: flecha con la jugada |
| **Flechas: sí/no** | dibuja la jugada buena antes de que muevas |
| **Ver solución** | juega la línea entera |
| **Analizar** | lleva lo que llevas hecho al análisis (barra, lista, variantes) |
| **Siguiente** | pasa al siguiente ejercicio |

Si el ejercicio es de las negras, el tablero se gira y lo dice: «Juegas con negras». Si te
equivocas, la jugada se deshace con un aviso.

## Practicar posiciones

1. **Montar una posición (tablero o FEN)**: abre el editor. Toca una pieza de la paleta y luego la
   casilla; tocar una pieza ya puesta le cambia el color; arrastrarla la mueve. Se puede pegar un FEN.
2. Debajo, los **finales en árbol**: «Los de siempre» (10) y las 12 categorías de listudy.org. Al
   abrir uno: idea en una línea y **Jugar contra el motor** desde esa posición.

## Aprende

Cada **pack** es un archivo PGN; dentro están todos sus capítulos.

- Packs incluidos: *100 Finales que hay que saber 3*, *Finales Torre*, *Motivos y temas tácticos*,
  *Ataques al enroque*, *Trampas de apertura*, *Apertura Bird* y *1. e4 contra la Francesa*.
- **Añadir un PGN propio**: botón de arriba; el archivo se copia a la app y sale como un pack más.
  Manteniendo pulsado un pack añadido se puede quitar.
- Dentro de un capítulo: tablero, **⏮ ◀ ▶ ⏭** y el comentario del autor debajo. La cabecera dice en
  qué capítulo estás y cuántas jugadas tiene.

## Registra tus partidas

- **Importar PGN** desde el almacenamiento, o escribir la partida en el tablero (con variantes: la
  jugada que no sigue la línea se guarda como variante entre paréntesis).
- Cada partida guardada se puede **analizar** igual que las de Maia, **compartir** o borrar.

## Análisis

- Arriba la **barra de evaluación** con el número exacto (+0.4, −2.1) o **#-3** cuando hay mate en 3.
- **Lista de jugadas** tocable; los errores van marcados con los símbolos de Lichess (?!, ?, ??).
- **Comentario** de la jugada: qué pasó, con hechos medidos (material, piezas colgadas, jaques).
- Puedes **mover las piezas**: se crea una variante y Stockfish la evalúa al momento, con barra,
  número, flecha y recomendación.
- **Informe** genera el texto completo (precisión, errores por fase, momentos clave) para guardarlo o
  compartirlo.

## Progreso: EBANELO, peones y estrellas

La tarjeta de la portada (justo debajo del título) enseña tu **EBANELO** y los peones del día. Al
tocarla se abre *Tu progreso*, con el máximo, las estrellas, la racha, el tiempo de hoy y los últimos
días.

- **EBANELO** empieza en **1000**, o en tu **Elo FIDE** si lo pones en Ajustes (clásico; si no,
  rápido; si no, blitz). Nunca baja de cero, y gana **rango**: Canterano → Tercera → Segunda →
  Primera → Preferente → Maestro Ébano.
- **Ejercicios**: **+2** cada uno (**+1** si usas la pista) y **−2** al fallar. Ejercicios y análisis
  juntos no pasan de **25 puntos al día**. Un ejercicio fallado **no cuenta** como ejercicio hecho.
  Si el ejercicio es **mucho más fácil que tu nivel** cuenta la mitad o nada: para subir hay que
  resolver cosas de tu altura.
- **Partidas**: ganar **+4**, o **+5** si el rival es de 1800 para arriba; tablas +2; perder −2. Los
  finales valen una vez y media. Partidas y finales juntos no pasan de **50 puntos al día**. Da igual el
  color con el que juegues: ganar suma, también con negras.
- **Análisis**: +3.
- **Peones del día** (3 como mucho): jugar una partida, resolver 5 ejercicios y analizar una partida.
- **Caballo del día**: los tres peones (+5). **Estrella**: tres días seguidos con caballo (+25).
- **Escudo de torneo** 🛡: analizar una partida tuya da un escudo que protege la racha del día que no
  puedas entrenar (los sábados de competición). Se ve en «Tu progreso».
- **Medallas**: *Cero colgadas*, *Maestro de torres* (10 finales) y *Autocrítica* (analizar una
  derrota). Salen en «Tu progreso».
- Cuando ganas un peón, el caballo o una estrella sale una **ventana** con el dibujo y lo que te queda
  para el siguiente premio.
- **Una hora y basta**: al llegar a 60 minutos con la app abierta sale una pantalla que invita a
  parar, con **Descansar** (cierra) o **cinco minutos más** (dos veces como mucho). El contador se
  reinicia cada día.

## Ajustes ⚙

- **Quién juega**: nombre y apellidos, **FIDE ID** y los tres Elo.
  - *Buscar* con el **FIDE ID**: trae el nombre y los Elo de tu ficha oficial.
  - **Buscar por apellidos y nombre**: escribe como lo hace la federación («APELLIDOS, NOMBRE», sin
    tildes) y sale la lista de candidatos con federación y Elo; eliges el tuyo y se rellenan todos los
    campos. Si no hay conexión, se escriben a mano.
- **Ajustes básicos**: sonidos de piezas y jaques.
- **Descargar todo**: Maia, motor de análisis y ejercicios, con barra de progreso. Dice qué falta (✓/✗).

Ese nombre es el que aparece como Blancas en los PGN que se guardan o se comparten.
