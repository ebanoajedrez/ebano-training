# ÉbanoTraining

**Entrenador de ajedrez para Android que funciona sin conexión, hecho para el Club de Ajedrez Ébano (Tenerife).**

Juegas contra Maia —una red neuronal que juega como un humano—, analizas tus partidas con Stockfish
en el propio teléfono, resuelves ejercicios de la base pública de Lichess y estudias finales y
estudios comentados en castellano. Nada de cuentas, nada de suscripciones y nada de enviar partidas a
ningún servidor.

![Pantalla de inicio](capturas/historico/60-menu-con-aprende.webp)

## De dónde sale esto

Soy monitor de ajedrez del **Club de Ajedrez Ébano** (Tenerife) y llevo el entrenamiento de los
chicos y chicas del club. Quería una app que un canterano pudiera abrir en el móvil de
su casa, sin datos y sin registrarse, con los ejercicios y el motor ya dentro.

No soy programador: soy aficionado a la IA y a la tecnología. He dirigido el desarrollo describiendo
lo que fallaba, probándolo en un emulador y corrigiendo el rumbo. **Los aciertos son de las
herramientas; los fallos de criterio son míos.**

## Qué hace (con las cifras reales)

1. **Jugar contra Maia 23M.** Red neuronal entrenada con partidas humanas: juega como un aficionado,
   no como un motor. Nivel de 600 a 2400 y espera 1,5 s antes de mover, como una persona.
2. **Análisis con Stockfish en el teléfono.** Informe en castellano, jugada a jugada: precisión de
   cada bando, errores por fase, momentos clave y comentarios con hechos medidos (material, piezas
   colgadas, jaques, enroques). Una partida de 38 jugadas se analiza en unos 30 s.
3. **387.000 ejercicios** de la base pública de Lichess (CC0), ordenados por tipo: Mate en 1, 2, 3, 4
   y 5, patrones de mate, táctica y finales. Las tandas no se acaban: cuando llegas al final de una se
   cargan más, sin repetir. Con pista en dos toques, flecha de la jugada buena, barra de evaluación y
   la posibilidad de mover tú y analizar tu variante.
4. **Finales de verdad**: 87 posiciones de listudy.org, verificadas una a una con Stockfish, para
   jugarlas contra el motor (o contra Maia, cambiando de oponente en la partida).
5. **Registrar partidas**: importar PGN o escribirlas en el tablero, con variantes, y analizarlas
   después igual que las de Maia.
6. **Aprende**: 7 packs de estudios en castellano (270 capítulos) con tablero, navegación y el texto
   del autor. Se pueden añadir PGN propios.
7. **Tu ficha FIDE, por número o por nombre**: escribes tus apellidos y nombre como los escribe la
   federación («APELLIDOS, NOMBRE») y sale la lista de candidatos con su federación y sus tres Elo;
   eliges el tuyo y ya está. Ese nombre firma los PGN y acompaña al progreso.
8. **EBANELO y gamificación**: puntuación propia del club (empieza en 1000, o en tu **Elo FIDE** si lo
   vinculas en Ajustes) que sube resolviendo
   ejercicios, ganando partidas y jugando finales, y baja poco cuando las cosas salen mal. Cada día
   se ganan **3 peones** (una partida, 5 ejercicios, un análisis); los tres dan el **caballo del día**,
   y tres días seguidos con caballo, una **estrella**. Y a la hora de uso, la app invita a parar.
9. **Todo offline.** La primera vez se descarga lo necesario (Maia, motor y ejercicios, ~300 MB) y a
   partir de ahí la app no necesita internet para nada.

## Qué quiero conseguir

Que un club entrene con herramientas unificadas en una misma app, sin pagar por alumno y sin
depender de la conexión del local. Por eso es **software libre**: si mañana el club desaparece o yo
dejo de mantenerlo, cualquiera puede coger el código y seguir.

## Instalación

**En el móvil (lo normal):** [descarga el APK `arm64`](../../releases/latest) de la sección *Releases*, instálalo (Android te
pedirá permitir apps de origen desconocido) y abre la app. La primera vez descarga sola lo que
necesita; si no hay wifi, pulsa «Seguir sin descargar» y hazlo luego desde Ajustes ⚙.

**Compilar desde el código:** JDK 17, SDK de Android (API 34) y, solo si quieres recompilar el motor,
el NDK 27. El binario de Stockfish ya viene en `app-android/app/src/main/jniLibs/`. Los pasos
completos, con los fallos típicos y su salida, están en [INSTALACION.md](INSTALACION.md).

## Coste

| Concepto | Coste |
|---|---|
| App, motores, ejercicios y estudios | 0 € |
| Servidores o cuentas | 0 € (no hay) |
| Descarga inicial (Maia + motor + ejercicios) | ~300 MB, una sola vez |

## Privacidad

La app no tiene cuentas, ni analítica, ni publicidad. No envía partidas, nombres ni datos del alumno a
ningún sitio: los PGN y la biblioteca se quedan en el almacenamiento del teléfono. Solo hay tráfico
cuando tú pulsas «descargar» (modelos, biblioteca) o «buscar en FIDE» (consulta de la ficha pública).
El permiso de internet es solo para eso.

## Estado y limitaciones

Versión **0.30.0**, en uso en el club. Lo que todavía no hace bien está contado sin adornos en
[LIMITACIONES.md](LIMITACIONES.md): las variantes de los estudios no se recorren, el análisis tarda lo
que tarda en un móvil modesto, el informe no explica conceptos estratégicos (solo hechos medidos) y la
primera descarga depende de que Drive y Hugging Face estén disponibles.

## Qué hay en el repositorio

| Carpeta / archivo | Qué es |
|---|---|
| `app-android/` | La app: proyecto Gradle en Kotlin (40 ficheros, ~6.200 líneas), pruebas y su README |
| `app-android/app/src/main/assets/` | Ejercicios incluidos, finales y los packs de «Aprende» |
| `app-android/app/src/main/jniLibs/` | Stockfish compilado para Android (1,4 MB por arquitectura) |
| `tools/` | Generadores en Python: ejercicios, biblioteca, finales de listudy, estudios, informes |
| `capturas/` | Capturas reales de la app en un emulador Android 14 |
| `PROPUESTA.md` | La propuesta inicial: módulos, arquitectura, licencias, fases |
| `esbozo-pantallas.html` | Primer esbozo visual de las pantallas |
| `logo-*.svg`, `icono-*.png` | Identidad del proyecto (escudo e icono) |
| `construir-logo.py` | Regenera el escudo y los iconos |

Los modelos (`.onnx`, `.nnue`), la biblioteca (`.db`, `.csv`) y los APK **no** se guardan en el
repositorio: pesan cientos de MB y se descargan desde la app o desde *Releases*.

## Hecho con

| Pieza | Quién | Licencia |
|---|---|---|
| App Android | Club de Ajedrez Ébano, hecha por su monitor de ajedrez | AGPL-3.0 |
| [Maia-3](https://github.com/CSSLab/maia3) (5M y 23M) | CSSLab, Universidad de Toronto | AGPL-3.0 |
| [Stockfish](https://stockfishchess.org/) | Los Stockfish developers | GPL-3.0 |
| [chesslib](https://github.com/bhlangonijr/chesslib) | bhlangonijr | Apache-2.0 |
| [ONNX Runtime](https://onnxruntime.ai/) | Microsoft | MIT |
| Ejercicios | [base pública de Lichess](https://database.lichess.org/#puzzles) | CC0 |
| Finales | [listudy.org](https://listudy.org/es/endgames) | AGPL-3.0 |
| Estudios comentados | Sus autores en Lichess (enlazados en cada pack) | Contenido de sus autores |
| Piezas del tablero y sonidos | Lichess (cburnett, celtic) | CC BY-SA 3.0 / GPLv2+ / AGPL-3.0 |
| Desarrollo asistido por IA | [Hermes Agent](https://hermes-agent.nousresearch.com/) (Nous Research), con el modelo **DeepSeek Flash** | — |

Los créditos completos están en [CREDITOS.md](CREDITOS.md). Todo lo que ha cambiado versión a
versión está en [CHANGELOG.md](CHANGELOG.md).

## ¿Quieres probarla?

Hay una guía para quien va a testearla, con la lista de lo que conviene probar y cómo contar los
fallos: **[PROBADORES.md](PROBADORES.md)**. Para repartirla en el club, el QR y el cartel están en
`difusion/`.

## Ficheros grandes y catálogo del club

Los ~300 MB que necesita la app (Maia 23M y 5M, red de Stockfish y la biblioteca de 387.000 ejercicios)
están como adjuntos del release **`datos-v1`** de este repositorio. La app los baja sola la primera vez,
reanudando si se corta la conexión y comprobando el SHA-256 antes de dar el archivo por bueno.

Los estudios que el club quiera añadir sin publicar una versión nueva van en `catalogo-club/aprende/`
(un `.pgn` por pack). `tools/actualizar_catalogo.py` genera `catalogo-club/catalogo.json` (lo hace solo
GitHub Actions al subir un PGN) y la app los encuentra con **Aprende → Buscar nuevos del club ↻**.

## Autor

**Juan Febles** — monitor y responsable de la Cantera del **Club de Ajedrez Ébano** (Tenerife).
La app nace de su trabajo con los chavales del club: los ejercicios, los finales y la gamificación
están pensados para lo que pasa en las clases, no para una tienda de aplicaciones.

## Licencia

[GNU Affero General Public License v3.0](LICENSE). Puedes usarla, copiarla, modificarla y
redistribuirla; si publicas una versión modificada, tiene que seguir siendo libre y con el código
disponible. Es la misma licencia que Maia y listudy, y compatible con la GPL de Stockfish.

Los PGN de los estudios de «Aprende» son contenido de sus autores en Lichess: se incluyen para
estudiar, con enlace a cada estudio, y se retiran si algún autor lo pide.
