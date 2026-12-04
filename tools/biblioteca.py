#!/usr/bin/env python3
"""Construye la biblioteca de ejercicios (50 MiB) a partir de la base pública de Lichess.

- Filtra por calidad (popularidad, partidas jugadas, desviación).
- Equilibra por dificultad (25 % fácil / 50 % medio / 25 % difícil) y por tema.
- Aplica la jugada previa del rival (el FEN de Lichess es anterior a ella) y pasa la solución a SAN.
- Guarda todo en SQLite con sus índices, con tope duro de tamaño.
- Deja también la tabla de temas con su recuento, para el árbol de la app.

Uso:  python3 biblioteca.py [ruta_del_csv] [tamaño_mib]
"""
import csv
import io
import json
import random
import sqlite3
import sys
from collections import defaultdict
from pathlib import Path

import chess

CSV_POR_DEFECTO = Path.home() / ".hermes/cache/scratch/lichess_puzzles.csv"
SALIDA = Path("/home/jfebles/Documentos/Ebonotraining/biblioteca")
DB = SALIDA / "biblioteca.db"
TEMAS = SALIDA / "temas.json"

MIN_POPULARIDAD, MIN_PARTIDAS, MAX_RD = 70, 200, 100
TOPE_POR_CUBO = 2500         # candidatos guardados por (dificultad, tema)
REPARTO = {"facil": 0.25, "medio": 0.50, "dificil": 0.25}

# Temas de "forma" que no sirven para elegir el cubo
GENERICOS = {
    "opening", "middlegame", "endgame", "oneMove", "short", "long", "veryLong",
    "crushing", "advantage", "equality", "master", "masterVsMaster", "superGM",
    "mate", "defensiveMove", "attraction", "mateIn1", "mateIn2", "mateIn3",
}

# Prioridad para elegir el tema del cubo: primero el mate con nombre, luego el motivo
PRIORIDAD = [
    "smotheredMate", "backRankMate", "arabianMate", "bodenMate", "dovetailMate", "hookMate",
    "doubleBishopMate", "anastasiaMate", "operaMate", "pillsburysMate", "morphysMate",
    "grecosMate", "lolliMate", "vukovicMate", "killBoxMate", "corridorMate", "triangleMate",
    "queensideCastleMate", "doubleCheck", "fork", "pin", "skewer", "discoveredAttack",
    "xRayAttack", "deflection", "clearance", "interference", "sacrifice", "hangingPiece",
    "trappedPiece", "capturingDefender", "intermezzo", "quietMove", "zugzwang",
    "attraction", "mateIn1", "mateIn2", "mateIn3",
]


def dificultad(rating: int) -> str:
    if rating < 1200:
        return "facil"
    if rating < 1900:
        return "medio"
    return "dificil"


def tema_del_cubo(temas: set) -> str:
    for t in PRIORIDAD:
        if t in temas:
            return t
    especificos = sorted(t for t in temas if t not in GENERICOS)
    return especificos[0] if especificos else (sorted(temas)[0] if temas else "general")


def linea_san(fen: str, ucis: list) -> list:
    tablero = chess.Board(fen)
    linea = []
    for uci in ucis:
        try:
            movida = chess.Move.from_uci(uci)
        except ValueError:
            return []
        if movida not in tablero.legal_moves:
            return []
        linea.append(tablero.san(movida))
        tablero.push(movida)
    return linea


def recoger(ruta: Path):
    cubos = defaultdict(list)
    vistos = defaultdict(int)
    leidas = 0
    with io.open(ruta, encoding="utf-8", newline="") as f:
        for fila in csv.DictReader(f):
            leidas += 1
            try:
                rating = int(fila["Rating"])
                popularidad = int(fila["Popularity"])
                partidas = int(fila["NbPlays"])
                rd = int(fila["RatingDeviation"])
            except (KeyError, ValueError):
                continue
            if popularidad < MIN_POPULARIDAD or partidas < MIN_PARTIDAS or rd > MAX_RD:
                continue
            ucis = (fila.get("Moves") or "").split()
            if len(ucis) < 2:
                continue
            # el FEN es anterior a la jugada del rival: se aplica y el ejercicio empieza después
            tablero = chess.Board(fila["FEN"])
            try:
                primera = chess.Move.from_uci(ucis[0])
            except ValueError:
                continue
            if primera not in tablero.legal_moves:
                continue
            tablero.push(primera)
            fen = tablero.fen()
            linea = linea_san(fen, ucis[1:])
            if not linea:
                continue
            temas = set(fila["Themes"].split())
            prueba = chess.Board(fen)
            try:
                for san in linea:
                    prueba.push_san(san)
            except ValueError:
                continue
            if any(t.startswith("mateIn") for t in temas) and not prueba.is_checkmate():
                continue
            cubo = (dificultad(rating), tema_del_cubo(temas))
            visto = vistos[cubo]
            vistos[cubo] = visto + 1
            registro = (
                fila["PuzzleId"], fen, fila["FEN"], ucis[0], " ".join(linea),
                rating, " " + fila["Themes"] + " ", fila.get("GameUrl", ""), cubo[0],
            )
            lista = cubos[cubo]
            if len(lista) < TOPE_POR_CUBO:
                lista.append(registro)
            else:
                i = random.randint(0, visto)
                if i < TOPE_POR_CUBO:
                    lista[i] = registro
            if leidas % 250000 == 0:
                print(f"  leídas {leidas:,} filas · cubos {len(cubos)}", flush=True)
    print(f"Leídas {leidas:,} filas · {len(cubos)} cubos con candidatos")
    return cubos


def main():
    ruta = Path(sys.argv[1]) if len(sys.argv) > 1 else CSV_POR_DEFECTO
    limite_mib = int(sys.argv[2]) if len(sys.argv) > 2 else 50
    if not ruta.exists():
        sys.exit(f"No encuentro el CSV en {ruta}")
    random.seed(20261130)
    SALIDA.mkdir(parents=True, exist_ok=True)
    if DB.exists():
        DB.unlink()

    print("Recogiendo candidatos…")
    cubos = recoger(ruta)

    con = sqlite3.connect(DB)
    con.executescript("""
        PRAGMA journal_mode=DELETE;
        PRAGMA synchronous=OFF;
        CREATE TABLE puzzles(
            id TEXT PRIMARY KEY, fen TEXT, fen_antes TEXT, previa TEXT, moves TEXT,
            rating INTEGER, themes TEXT, url TEXT, dif TEXT
        );
        CREATE TABLE temas(tema TEXT PRIMARY KEY, cuantos INTEGER);
        """)
    limite = limite_mib * 1024 * 1024 * 0.94   # se deja sitio para índices
    usados = set()
    total = 0
    por_dif = defaultdict(int)
    por_tema = defaultdict(int)

    # reparto por dificultad, y dentro de cada una, una vuelta por tema
    for dif, proporcion in REPARTO.items():
        objetivo = int(limite * proporcion)
        escritos = 0
        temas = [t for (d, t) in cubos if d == dif]
        while temas and escritos < objetivo:
            for tema in list(temas):
                lista = cubos[(dif, tema)]
                if not lista:
                    temas.remove(tema)
                    continue
                registro = lista.pop()
                if registro[0] in usados:
                    continue
                con.execute("INSERT INTO puzzles VALUES (?,?,?,?,?,?,?,?,?)", registro)
                usados.add(registro[0])
                escritos += 1
                total += 1
                por_dif[dif] += 1
                for t in registro[6].split():
                    por_tema[t] += 1
                if escritos % 500 == 0:
                    con.commit()
                    if DB.stat().st_size >= objetivo:
                        break
            con.commit()
            if DB.stat().st_size >= objetivo:
                break

    # segunda vuelta: si sobra sitio (los difíciles son pocos), se rellena con lo que quede
    restantes = [c for cubos2 in cubos.values() for c in cubos2]
    random.shuffle(restantes)
    for registro in restantes:
        if registro[0] in usados:
            continue
        con.execute("INSERT INTO puzzles VALUES (?,?,?,?,?,?,?,?,?)", registro)
        usados.add(registro[0])
        total += 1
        por_dif[registro[8]] += 1
        for t in registro[6].split():
            por_tema[t] += 1
        if total % 500 == 0:
            con.commit()
            if DB.stat().st_size >= limite:
                break
    con.commit()

    con.executemany(
        "INSERT INTO temas(tema, cuantos) VALUES (?,?)",
        sorted(por_tema.items(), key=lambda x: -x[1])
    )
    con.execute("CREATE INDEX idx_rating ON puzzles(rating)")
    con.execute("CREATE INDEX idx_dif ON puzzles(dif)")
    con.commit()
    con.execute("VACUUM")
    con.close()

    mb = DB.stat().st_size / (1024 * 1024)
    print(f"Biblioteca: {mb:.1f} MiB · {total:,} posiciones")
    for dif in ("facil", "medio", "dificil"):
        print(f"  {dif:8}: {por_dif[dif]:,}")

    # temas ordenados por frecuencia, para el árbol de la app
    temas = [{"tema": t, "cuantos": c} for t, c in sorted(por_tema.items(), key=lambda x: -x[1])]
    TEMAS.write_text(json.dumps({"temas": temas}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"Temas distintos: {len(temas)} → {TEMAS.name}")


if __name__ == "__main__":
    main()
