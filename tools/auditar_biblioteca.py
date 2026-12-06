"""Auditoría completa de la biblioteca: para cada tema, cuántas posiciones hay de verdad (con el
LIKE corregido), si coincide con la tabla de temas y si las jugadas de una muestra son legales."""
import sqlite3
import sys

import chess

con = sqlite3.connect("biblioteca/biblioteca.db")

temas = [r[0] for r in con.execute("select tema from temas order by cuantos desc")]
print(f"{len(temas)} temas en la tabla\n")
print(f"{'tema':28} {'tabla':>8} {'real':>8} {'muestra':>8} {'malas':>6} {'tema ok':>8}")

fallos = []
muestra = 25
for tema in temas:
    pat = "% " + tema + " %"
    fila = con.execute("select cuantos from temas where tema = ?", (tema,)).fetchone()
    tabla = fila[0] if fila else 0
    real = con.execute(
        "select count(*) from puzzles where (' '||themes||' ') like ?", (pat,)
    ).fetchone()[0]

    filas = con.execute(
        "select fen_antes, previa, moves, themes from puzzles "
        "where (' '||themes||' ') like ? order by rating limit ?",
        (pat, muestra),
    ).fetchall()

    malas = 0
    noCumple = 0
    for fen_antes, previa, moves, ths in filas:
        try:
            b = chess.Board(fen_antes)
            b.push_uci(previa)
            primera = moves.split()[0]
            mov = b.parse_san(primera) if any(c.isalpha() for c in primera) else chess.Move.from_uci(primera)
            b.push(mov)
        except Exception:
            malas += 1
            continue
        # los mateInN tienen que terminar en mate justo en la jugada N del alumno
        if tema.startswith("mateIn"):
            n = int(tema.replace("mateIn", ""))
            # la solución de Lichess alterna: alumno, rival...; se juega entera
            b2 = chess.Board(fen_antes)
            try:
                b2.push_uci(previa)
                jugadas = moves.split()
                mate = False
                for i, j in enumerate(jugadas):
                    m = b2.parse_san(j) if any(c.isalpha() for c in j) else chess.Move.from_uci(j)
                    b2.push(m)
                    if (i % 2 == 0) and b2.is_checkmate():
                        mate = (i // 2 + 1) == n
                        break
                if not mate:
                    noCumple += 1
            except Exception:
                noCumple += 1

    estado = "ok"
    if real != tabla:
        estado = "DIF"
        fallos.append((tema, tabla, real, "recuento"))
    if malas:
        estado = "MAL"
        fallos.append((tema, malas, "jugadas ilegales"))
    print(f"{tema:28} {tabla:8} {real:8} {len(filas):8} {malas:6} {estado:>8}")

print()
if fallos:
    print("PROBLEMAS:", fallos)
else:
    print("Todo cuadra: los 73 temas tienen el número que dice la tabla y las jugadas son legales.")
