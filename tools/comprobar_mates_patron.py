"""Comprueba fila por fila los temas de mates de patrón: la jugada previa es legal y la solución es mate."""
import sqlite3
import sys

import chess

con = sqlite3.connect("biblioteca/biblioteca.db")

temas = sys.argv[1:] or [
    "balestraMate", "anastasiaMate", "bodenMate", "vukovicMate",
    "dovetailMate", "arabianMate", "hookMate", "smotheredMate",
]

print(f"{'tema':16} {'filas':>6} {'ok':>6} {'previa mala':>12} {'no es mate':>11} {'ilegible':>9}")
for tema in temas:
    pat = "% " + tema + " %"
    filas = con.execute(
        "select fen_antes, previa, moves, id from puzzles where (' '||themes||' ') like ?",
        (pat,),
    ).fetchall()
    ok = mala = nomate = ilegible = 0
    ejemplo = None
    for fen_antes, previa, moves, pid in filas:
        try:
            b = chess.Board(fen_antes)
        except Exception:
            ilegible += 1
            continue
        try:
            b.push_uci(previa)
        except Exception:
            mala += 1
            continue
        # la solución: primera jugada del alumno; si es mate, la posición es un mate en 1
        primera = moves.split()[0]
        try:
            mov = b.parse_san(primera) if any(c.isalpha() for c in primera) else chess.Move.from_uci(primera)
            b.push(mov)
        except Exception:
            ilegible += 1
            continue
        if b.is_checkmate():
            ok += 1
        else:
            nomate += 1
            if ejemplo is None:
                ejemplo = (pid, fen_antes, previa, primera)
    print(f"{tema:16} {len(filas):6} {ok:6} {mala:12} {nomate:11} {ilegible:9}")
    if ejemplo:
        print("   ejemplo que no da mate:", ejemplo)
