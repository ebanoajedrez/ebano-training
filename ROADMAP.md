# Hoja de ruta

Ordenado por lo que más falta hace, no por lo que es más divertido programar.

## 1. Variantes en los estudios (Aprende)

Hoy solo se recorre la línea principal. Los estudios buenos usan variantes entre paréntesis y algunas
son justo lo que hay que ver. Hay que leerlas del PGN y poder entrar y salir de ellas como en una
partida normal (el modelo de partida en árbol ya lo permite; falta el parser).

**Hecho cuando:** un capítulo con variantes se pueda recorrer entero, con un botón para volver a la
línea principal.

## 2. Flechas y colores del autor en los estudios

Los `[%cal Ro1o5]` y `[%csl Gd5]` de Lichess dicen «mira esta diagonal», «esta casilla es débil». Se
pueden dibujar con el mismo código de flechas que ya tiene `BoardView`.

## 3. Progreso del alumno

Hoy no se guarda nada de lo que hace: ni ejercicios resueltos, ni aciertos, ni racha. La idea es un
historial por alumno (en el propio teléfono) y un resumen que se pueda compartir con el entrenador.

**Hecho cuando:** al terminar una tanda de ejercicios se pueda ver «hoy: 18 de 24, fallos en
horquillas» y exportarlo.

## 4. Medir en móviles reales

Todo lo que sé de rendimiento es del emulador. Falta probarlo en un móvil modesto (2-4 GB de RAM) y
ajustar: profundidad de análisis por defecto, hilos de Stockfish, memoria de Maia.

## 5. Reloj y partidas entre dos personas

Un reloj simple (5+3, 10+0) para jugar dos personas en el mismo móvil, con el tablero girado para el
que lleva las negras.

## 6. Más packs de «Aprende»

Faltan temas: finales de peones, dama contra peón, estructuras de peones, repertorios completos con
negras. El generador ya puntúa por cantidad de texto y porcentaje de castellano: es añadir temas y
volver a pasarlo.

## 7. Publicar en una tienda

No es prioritario (la app se reparte por APK en el club), pero si se quiere: firmar las releases,
política de privacidad y ficha con capturas.

## Cosas que no se van a hacer

- **Sincronización con cuentas de Lichess/Chess.com.** Rompe la promesa de «nada sale del teléfono».
- **IA generativa comentando las partidas.** Se probó y alucinaba; el informe va con hechos medidos.
- **Publicidad o versión de pago.** El proyecto existe para que un club entrene sin pagar por alumno.

## Historial

Las notas de cómo se fue construyendo (fases, medidas del emulador, decisiones descartadas) están en
[documentos/historia-fases.md](documentos/historia-fases.md).
