import random
import sqlite3

import chess

con = sqlite3.connect("biblioteca/biblioteca.db")
print("filas:", con.execute("select count(*) from puzzles").fetchone()[0])
print("temas:", con.execute("select count(*) from temas").fetchone()[0])
print(con.execute("select tema, cuantos from temas order by cuantos desc limit 5").fetchall())

filas = con.execute(
    "select id, fen, fen_antes, previa, moves from puzzles order by random() limit 300"
).fetchall()
malas = 0
for ident, fen, antes, previa, moves in filas:
    t = chess.Board(fen)
    for san in moves.split():
        try:
            t.push(t.parse_san(san))
        except Exception:
            malas += 1
            print("MALA", ident, fen, moves)
            break
print("malas:", malas, "de", len(filas))

r = con.execute(
    "select id, fen_antes, previa, fen, moves, rating, themes from puzzles where id='PEpkB'"
).fetchone()
print(r)
con.execute("VACUUM")
con.close()
