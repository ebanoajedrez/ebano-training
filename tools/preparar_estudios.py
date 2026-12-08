#!/usr/bin/env python3
"""Prepara los estudios del club: descarga de Lichess, limpia nombres de autor y guarda el PGN.

- Cambia [Event] y [StudyName] por el título del club.
- Quita [Annotator] (el nombre del autor) y deja la fuente en [Source].
- Borra del texto las menciones a autores concretos, marcas y hackatones.

Uso:  python tools/preparar_estudios.py
"""
import re
import sys
import urllib.parse
import urllib.request
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
DESTINO = RAIZ / "catalogo-club" / "aprende"

# id de Lichess → (archivo, título que se ve en la app)
ESTUDIOS = {
    "Cq2P7bZ6": ("apertura-como-jugar", "Apertura: cómo jugarla con criterio"),
    "tAclj5QM": ("estrategia-medio-juego", "Estrategia de medio juego"),
    "JkZgf3yw": ("finales-de-peones", "Finales de peones: los básicos"),
    "3FphrK6k": ("finales-de-peones-avanzados", "Finales de peones: casillas y oposición"),
    "tiQVjsqV": ("finales-de-torre", "Finales de torre: Philidor y Lucena"),
    "1lEUrB3N": ("mates-tipicos", "Mates típicos: los patrones de siempre"),
}

# lo que se borra o se cambia en los comentarios
SUSTITUCIONES = [
    (r"hackat[oó]n(es)?", ""),
    (r"Rey\s*Enigma", ""),
    (r"ChessEnigma", ""),
    (r"penguintactics", ""),
    (r"pikopetar", ""),
    (r"chess\.com", ""),
    (r"Chess\.com", ""),
    (r"(?i)de\s+[Ll]a\s+Villa", "de un manual clásico de finales"),
    (r"(?i)jes[úu]s?\s+de\s+[Ll]a\s+Villa", "un manual clásico de finales"),
    (r"\(MI\s+Roi\s+Reinaldo\)", ""),
    (r"MI\s+Roi\s+Reinaldo", ""),
]


def limpia(texto: str) -> str:
    for patron, cambio in SUSTITUCIONES:
        texto = re.sub(patron, cambio, texto)
    # espacios dobles que hayan quedado
    return re.sub(r"[ \t]{2,}", " ", texto)


def descargar(id_estudio: str) -> str:
    url = "https://lichess.org/api/study/" + urllib.parse.quote(id_estudio) + ".pgn"
    with urllib.request.urlopen(url, timeout=60) as r:
        datos = r.read().decode("utf-8", "replace")
    if "ChapterName" not in datos:
        raise RuntimeError("Lichess no devolvió el PGN (estudio privado o bloqueado)")
    return datos


def limpiar_cabeceras(pgn: str, titulo: str, id_estudio: str) -> str:
    salida = []
    for linea in pgn.splitlines():
        m = re.match(r'\[(\w+)\s+"(.*)"\]\s*$', linea)
        if not m:
            salida.append(linea)
            continue
        clave, valor = m.group(1), m.group(2)
        if clave == "Annotator":
            continue                      # el nombre del autor, fuera
        if clave == "Event":
            salida.append('[Event "%s"]' % limpia(titulo))
            continue
        if clave == "StudyName":
            salida.append('[StudyName "%s"]' % limpia(titulo))
            continue
        if clave in ("StudyURL", "ChapterURL"):
            salida.append('[Source "https://lichess.org/study/%s"]' % id_estudio)
            continue
        salida.append('[%s "%s"]' % (clave, limpia(valor)))
    texto = "\n".join(salida)
    # los comentarios también se limpian
    return re.sub(r"\{([^}]*)\}", lambda m: "{" + limpia(m.group(1)) + "}", texto)


def main() -> int:
    DESTINO.mkdir(parents=True, exist_ok=True)
    fallos = []
    for id_estudio, (archivo, titulo) in ESTUDIOS.items():
        try:
            pgn = descargar(id_estudio)
        except Exception as e:
            print(f"  ✗ {titulo}: {e}")
            fallos.append(titulo)
            continue
        limpio = limpiar_cabeceras(pgn, titulo, id_estudio)
        destino = DESTINO / (archivo + ".pgn")
        destino.write_text(limpio, encoding="utf-8")
        caps = limpio.count("[ChapterName")
        print(f"  ✓ {archivo}.pgn · {caps} capítulos · {len(limpio)} bytes")
    if fallos:
        print("Sin poder descargar:", ", ".join(fallos))
    return 0


if __name__ == "__main__":
    sys.exit(main())
