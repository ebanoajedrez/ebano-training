import sqlite3

con = sqlite3.connect("biblioteca/biblioteca.db")
temas = ["balestraMate", "anastasiaMate", "bodenMate", "vukovicMate", "dovetailMate",
         "smotheredMate", "arabianMate", "hookMate", "mateIn1", "fork"]

print(f"{'tema':16} {'LIKE viejo':>10} {'LIKE nuevo':>10} {'tabla temas':>12}")
for t in temas:
    patron = "% " + t + " %"
    viejo = con.execute(
        "select count(*) from puzzles where themes like ?", (patron,)
    ).fetchone()[0]
    nuevo = con.execute(
        "select count(*) from puzzles where (' ' || themes || ' ') like ?", (patron,)
    ).fetchone()[0]
    fila = con.execute("select cuantos from temas where tema = ?", (t,)).fetchone()
    total = fila[0] if fila else 0
    print(f"{t:16} {viejo:10} {nuevo:10} {total:12}")
