#!/usr/bin/env python3
"""Descarga los finales de listudy.org (AGPL-3) y arma el paquete de la app.

Salida: app-android/app/src/main/assets/finales/finales.json

Estructura (la misma que listudy):
  categorías → capítulos → posiciones (FEN + resultado esperado)
Cada posición se verifica con Stockfish antes de publicarla.
"""
import json
import re
import time
import urllib.request
from pathlib import Path

import chess
import chess.engine

BASE = "https://listudy.org/es/endgames"
RAIZ = Path(__file__).resolve().parent.parent
SALIDA = RAIZ / "app-android/app/src/main/assets/finales/finales.json"
MOTOR = "/home/jfebles/Documentos/Planilla2PGN/engines/stockfish/stockfish"

# las 12 categorías de listudy, con su nombre en castellano
CATEGORIAS = [
    ("basic", "Jaque mate", "Técnicas básicas para dar mate."),
    ("king-and-pawn", "Rey y peón", "Ganar solo con peones."),
    ("kings-bishops-and-pawns", "Alfiles y peones", "Solo alfiles y peones."),
    ("knights-bishops-and-pawns", "Caballos, alfiles y peones", "Piezas menores con peones."),
    ("two-minor-pieces-against-one", "Dos menores contra uno", "Dos piezas menores contra una."),
    ("rook-against-pawns", "Torre contra peones", "La torre contra los peones."),
    ("rook-against-minor-pieces", "Torre contra menores", "Torre contra piezas menores."),
    ("minor-pieces-against-rook", "Menores contra torre", "Piezas menores contra la torre."),
    ("queen-against-pawns", "Dama contra peones", "La dama contra los peones."),
    ("queens-and-pawns", "Damas y peones", "Damas con peones."),
    ("queen-against-rook", "Dama contra torre", "Dama contra torre."),
    ("queen-against-minor-pieces", "Dama contra menores", "Dama contra piezas menores."),
]

POR_CATEGORIA = 8
CABECERAS = {"User-Agent": "EbanoTraining/0.20 (uso educativo, sin ánimo de lucro)"}


def bajar(url: str) -> str | None:
    peticion = urllib.request.Request(url, headers=CABECERAS)
    try:
        with urllib.request.urlopen(peticion, timeout=25) as r:
            if r.status != 200:
                return None
            return r.read().decode("utf-8", "replace")
    except Exception:
        return None


def capitulos(slug: str) -> list[str]:
    html = bajar(f"{BASE}/{slug}")
    if not html:
        return []
    enlaces = re.findall(rf'href="/es/endgames/{slug}/([a-z0-9-]+)/\d+"', html)
    vistos, orden = set(), []
    for c in enlaces:
        if c not in vistos:
            vistos.add(c)
            orden.append(c)
    return orden


def posiciones(slug: str, cap: str, tope: int) -> list[dict]:
    salida = []
    for n in range(1, tope + 1):
        html = bajar(f"{BASE}/{slug}/{cap}/{n}")
        if not html:
            break
        fen = re.search(r'fen\s*=\s*"([^"]+)"', html)
        meta = re.search(r'target_result\s*=\s*"([wd])"', html)
        if not fen:
            break
        salida.append({"fen": fen.group(1), "meta": meta.group(1) if meta else "w"})
        time.sleep(0.2)
    return salida


def describe(tablero: chess.Board) -> str:
    """«Rey y peón contra rey» a partir del material."""
    def piezas(color):
        cuenta = {}
        for p in tablero.piece_map().values():
            if p.color == color:
                cuenta[p.piece_type] = cuenta.get(p.piece_type, 0) + 1
        return cuenta

    nombres = {chess.PAWN: "peón", chess.KNIGHT: "caballo", chess.BISHOP: "alfil",
               chess.ROOK: "torre", chess.QUEEN: "dama", chess.KING: "rey"}
    plural = {chess.PAWN: "peones", chess.KNIGHT: "caballos", chess.BISHOP: "alfiles",
              chess.ROOK: "torres", chess.QUEEN: "damas"}

    def texto(cuenta, con_rey=True):
        partes = []
        for tipo in (chess.QUEEN, chess.ROOK, chess.BISHOP, chess.KNIGHT, chess.PAWN):
            if tipo in cuenta:
                n = cuenta[tipo]
                partes.append(f"{n} {nombres[tipo] if n == 1 else plural[tipo]}")
        if con_rey:
            partes.append("rey")
        return " y ".join(partes) if partes else "rey"

    blancas, negras = piezas(chess.WHITE), piezas(chess.BLACK)
    texto_b, texto_n = texto(blancas), texto(negras)
    return (texto_b + " contra " + texto_n).capitalize()


def main():
    motor = chess.engine.SimpleEngine.popen_uci(MOTOR)
    paquete = {"categorias": []}
    total = 0

    for slug, nombre, desc in CATEGORIAS:
        caps = capitulos(slug)
        lista = []
        for cap in caps:
            if len(lista) >= POR_CATEGORIA:
                break
            for p in posiciones(slug, cap, POR_CATEGORIA - len(lista)):
                try:
                    tablero = chess.Board(p["fen"])
                except ValueError:
                    continue
                if not tablero.is_valid():
                    continue
                # ¿qué dice el motor?
                info = motor.analyse(tablero, chess.engine.Limit(depth=20))
                puntaje = info["score"].pov(chess.WHITE)
                cp = puntaje.score(mate_score=100000)
                if abs(cp) > 90000:      # mate
                    real = "w" if cp > 0 else "d"
                elif cp > 120:
                    real = "w"
                elif cp < -120:
                    real = "d"           # en estos finales, si el que mueve no gana, es tablas
                else:
                    real = "d"
                # si listudy dice ganar y el motor lo confirma, vale; si no, fuera
                if p["meta"] == "w" and real != "w":
                    continue
                if p["meta"] == "d" and abs(cp) > 300:
                    continue
                lista.append({
                    "nombre": describe(tablero),
                    "fen": p["fen"],
                    "meta": p["meta"],
                    "idea": ("Juegan " + ("blancas y ganan." if tablero.turn else "negras y ganan.")
                             if p["meta"] == "w" and tablero.turn == chess.WHITE
                             else "Juegan " + ("blancas" if tablero.turn else "negras")
                             + (" y ganan." if p["meta"] == "w" else " y son tablas.")),
                    "cp": cp,
                })
        if lista:
            paquete["categorias"].append({
                "nombre": nombre, "descripcion": desc, "slug": slug, "finales": lista,
            })
            total += len(lista)
        print(f"{nombre}: {len(lista)}")

    motor.quit()
    SALIDA.parent.mkdir(parents=True, exist_ok=True)
    SALIDA.write_text(json.dumps(paquete, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"\n{total} posiciones en {len(paquete['categorias'])} categorías → {SALIDA}")
    print(f"tamaño: {SALIDA.stat().st_size / 1024:.0f} KB")


if __name__ == "__main__":
    main()
