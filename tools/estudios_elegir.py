#!/usr/bin/env python3
"""Elige estudios de Lichess en castellano y los guarda como packs de la pantalla Aprende.

Lee los ids de /tmp/estudios-ids.json (los saca tools/estudios.py con el navegador, porque
lichess bloquea las listas por tema a los scripts), descarga cada PGN, mide cuánto texto
tiene y cuánto castellano, y guarda los mejores en assets/aprende/.
"""
import json
import re
import sys
import time
import urllib.request
from pathlib import Path

DESTINO = Path(__file__).resolve().parent.parent / "app-android/app/src/main/assets/aprende"
CABECERAS = {"User-Agent": "Mozilla/5.0 (EbanoTraining)"}

PALABRAS_ES = {
    "que", "las", "del", "los", "una", "para", "con", "por", "peón", "peon", "torre",
    "blancas", "negras", "rey", "dama", "alfil", "caballo", "casilla", "jugada", "mate",
    "final", "partida", "puede", "pero", "más", "mas", "cuando", "esto", "esta", "hay",
    "esto", "sus", "sobre", "también", "tambien", "así", "asi", "aquí", "aqui", "es",
}


def bajar(url):
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=CABECERAS), timeout=30) as r:
            return r.read().decode("utf-8", "replace")
    except Exception:
        return None


def puntuar(pgn):
    capitulos = pgn.count("[Event ")
    textos = re.findall(r"\{([^}]*)\}", pgn)
    texto = sum(len(t) for t in textos)
    palabras = re.findall(r"[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]{3,}", " ".join(textos))
    total = max(len(palabras), 1)
    espanol = sum(1 for p in palabras if p.lower() in PALABRAS_ES) / total
    titulo = (re.search(r'\[StudyName "([^"]*)"\]', pgn) or [None, ""])[1]
    return {"capitulos": capitulos, "texto": texto, "espanol": espanol, "titulo": titulo}


def main():
    guardar = "--guardar" in sys.argv
    ids = json.load(open("/tmp/estudios-ids.json"))
    unicos = []
    for tema, lista in ids.items():
        for ident in lista:
            if all(ident != u[0] for u in unicos):
                unicos.append((ident, tema))

    print(f"{len(unicos)} estudios; comprobando cuáles están en castellano y tienen texto…\n")
    buenos = []
    fallos = 0
    for ident, tema in unicos:
        pgn = bajar(f"https://lichess.org/api/study/{ident}.pgn")
        if not pgn or "[Event " not in pgn:
            fallos += 1
            time.sleep(1.0)
            pgn = bajar(f"https://lichess.org/api/study/{ident}.pgn")
            if not pgn or "[Event " not in pgn:
                continue
        p = puntuar(pgn)
        if p["espanol"] < 0.06 or p["texto"] < 5000:
            continue
        p["tema"] = tema
        buenos.append((p["espanol"] ** 2 * p["texto"] ** 0.5, ident, p, pgn))
        print(f"  {ident} [{tema}] {p['capitulos']:2d} cap · {p['texto']//1000:3d}k · "
              f"es {p['espanol']*100:4.1f}% · {p['titulo'][:55]}")
        time.sleep(0.6)

    print(f"\n{fallos} no se pudieron descargar")
    buenos.sort(key=lambda x: -x[0])
    if guardar:
        DESTINO.mkdir(parents=True, exist_ok=True)
        for viejo in DESTINO.glob("*.pgn"):
            viejo.unlink()
        # curaduría: como mucho dos por tema, para que haya variedad y no cuatro partes del mismo
        por_tema = {}
        elegidos = []
        for item in buenos:
            tema = item[2]["tema"]
            if por_tema.get(tema, 0) >= 2:
                continue
            por_tema[tema] = por_tema.get(tema, 0) + 1
            elegidos.append(item)
            if len(elegidos) >= 8:
                break
        for _, ident, p, pgn in elegidos:
            slug = re.sub(r"[^a-z0-9]+", "-", p["titulo"].lower()).strip("-")[:48] or ident
            (DESTINO / f"{slug}.pgn").write_text(pgn, encoding="utf-8")
            print(f"guardado {slug}.pgn · {len(pgn)//1024} KB · {p['capitulos']} capítulos")
    else:
        for _, ident, p, _ in buenos[:12]:
            print(f"{ident} · {p['titulo'][:70]}")


if __name__ == "__main__":
    main()
