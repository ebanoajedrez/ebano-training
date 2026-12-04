# Siguiente bloque de trabajo

**Punto de partida:** fase 0 cerrada (v0.4.0). La app ya tiene tablero con reglas completas, arrastre
de piezas, flechas, árbol de variantes, PGN con variantes, notación con figurinas y guardado local.

Lo que viene, en el orden en que conviene hacerlo (cada bloque se prueba en un móvil antes de pasar
al siguiente):

## 1. Jugar contra Maia

- **Maia-3 23M** (ONNX) dentro del APK, niveles 600-2600, reloj opcional.
- Partidas **desde la posición inicial** y **desde una posición guardada**.
- **Biblioteca de posiciones**: crear a mano o pegando un FEN, ponerle nombre y jugar desde ahí.
- Se guarda como cualquier partida, con `[SetUp]` y `[FEN]` en el PGN para que la posición viaje.

**Espolque hecho (29-11-2026)**, en el emulador Android 14 (x86_64, gráficos por software):

| Modelo | Tamaño | Tiempo por jugada |
|---|---|---|
| Maia-3 5M | 22 MB | 34 ms |
| Maia-3 23M | 89 MB | 53 ms |

El codificador de Kotlin se contrasta contra la referencia de Python con pruebas automáticas
(abre con e4, responde e5, el Elo cambia las probabilidades). El modelo va **fuera del APK** y se
importa como paquete: APK de 36 MB (arm64) en vez de 130 MB. Decisión: **23M por defecto**.

**Criterio de hecho:** partida completa contra Maia sin internet, guardada en PGN, y reanudar una
partida desde una posición guardada.

## 2. Analizar la partida — **hecho lo principal (0.6.0)**

Stockfish 19 en el móvil (profundidad 12), precisión tipo Lichess, errores por fase y el informe
humano en pantalla, con guardar/compartir en `.md`. Falta: gráfica de evaluación, marcar las jugadas
en la lista y elegir de quién es el informe (ahora asume que juegas con blancas).

- Stockfish + Maia en la misma pantalla: gráfica, precisión, errores y «qué jugaría alguien de tu nivel».
- **Informe humano** con los momentos clave, lo que hiciste bien, tu patrón de error y el plan de la
  semana. Ya está prototipado en `tools/informe.py` y probado con dos partidas de liga: hay que
  portarlo a Kotlin y enchufarlo al botón «Analizar».

**Criterio de hecho:** abrir un PGN guardado y leer el informe entero sin conexión.

## 3. Ejercicios — **hecho (0.8.0)**

Mates en 1/2/3, patrones de mate con nombre y táctica por temas, sacados de la base de Lichess (CC0)
y corregidos en el teléfono. Los finales típicos se juegan contra Maia desde la posición. Falta: que
los fallos se guarden y se repitan (repetición espaciada) y «mis errores» desde el análisis.

- Packs de Lichess (CC0) filtrados por fase y tema: aperturas, medio juego, finales.
- Repetición espaciada de los fallos y **«mis errores»**: las jugadas marcadas en el análisis se
  convierten en ejercicios.

**Criterio de hecho:** 30 minutos de entrenamiento sin internet, con el registro de resultados.

## 4. Posiciones para jugar desde ellas

- Guardar posiciones con nombre, etiquetarlas y jugarlas contra Maia o a dos bandas.
- Poder crearlas desde el análisis («jugar desde aquí») y compartirlas como FEN.

**Criterio de hecho:** guardar el final de una partida real y jugarlo contra Maia desde ahí.

---

## Decisiones que siguen abiertas

- **Dispositivos** (tablets del club o móviles personales): define el modelo por defecto y el Android
  mínimo real.
- **Drive**: nivel B (subida automática) para el curso siguiente.

## Notas de la fase 0 que conviene no repetir

- El tablero dibujado a mano con vistas clásicas compila en 1 s y pesa menos de 1 MB: no hay prisa
  por meter Compose.
- Las piezas se convierten de SVG con `app-android/tools/svg2vector.py`; si se añaden más conjuntos
  (lo previsto en la propuesta), ese script es el punto de entrada.
