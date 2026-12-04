#!/usr/bin/env python3
"""Convierte las piezas SVG de Lichess a VectorDrawable de Android.

Uso:  python3 tools/svg2vector.py <conjunto> <dir_salida>
Ej.:  python3 tools/svg2vector.py cburnett app/src/main/res/drawable

Descarga los 12 SVG (wK…bR) de lichess-org/lila, hereda los atributos de TODOS los
grupos anidados (cburnett pone fill="#fff" en un <g> interior del alfil: mirando solo el
grupo exterior, el alfil sale hueco) y escribe un XML por pieza.
"""
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

SVG = "{http://www.w3.org/2000/svg}"
PROPS = ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "fill-rule")

URL = "https://raw.githubusercontent.com/lichess-org/lila/master/public/piece/{set}/{name}.svg"
TIPOS = {"K": "king", "Q": "queen", "R": "rook", "B": "bishop", "N": "knight", "P": "pawn"}
COLORES = {"w": "white", "b": "black"}
NAMED = {"#fff": "#FFFFFFFF", "#ffffff": "#FFFFFFFF", "#000": "#FF000000",
         "#000000": "#FF000000", "#ececec": "#FFECECEC", "white": "#FFFFFFFF",
         "black": "#FF000000", "none": None}
CAPS = {"round": "round", "butt": "butt", "square": "square"}
JOINS = {"round": "round", "miter": "miter", "bevel": "bevel"}


def color(v):
    if v is None:
        return None
    v = v.strip().lower()
    if v in NAMED:
        return NAMED[v]
    if v.startswith("#") and len(v) == 4:      # #abc -> #FFAABBCC
        return "#FF" + "".join(c * 2 for c in v[1:]).upper()
    if v.startswith("#") and len(v) == 7:
        return "#FF" + v[1:].upper()
    return None


def forma_a_path(nodo):
    """Convierte circle/ellipse/rect/line/polygon en un pathData (Android solo tiene <path>)."""
    tag = nodo.tag.replace(SVG, "")
    try:
        if tag == "path":
            return nodo.get("d")
        if tag == "circle":
            cx, cy, r = float(nodo.get("cx", 0)), float(nodo.get("cy", 0)), float(nodo.get("r", 0))
            return (f"M {cx - r} {cy} a {r} {r} 0 1 0 {2 * r} 0 a {r} {r} 0 1 0 {-2 * r} 0 z")
        if tag == "ellipse":
            cx, cy = float(nodo.get("cx", 0)), float(nodo.get("cy", 0))
            rx, ry = float(nodo.get("rx", 0)), float(nodo.get("ry", 0))
            return (f"M {cx - rx} {cy} a {rx} {ry} 0 1 0 {2 * rx} 0 a {rx} {ry} 0 1 0 {-2 * rx} 0 z")
        if tag == "rect":
            x, y = float(nodo.get("x", 0)), float(nodo.get("y", 0))
            w, h = float(nodo.get("width", 0)), float(nodo.get("height", 0))
            return f"M {x} {y} h {w} v {h} h {-w} z"
        if tag == "line":
            return (f"M {nodo.get('x1')} {nodo.get('y1')} L {nodo.get('x2')} {nodo.get('y2')}")
        if tag in ("polygon", "polyline"):
            puntos = nodo.get("points", "").split()
            if not puntos:
                return None
            cuerpo = " L ".join(puntos)
            return f"M {cuerpo}" + (" z" if tag == "polygon" else "")
    except (TypeError, ValueError):
        return None
    return None


def convertir(svg_texto):
    """Recorre el SVG heredando atributos de los grupos y devuelve los <path> de Android."""
    raiz = ET.fromstring(svg_texto)
    salida = []

    def caminar(nodo, heredado):
        props = dict(heredado)
        for clave in PROPS:
            if nodo.get(clave) is not None:
                props[clave] = nodo.get(clave)
        d = forma_a_path(nodo)
        if d:
            trozos = [f'android:pathData="{d}"']
            # SVG: si no hay atributo fill, el relleno por defecto es negro
            relleno = color(props.get("fill", "#000"))
            trazo = color(props.get("stroke"))
            if relleno:
                trozos.append(f'android:fillColor="{relleno}"')
            if trazo:
                trozos.append(f'android:strokeColor="{trazo}"')
                trozos.append(f'android:strokeWidth="{props.get("stroke-width", 1)}"')
                if props.get("stroke-linecap") in CAPS:
                    trozos.append(f'android:strokeLineCap="{CAPS[props["stroke-linecap"]]}"')
                if props.get("stroke-linejoin") in JOINS:
                    trozos.append(f'android:strokeLineJoin="{JOINS[props["stroke-linejoin"]]}"')
            if str(props.get("fill-rule", "")).lower() == "evenodd":
                trozos.append('android:fillType="evenOdd"')
            salida.append("    <path\n      " + "\n      ".join(trozos) + " />")
            return
        for hijo in nodo:
            caminar(hijo, props)

    caminar(raiz, {})
    return "\n".join(salida)



def main():
    conjunto = sys.argv[1] if len(sys.argv) > 1 else "cburnett"
    salida = Path(sys.argv[2] if len(sys.argv) > 2 else "app/src/main/res/drawable")
    salida.mkdir(parents=True, exist_ok=True)
    for color_pieza in ("w", "b"):
        for tipo in TIPOS:
            nombre = f"{color_pieza}{tipo}"
            txt = urllib.request.urlopen(URL.format(set=conjunto, name=nombre)).read().decode()
            cuerpo = convertir(txt)
            xml = (f'<?xml version="1.0" encoding="utf-8"?>\n'
                   f'<!-- Pieza {nombre} del conjunto {conjunto} de Lichess -->\n'
                   f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
                   f'    android:width="45dp" android:height="45dp"\n'
                   f'    android:viewportWidth="45" android:viewportHeight="45">\n'
                   f'{cuerpo}\n</vector>\n')
            destino = salida / f"piece_{COLORES[color_pieza]}_{TIPOS[tipo]}.xml"
            destino.write_text(xml, encoding="utf-8")
            print("escrito", destino)


if __name__ == "__main__":
    main()
