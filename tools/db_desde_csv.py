#!/usr/bin/env python3
"""Convierte un CSV de la biblioteca (PuzzleId,FEN,Moves,Rating,Popularity,Themes)
en la base que usa la app: `biblioteca.db` (SQLite).

Sirve tanto para el paquete de 50 MiB que prepara el club como para el CSV oficial
de Lichess. Aplica la jugada previa del rival —ojo, el FEN de Lichess es la posición
ANTES de esa jugada— y guarda la línea en SAN.

Uso:
    python tools/db_desde_csv.py entrada.csv salida.db
"""
import csv
import sqlite3
import sys
from collections import defaultdict
from pathlib import Path

import chess

ESQUEMA = """
CREATE TABLE puzzles(
    id TEXT PRIMARY KEY, fen TEXT, fen_antes TEXT, previa TEXT, moves TEXT,
    rating INTEGER, themes TEXT, url TEXT, dif TEXT
);
CREATE TABLE temas(tema TEXT PRIMARY KEY, cuantos INTEGER);
"""


def dificultad(rating: int) -> str:
    if rating < 1200:
        return "facil"
    if rating < 1900:
        return "medio"
    return "dificil"


def main(entrada: str, salida: str) -> None:
    ruta = Path(salida)
    if ruta.exists():
        ruta.unlink()
    con = sqlite3.connect(salida)
    con.executescript(ESQUEMA)

    por_tema = defaultdict(int)
    por_dif = defaultdict(int)
    total = 0
    saltados = 0

    with open(entrada, newline="", encoding="utf-8") as f:
        lector = csv.DictReader(f)
        columnas = {c.lower(): c for c in (lector.fieldnames or [])}
        col_id = columnas.get("puzzleid")
        col_fen = columnas.get("fen")
        col_moves = columnas.get("moves")
        col_rating = columnas.get("rating")
        col_temas = columnas.get("themes")
        for fila in lector:
            try:
                tablero = chess.Board(fila[col_fen])
            except (ValueError, KeyError):
                saltados += 1
                continue
            if not tablero.is_valid():
                saltados += 1
                continue
            pasos = (fila.get(col_moves) or "").split()
            if len(pasos) < 2:
                saltados += 1
                continue
            # el FEN de Lichess es ANTES de la jugada del rival: se aplica la primera
            try:
                previa = tablero.san(chess.Move.from_uci(pasos[0]))
                tablero.push(chess.Move.from_uci(pasos[0]))
            except ValueError:
                saltados += 1
                continue
            fen_antes = fila[col_fen]
            linea = []
            for paso in pasos[1:]:
                try:
                    jugada = chess.Move.from_uci(paso)
                except ValueError:
                    linea = []
                    break
                if jugada not in tablero.legal_moves:
                    linea = []
                    break
                linea.append(tablero.san(jugada))
                tablero.push(jugada)
            if not linea:
                saltados += 1
                continue
            try:
                rating = int(fila.get(col_rating) or 0)
            except ValueError:
                rating = 0
            temas = (fila.get(col_temas) or "").strip()
            ident = fila.get(col_id) or ""
            dif = dificultad(rating)
            con.execute(
                "INSERT OR REPLACE INTO puzzles VALUES (?,?,?,?,?,?,?,?,?)",
                (ident, _fen_tras(fen_antes, pasos[0]), fen_antes, pasos[0], " ".join(linea),
                 rating, temas, f"https://lichess.org/training/{ident}", dif),
            )
            total += 1
            por_dif[dif] += 1
            for t in temas.split():
                por_tema[t] += 1
            if total % 20000 == 0:
                print(f"  {total}…", flush=True)

    con.executemany(
        "INSERT INTO temas VALUES (?,?)", sorted(por_tema.items(), key=lambda x: -x[1])
    )
    con.execute("CREATE INDEX idx_rating ON puzzles(rating)")
    con.execute("CREATE INDEX idx_temas ON puzzles(themes)")
    con.execute("CREATE INDEX idx_dif ON puzzles(dif)")
    con.commit()
    con.close()

    print(f"\n{total} posiciones · {saltados} descartadas")
    print("dificultad:", dict(por_dif))
    print(f"temas: {len(por_tema)}")
    print(f"tamaño: {Path(salida).stat().st_size / 1024 / 1024:.0f} MB → {salida}")


def _fen_tras(fen_antes: str, primera: str) -> str:
    tablero = chess.Board(fen_antes)
    tablero.push(chess.Move.from_uci(primera))
    return tablero.fen()


if __name__ == "__main__":
    if len(sys.argv) < 3:
        print(__doc__)
        sys.exit(1)
    main(sys.argv[1], sys.argv[2])
