#!/usr/bin/env python3
"""Busca estudios de Lichess en castellano con mucho texto y los deja listos como packs.

Descarga los PGN de los estudios mejor valorados de los temas (finales, táctica, aperturas…),
se queda con los que están en español y tienen comentarios, y los guarda en
`app-android/app/src/main/assets/aprende/`.

Uso:
    python tools/estudios.py            # busca y propone
    python tools/estudios.py --guardar  # además los guarda como packs
"""
import re
import sys
import time
import urllib.request
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
DESTINO = RAIZ / "app-android/app/src/main/assets/aprende"

TEMAS = [
    "Finales", "T%C3%A1ctica", "Estrategia", "Aperturas", "Principiantes",
    "Mate", "C%C3%A1lculo", "Medio%20juego",
]

CABECERAS = {"User-Agent": "Mozilla/5.0 (EbanoTraining) "}

PALABRAS_ES = {
    "que", "las", "del", "los", "una", "para", "con", "por", "peón", "peon", "torre",
    "blancas", "negras", "rey", "dama", "alfil", "caballo", "casilla", "jugada", "mate",
    "final", "partida", "puede", "pero", "más", "mas", "cuando", "esto", "esta", "hay",
}


def bajar(url: str) -> str | None:
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=CABECERAS), timeout=30) as r:
            return r.read().decode("utf-8", "replace")
    except Exception:
        return None


def estudios_del_tema(tema: str) -> list[tuple[str, str]]:
    html = bajar(f"https://lichess.org/study/topic/{tema}/popular")
    if not html:
        return []
    # <a href="/study/XXXXXXXX">…titulo…</a>
    salida = []
    for m in re.finditer(r'href="/study/([A-Za-z0-9]{8})"[^>]*>(.{0,200}?)</a>', html, re.S):
        ident = m.group(1)
        texto = re.sub(r"<[^>]+>", " ", m.group(2))
        texto = re.sub(r"\s+", " ", texto).strip()
        if texto:
            salida.append((ident, texto))
    vistos, limpio = set(), []
    for ident, texto in salida:
        if ident in vistos:
            continue
        vistos.add(ident)
        limpio.append((ident, texto))
    return limpio


def puntuar(pgn: str) -> dict:
    capitulos = pgn.count("[Event ")
    comentarios = sum(len(c) for c in re.findall(r"\{([^}]*)\}", pgn))
    palabras = re.findall(r"[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]{3,}", " ".join(re.findall(r"\{([^}]*)\}", pgn)))
    total = max(len(palabras), 1)
    espanol = sum(1 for p in palabras if p.lower() in PALABRAS_ES) / total
    return {
        "capitulos": capitulos,
        "texto": comentarios,
        "espanol": espanol,
        "titulo": (re.search(r'\[StudyName "([^"]*)"\]', pgn) or [None, ""])[1],
    }


def main():
    guardar = "--guardar" in sys.argv
    candidatos = {}
    for tema in TEMAS:
        for ident, titulo in estudios_del_tema(tema)[:12]:
            candidatos.setdefault(ident, titulo)
        time.sleep(0.4)

    print(f"{len(candidatos)} estudios candidatos; mirando cuáles están en castellano…\n")
    buenos = []
    for ident, titulo in candidatos.items():
        pgn = bajar(f"https://lichess.org/api/study/{ident}.pgn")
        if not pgn or "[Event " not in pgn:
            continue
        p = puntuar(pgn)
        if p["espanol"] < 0.05 or p["texto"] < 4000:
            continue
        buenos.append((p["espanol"] * p["texto"] ** 0.5, ident, p, pgn))
        print(
            f"  {ident} · {p['capitulos']:2d} cap · {p['texto'] // 1000:3d} k de texto · "
            f"es {p['espanol'] * 100:4.1f} % · {p['titulo'][:60]}"
        )
        time.sleep(0.25)

    buenos.sort(reverse=True)
    print(f"\n{len(buenos)} en castellano con texto. Los mejores:")
    for _, ident, p, _ in buenos[:10]:
        print(f"  {ident} {p['titulo'][:70]}")

    if guardar:
        DESTINO.mkdir(parents=True, exist_ok=True)
        elegidos = buenos[:6]
        for _, ident, p, pgn in elegidos:
            slug = re.sub(r"[^a-z0-9]+", "-", p["titulo"].lower()).strip("-")[:50] or ident
            ruta = DESTINO / f"{slug}.pgn"
            ruta.write_text(pgn, encoding="utf-8")
            print(f"guardado {ruta.name} ({len(pgn) // 1024} KB)")


if __name__ == "__main__":
    main()
