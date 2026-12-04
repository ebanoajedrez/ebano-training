# Biblioteca de ejercicios (ÉbanoTraining)

Aquí se genera `biblioteca.db`: los ejercicios de táctica, mates y finales sacados de la base pública
de Lichess (CC0), ya filtrados y equilibrados, listos para el móvil.

## Cómo se instala en el teléfono

1. Copia `biblioteca.db` al móvil (cable, Telegram, Drive…).
2. En la app: **Ejercicios → Biblioteca → Importar biblioteca (.db)** y elige el archivo.
3. A partir de ahí, el árbol de temas sale al instante y funciona **sin conexión**.

## La biblioteca del club (387.000 posiciones)

El pack de 50 MiB que preparó el club (`lichess_pack_50mb.csv`, el de Drive) ya está convertido en
`biblioteca.db`: **387.000 posiciones, 73 temas, 122 MB**. Reparto por dificultad: 99.794 fáciles
(<1200), 194.007 medias (1200-1900) y 93.199 difíciles (>1900). Comprobadas 300 al azar: todas
legales, ninguna descartada.

```bash
python3 tools/db_desde_csv.py biblioteca/lichess_pack_50mb.csv biblioteca/biblioteca.db
```

Ese conversor acepta cualquier CSV con las columnas `PuzzleId,FEN,Moves,Rating,Popularity,Themes`
(las del paquete del club y las del volcado de Lichess) y aplica la jugada previa del rival.

## Qué tiene dentro

- Tabla `puzzles`: `id`, `fen` (posición del ejercicio), `fen_antes` y `previa` (la jugada del rival,
  para sombrearla), `moves` (la solución en SAN), `rating`, `themes`, `url` de la partida y `dif`.
- Tabla `temas`: cada tema de Lichess con su número de posiciones (para el árbol).
- Índices por `rating` y `dif`.

## Cómo se regenera

```bash
# 1) el CSV completo de Lichess (1,2 GB al descomprimir, 296 MB comprimido)
curl -L -o ~/.hermes/cache/scratch/lichess_puzzles.csv.zst \
  https://database.lichess.org/lichess_db_puzzle.csv.zst
zstd -d -f ~/.hermes/cache/scratch/lichess_puzzles.csv.zst -o ~/.hermes/cache/scratch/lichess_puzzles.csv

# 2) el pack (50 MiB por defecto)
python3 tools/biblioteca.py ~/.hermes/cache/scratch/lichess_puzzles.csv 50
```

Reparto: 25 % fácil (<1200), 50 % medio (1200-1900), 25 % difícil (>1900); equilibrado por tema y
filtrando por calidad (popularidad ≥ 70, ≥ 200 partidas, desviación ≤ 100). Ojo con el formato de
Lichess: el FEN es **anterior** a la jugada del rival, que va como primer movimiento; el script la
aplica y el ejercicio empieza después.
