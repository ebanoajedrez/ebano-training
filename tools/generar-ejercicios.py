#!/usr/bin/env python3
"""Genera los paquetes de ejercicios de ÉbanoTraining a partir de la base de Lichess.

La base de puzzles de Lichess es de dominio público (CC0): https://database.lichess.org/#puzzles
De ahí se sacan mates en 1, 2 y 3, patrones de mate con nombre y táctica por temas, ya
verificados por Lichess. Los finales típicos son posiciones de manual, comprobadas aquí.

OJO con el formato: el FEN de cada fila es la posición ANTES de la jugada del rival, y Moves[0] es
esa jugada. El ejercicio empieza después de aplicarla: ese FEN es el del tablero y Moves[1:] la
solución. Así salen ejercicios de blancas y de negras, cada uno con el lado que mueve.

Uso:  python3 generar-ejercicios.py [ruta_del_csv]
"""
import csv
import io
import json
import sys
from pathlib import Path

import chess

SALIDA = Path("/home/jfebles/Documentos/Ebonotraining/app-android/app/src/main/assets/ejercicios")
CSV_POR_DEFECTO = Path.home() / ".hermes/cache/scratch/lichess_puzzles.csv"

MIN_RATING, MAX_RATING = 600, 1900
MIN_POPULARIDAD = 80

PATRONES = {
    "backRankMate": "mate del pasillo",
    "corridorMate": "mate del pasillo",
    "smotheredMate": "mate de la coz",
    "arabianMate": "mate árabe",
    "bodenMate": "mate de Boden",
    "dovetailMate": "mate de Damiano",
    "hookMate": "mate del gancho",
    "doubleBishopMate": "mate de los dos alfiles",
    "anastasiaMate": "mate de Anastasia",
    "operaMate": "mate de la ópera",
    "killBoxMate": "mate en caja",
    "vukovicMate": "mate de Vukovic",
    "pillsburysMate": "mate de Pillsbury",
    "morphysMate": "mate de Morphy",
    "grecosMate": "mate de Greco",
    "lolliMate": "mate de Lolli",
    "triangleMate": "mate del triángulo",
    "queensideCastleMate": "mate con enroque largo",
}

TACTICAS = {
    "fork": "horquilla",
    "pin": "clavada",
    "skewer": "rayos X",
    "discoveredAttack": "ataque descubierto",
    "doubleCheck": "jaque doble",
    "deflection": "desvío",
    "attraction": "atracción",
    "sacrifice": "sacrificio",
    "hangingPiece": "pieza colgada",
    "trappedPiece": "pieza atrapada",
    "interference": "interferencia",
    "clearance": "despeje",
}

CUOTAS = {"mate1": 150, "mate2": 150, "mate3": 100, "patrones": 200, "tactica": 400}


def linea_san(fen, ucis):
    """Convierte la lista de jugadas UCI de Lichess en una línea SAN desde esa posición."""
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


def main():
    ruta = Path(sys.argv[1]) if len(sys.argv) > 1 else CSV_POR_DEFECTO
    if not ruta.exists():
        sys.exit(f"No encuentro el CSV de Lichess en {ruta}")
    SALIDA.mkdir(parents=True, exist_ok=True)

    paquetes = {k: [] for k in CUOTAS}
    vistos = set()
    filas = 0

    with io.open(ruta, encoding="utf-8", newline="") as f:
        lector = csv.DictReader(f)
        for fila in lector:
            filas += 1
            if all(len(v) >= CUOTAS[k] for k, v in paquetes.items()):
                break
            temas = set((fila.get("Themes") or "").split())
            try:
                rating = int(fila["Rating"])
                popularidad = int(fila["Popularity"])
            except (KeyError, ValueError):
                continue
            if not (MIN_RATING <= rating <= MAX_RATING) or popularidad < MIN_POPULARIDAD:
                continue
            ucis = (fila.get("Moves") or "").split()
            if len(ucis) < 2:
                continue
            # En la base de Lichess el FEN es la posición ANTES de la jugada del rival:
            # esa jugada (ucis[0]) es la que hay que aplicar; el ejercicio empieza después.
            tablero = chess.Board(fila["FEN"])
            try:
                primera = chess.Move.from_uci(ucis[0])
            except ValueError:
                continue
            if primera not in tablero.legal_moves:
                continue
            tablero.push(primera)
            fen = tablero.fen()
            if fen in vistos:
                continue
            linea = linea_san(fen, ucis[1:])
            if len(linea) < 1:
                continue
            # el que resuelve es el que mueve en esa posición, y la línea acaba en mate
            prueba = chess.Board(fen)
            for san in linea:
                prueba.push_san(san)
            if not prueba.is_checkmate():
                continue

            # datos al estilo de Lichess, y la jugada previa del rival para sombrearla
            base = {
                "id": fila.get("PuzzleId", ""),
                "rating": rating,
                "temas": sorted(temas),
                "url": fila.get("GameUrl", ""),
                "fen": fen,
                "fen_antes": fila["FEN"],
                "previa": ucis[0],
                "soluciones": [linea],
            }

            anotado = False
            for nivel, tema in (("mate1", "mateIn1"), ("mate2", "mateIn2"), ("mate3", "mateIn3")):
                # el que resuelve mueve 1, 2 o 3 veces: (n+1)//2 jugadas en la línea
                if (len(linea) + 1) // 2 != int(nivel[-1]):
                    continue
                if tema in temas and len(paquetes[nivel]) < CUOTAS[nivel]:
                    paquetes[nivel].append({**base, "distancia": int(nivel[-1])})
                    anotado = True
                    break

            if not anotado and len(paquetes["patrones"]) < CUOTAS["patrones"]:
                for clave, nombre in PATRONES.items():
                    if clave in temas:
                        paquetes["patrones"].append({**base, "tipo": nombre, "distancia": 0})
                        anotado = True
                        break

            if not anotado and len(paquetes["tactica"]) < CUOTAS["tactica"]:
                for clave, nombre in TACTICAS.items():
                    if clave in temas:
                        paquetes["tactica"].append({**base, "tipo": nombre, "distancia": 0})
                        break

            vistos.add(fen)

    for nombre, lista in paquetes.items():
        destino = SALIDA / f"{nombre}.json"
        datos = {"ejercicios": lista}
        if nombre.startswith("mate"):
            datos["nivel"] = int(nombre[-1])
        destino.write_text(json.dumps(datos, ensure_ascii=False, indent=1), encoding="utf-8")
        print(f"{nombre}: {len(lista)} ejercicios → {destino.name}")

    # finales de manual, comprobados con python-chess
    finales = [
        {"nombre": "Rey y peón contra rey", "fen": "8/8/8/4k3/8/4K3/4P3/8 w - - 0 1",
         "idea": "El rey delante del peón y la oposición: la base de todos los finales. Ganan blancas."},
        {"nombre": "La oposición", "fen": "8/8/4k3/8/4K3/8/4P3/8 w - - 0 1",
         "idea": "Hay que llegar a e5, d5 o f5 con el rey. Ganan blancas."},
        {"nombre": "Torre y peón contra torre", "fen": "8/8/8/8/3k4/8/3PK3/3R4 w - - 0 1",
         "idea": "El final más frecuente de la práctica: construir el puente con la torre."},
        {"nombre": "Torre contra peón pasado", "fen": "8/8/8/8/1k6/8/1P6/K1r5 w - - 0 1",
         "idea": "La torre da tablas si llega a tiempo: jaques desde detrás o desde el lado."},
        {"nombre": "Dama contra peón en séptima", "fen": "8/8/8/8/8/5k2/6p1/4K2Q w - - 0 1",
         "idea": "Cuidado con el ahogado: primero se acerca el rey, luego se remata con la dama."},
        {"nombre": "Alfiles del mismo color", "fen": "8/8/4k3/8/2b5/8/8/3BK3 w - - 0 1",
         "idea": "Con alfiles del mismo color no hay mate si el rey llega a la casilla buena: tablas."},
        {"nombre": "Dos peones contra uno", "fen": "8/8/8/4k3/8/2P1P3/8/4K3 w - - 0 1",
         "idea": "El peón de más no gana solo: hay que crear un peón pasado."},
        {"nombre": "Torre contra dos peones", "fen": "8/8/4k3/8/8/8/1p1p4/K1R5 w - - 0 1",
         "idea": "La torre corta el paso a los peones desde detrás."},
    ]
    buenos = []
    for f in finales:
        t = chess.Board(f["fen"])
        if not t.is_valid() or t.is_checkmate() or t.is_stalemate():
            print("  descartado:", f["nombre"])
            continue
        f["blancas_juegan"] = t.turn == chess.WHITE
        buenos.append(f)
    (SALIDA / "finales.json").write_text(
        json.dumps({"finales": buenos}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"finales: {len(buenos)}")
    print(f"(leídas {filas} filas del CSV)")


if __name__ == "__main__":
    main()
