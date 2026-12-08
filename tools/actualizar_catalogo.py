#!/usr/bin/env python3
"""Genera catalogo-club/catalogo.json a partir de los .pgn que haya en catalogo-club/aprende/.

Se ejecuta a mano o desde GitHub Actions cada vez que se sube un PGN al repositorio. La app lee ese
JSON desde raw.githubusercontent.com (sin la API de GitHub, que limita a 60 consultas por hora e IP).

Uso:
    python tools/actualizar_catalogo.py
"""
import hashlib
import json
import re
import sys
from datetime import date
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
CARPETA = RAIZ / "catalogo-club" / "aprende"
SALIDA = RAIZ / "catalogo-club" / "catalogo.json"
REPO = "https://raw.githubusercontent.com/ebanoajedrez/ebano-training/main/catalogo-club/aprende/"


def titulo_de(pgn: str, por_defecto: str) -> str:
    """El [StudyName] del primer bloque (el título del estudio); si no, el [Event]."""
    for linea in pgn.splitlines():
        m = re.match(r'\[StudyName\s+"(.*)"\]', linea.strip())
        if m and m.group(1).strip():
            return m.group(1).strip()
    for linea in pgn.splitlines():
        m = re.match(r'\[Event\s+"(.*)"\]', linea.strip())
        if m and m.group(1).strip():
            return m.group(1).strip()
    return por_defecto


def leer_catalogo_anterior() -> dict:
    if not SALIDA.exists():
        return {}
    try:
        datos = json.loads(SALIDA.read_text(encoding="utf-8"))
        return {p["id"]: p for p in datos.get("packs", [])}
    except Exception:
        return {}


def main() -> int:
    anteriores = leer_catalogo_anterior()
    CARPETA.mkdir(parents=True, exist_ok=True)
    packs = []

    for fichero in sorted(CARPETA.glob("*.pgn")):
        contenido = fichero.read_bytes()
        sha = hashlib.sha256(contenido).hexdigest()
        ident = fichero.stem
        antes = anteriores.get(ident)
        # la versión solo sube cuando el contenido cambia
        version = 1
        if antes:
            version = antes.get("version", 1) if antes.get("sha256") == sha else antes.get("version", 1) + 1
        packs.append({
            "id": ident,
            "modulo": "aprende",
            "titulo": titulo_de(contenido.decode("utf-8", "replace"), fichero.stem.replace("-", " ")),
            "version": version,
            "bytes": len(contenido),
            "sha256": sha,
            "url": REPO + fichero.name,
        })

    catalogo = {"actualizado": date.today().isoformat(), "packs": packs}
    SALIDA.parent.mkdir(parents=True, exist_ok=True)
    SALIDA.write_text(json.dumps(catalogo, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{len(packs)} packs en {SALIDA.relative_to(RAIZ)}")
    for p in packs:
        print(f"  {p['id']:32} v{p['version']}  {p['bytes']:>8} bytes  {p['titulo']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
