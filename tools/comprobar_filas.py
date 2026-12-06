import sqlite3

con = sqlite3.connect("biblioteca/biblioteca.db")
temas = ["balestraMate", "anastasiaMate", "bodenMate", "vukovicMate", "dovetailMate", "arabianMate"]
print(f"{'tema':16} {'total':>6} {'con fen_antes':>14} {'con previa':>11} {'sin previa':>11}")
for t in temas:
    pat = "% " + t + " %"
    sql = "select fen_antes, previa, moves from puzzles where (' '||themes||' ') like ?"
    filas = con.execute(sql, (pat,)).fetchall()
    con_fen = sum(1 for f, p, m in filas if f)
    con_previa = sum(1 for f, p, m in filas if p)
    sin_previa = sum(1 for f, p, m in filas if not p or str(p).strip() in ("", "none", "None"))
    print(f"{t:16} {len(filas):6} {con_fen:14} {con_previa:11} {sin_previa:11}")

print()
print("ejemplo de fila:")
fila = con.execute(
    "select fen, fen_antes, previa, moves from puzzles where (' '||themes||' ') like ? limit 1",
    ("% anastasiaMate %",),
).fetchone()
print(fila)
