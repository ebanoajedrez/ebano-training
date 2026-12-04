#!/usr/bin/env python3
"""Construye el escudo y el icono de ÉbanoTraining.

Piezas (Lichess, licencias libres y compatibles con AGPL-3):
  - Caballo: «cburnett» — Colin M.L. Burnett, GPLv2+
  - Rey:     «celtic»   — Maurizio Monge, MIT

Uso: python3 construir-logo.py   (descarga las piezas en ./piezas la primera vez)

Genera:
  logo-ebonotraining.svg  escudo vectorial con el texto trazado
  logo-{1024,512,192}.png escudo sobre fondo transparente
  logo-fondo-blanco.png   escudo con fondo blanco (para imprimir)
  icono-{1024,512,192}.png  icono de app (fondo oscuro, piezas blancas)
  icono-claro-512.png       icono de app (fondo blanco, piezas negras)
"""
import re
import subprocess
import urllib.request
from pathlib import Path

BASE = Path(__file__).parent
CACHE = BASE / "piezas"
URL = "https://raw.githubusercontent.com/lichess-org/lila/master/public/piece"

CZ, CY = 512.0, 548.0
BAR_Y = 702.0
GAP = 6.0
ALTO_N, ALTO_K = 212.0, 252.0

# cajas medidas con `inkscape --query-all` sobre los SVG originales
N_BOX = (5.25, 6.25, 38.7793, 39.75)                 # cburnett/bN
K_BOX = (112.791, 46.0, 826.12, 847.64)              # celtic/bK (id="main")


def descargar(conjunto, pieza):
    destino = CACHE / conjunto / f"{pieza}.svg"
    if not destino.exists():
        destino.parent.mkdir(parents=True, exist_ok=True)
        urllib.request.urlretrieve(f"{URL}/{conjunto}/{pieza}.svg", destino)
    return destino.read_text()


def d_cburnett(txt):
    """Cuerpo y cabeza del caballo (sin los detalles blancos)."""
    ds = []
    for tag in re.findall(r"<path[^>]*>", txt)[:2]:
        d = re.search(r'\sd="([^"]+)"', tag)
        if d:
            ds.append(d.group(1))
    return " ".join(ds)


def d_por_id(txt, ident):
    tag = re.search(rf'<path[^>]*\sid="{ident}"[^>]*>', txt).group(0)
    return re.search(r'\sd="([^"]+)"', tag).group(1)


def grupo(d, box, alto, tx, ty, color="#000000", trazo=1.4):
    escala = alto / (box[3] - box[1])
    ancho = (box[2] - box[0]) * escala
    return (f'<g transform="translate({tx:.2f} {ty:.2f}) scale({escala:.4f}) '
            f'translate({-box[0]:.2f} {-box[3]:.2f})" fill="{color}" fill-rule="nonzero" '
            f'stroke="{color}" stroke-width="{trazo}" stroke-linejoin="round">'
            f'<path d="{d}"/></g>'), ancho


N_D = d_cburnett(descargar("cburnett", "bN"))
K_D = d_por_id(descargar("celtic", "bK"), "main")

# ---------------------------------------------------------------- escudo
s_n = ALTO_N / (N_BOX[3] - N_BOX[1])
s_k = ALTO_K / (K_BOX[3] - K_BOX[1])
w_n = (N_BOX[2] - N_BOX[0]) * s_n
w_k = (K_BOX[2] - K_BOX[0]) * s_k
x_n = CZ - (w_n + GAP + w_k) / 2
x_k = x_n + w_n + GAP
pieza_n = grupo(N_D, N_BOX, ALTO_N, x_n, BAR_Y)[0]
pieza_k = grupo(K_D, K_BOX, ALTO_K, x_k, BAR_Y)[0]

ESCUDO = f'''<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink"
     width="1024" height="1024" viewBox="0 0 1024 1024">
  <defs>
    <path id="arcTop" d="M 190 548 A 322 322 0 0 1 834 548" fill="none"/>
    <path id="arcBottom" d="M 144 548 A 368 368 0 0 0 880 548" fill="none"/>
    <g id="star5"><path d="M 0 -56 L 13.2 -18.1 L 53.3 -17.3 L 21.4 6.9 L 33 45.3 L 0 22.8 L -33 45.3 L -21.4 6.9 L -53.3 -17.3 L -13.2 -18.1 Z"/></g>
    <g id="spark4"><path d="M 0 -16 C 1.3 -5.3 5.3 -1.3 16 0 C 5.3 1.3 1.3 5.3 0 16 C -1.3 5.3 -5.3 1.3 -16 0 C -5.3 -1.3 -1.3 -5.3 0 -16 Z"/></g>
  </defs>

  <g fill="#000000" font-family="DejaVu Sans" font-weight="bold">
    <use xlink:href="#star5" x="436" y="92"/>
    <use xlink:href="#star5" x="588" y="92"/>
    <circle cx="512" cy="548" r="404" fill="none" stroke="#000000" stroke-width="15"/>
    <circle cx="512" cy="548" r="386" fill="none" stroke="#000000" stroke-width="7"/>
    <circle cx="512" cy="548" r="288" fill="none" stroke="#000000" stroke-width="7"/>
    <use xlink:href="#spark4" x="180" y="548"/>
    <use xlink:href="#spark4" x="844" y="548"/>

    <text font-size="56" letter-spacing="19" text-anchor="middle">
      <textPath xlink:href="#arcTop" startOffset="50%">ÉBANOTRAINING</textPath>
    </text>
    <text font-size="36" letter-spacing="12" text-anchor="middle">
      <textPath xlink:href="#arcBottom" startOffset="50%">CLUB AJEDREZ ÉBANO</textPath>
    </text>

    {pieza_n}
    {pieza_k}
    <line x1="{x_n - 10:.1f}" y1="{BAR_Y + 2:.0f}" x2="{x_k + w_k + 10:.1f}" y2="{BAR_Y + 2:.0f}"
          stroke="#000000" stroke-width="9"/>
  </g>
</svg>
'''

(BASE / "logo-texto.svg").write_text(ESCUDO)
subprocess.run(["inkscape", str(BASE / "logo-texto.svg"), "--export-plain-svg",
                "--export-text-to-path", f"--export-filename={BASE / 'logo-ebonotraining.svg'}"],
               check=True, capture_output=True)

# ---------------------------------------------------------------- icono
# Un solo caballo: se lee a 48 px mucho mejor que dos piezas.
LADO = 512.0
H_ICONO = 296.0
icono = f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">
  <rect width="512" height="512" fill="#101014"/>
  {grupo(N_D, N_BOX, H_ICONO, LADO / 2 - H_ICONO / 2 + 12, LADO / 2 + H_ICONO / 2, "#ffffff")[0]}
</svg>
'''
icono_claro = icono.replace('fill="#101014"', 'fill="#ffffff"').replace('"#ffffff"', '"#000000"')
(BASE / "icono-texto.svg").write_text(icono)
(BASE / "icono-claro-texto.svg").write_text(icono_claro)

# ---------------------------------------------------------------- salidas
def raster(svg, salida, px, fondo=None):
    tmp = svg
    if fondo:
        tmp = BASE / f"_tmp_{salida.stem}.svg"
        t = svg.read_text().replace("</svg>", f'<rect width="100%" height="100%" fill="{fondo}"/></svg>')
        t = t.replace('width="1024" height="1024"', 'width="1024" height="1024"')
        tmp.write_text(t)
    subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), str(tmp), "-o", str(salida)], check=True)
    if fondo:
        tmp.unlink()


escudo_svg = BASE / "logo-ebonotraining.svg"
for px in (1024, 512, 192):
    raster(escudo_svg, BASE / f"logo-{px}.png", px)
raster(escudo_svg, BASE / "logo-fondo-blanco.png", 1024, "#ffffff")

icono_svg = BASE / "icono-texto.svg"
for px in (1024, 512, 192):
    raster(icono_svg, BASE / f"icono-{px}.png", px)
raster(BASE / "icono-claro-texto.svg", BASE / "icono-claro-512.png", 512)

print(f"escudo: caballo {w_n:.0f}px, rey {w_k:.0f}px, de {x_n:.0f} a {x_k + w_k:.0f}")
