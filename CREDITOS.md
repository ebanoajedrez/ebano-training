# Créditos

## Quién ha hecho esto

**Club de Ajedrez Ébano** (Tenerife), a través de su monitor de ajedrez: la idea, las decisiones, las
pruebas en el emulador y la corrección del rumbo. El club presta su nombre y su escudo.

**Autor**: Juan Febles, monitor y responsable de la Cantera del Club de Ajedrez Ébano (Tenerife).

**Desarrollo asistido por IA**: [Hermes Agent](https://hermes-agent.nousresearch.com/) (Nous
Research) con el modelo **DeepSeek Flash**, que escribe el código, compila, prueba en el emulador y
saca capturas a partir de lo que se le pide en castellano. Sin un agente así esto no existiría: el
autor no programa.

Los aciertos son de las herramientas. **Los fallos de criterio son del autor**: cuando algo se
publicó mal (el sonido de captura que no sonaba, los ejercicios que se jugaban desde la posición
equivocada), fue por no haberlo comprobado antes.

## Software de otros

| Pieza | Autor | Licencia | Qué aporta |
|---|---|---|---|
| [Maia-3](https://github.com/CSSLab/maia3) | CSSLab, Universidad de Toronto | AGPL-3.0 | La red que juega como un humano (23M por defecto) |
| [Stockfish](https://stockfishchess.org/) | Los Stockfish developers | GPL-3.0 | El motor de análisis, compilado para Android |
| [chesslib](https://github.com/bhlangonijr/chesslib) | bhlangonijr | Apache-2.0 | Reglas, movimientos legales, SAN |
| [ONNX Runtime](https://onnxruntime.ai/) | Microsoft | MIT | Ejecutar Maia en el móvil |
| [listudy](https://github.com/ArneVogel/listudy) | Arne Vogel | AGPL-3.0 | Organización de los finales |
| [Lichess](https://lichess.org/) | Lichess / Thibault Duplessis | AGPL-3.0 | Piezas, sonidos, ideas de interfaz y la base de ejercicios |

## Datos

| Dato | Origen | Licencia |
|---|---|---|
| 387.000 ejercicios | [database.lichess.org](https://database.lichess.org/#puzzles) | CC0 (dominio público) |
| 87 posiciones de finales | [listudy.org/es/endgames](https://listudy.org/es/endgames) | AGPL-3.0 |
| 7 packs de estudios (270 capítulos) | Estudios públicos de Lichess, de sus autores | Contenido de sus autores |
| Piezas del tablero | Conjuntos `cburnett` y `celtic` de Lichess | CC BY-SA 3.0 / GPLv2+ / MIT |
| Sonidos | Proyecto `lila` de Lichess, convertidos a OGG | AGPL-3.0 |
| Lista de aperturas (`tools/aperturas/*.tsv`) | Exportación de Lichess | CC0 |

Los PGN de los estudios van con el nombre de su estudio y su enlace a Lichess. Si un autor prefiere
que su estudio no esté en la app, se quita en cuanto lo pida.

## Escudo

El escudo de ÉbanoTraining es una obra distinta inspirada en el escudo del club, no una copia del
original. Se genera con `construir-logo.py` (Inkscape y rsvg-convert).

## Cómo aparecer en esta lista

Si has mandado un parche, un ejercicio, un PGN o una corrección, se añade aquí con tu nombre. No hace
falta programar: ver [CONTRIBUTING.md](CONTRIBUTING.md).
