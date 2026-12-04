import sqlite3

import chess

con = sqlite3.connect("biblioteca/biblioteca.db")

for tema, esperado in [("mateIn1", 1), ("mateIn2", 2), ("mateIn3", 3), ("fork", 0), ("pin", 0)]:
    filas = con.execute(
        "select id, fen, fen_antes, previa, moves, themes from puzzles "
        "where themes like ? order by random() limit 300",
        (f"%{tema}%",),
    ).fetchall()
    malos_tema = 0
    malos_mate = 0
    longitudes = {}
    for ident, fen, antes, previa, moves, themes in filas:
        t = chess.Board(fen)
        sanes = moves.split()
        # ¿es jugable la línea guardada?
        ok = True
        for san in sanes:
            try:
                t.push(t.parse_san(san))
            except Exception:
                ok = False
                break
        if not ok:
            malos_tema += 1
            continue
        longitudes[len(sanes)] = longitudes.get(len(sanes), 0) + 1
        if tema.startswith("mateIn"):
            # ¿hay mate en N de verdad?
            b = chess.Board(fen)
            hay = False
            for m in b.legal_moves:
                b.push(m)
                if b.is_checkmate():
                    hay = True
                    b.pop()
                    break
                b.pop()
            if esperado == 1 and not hay:
                malos_mate += 1
            if esperado > 1:
                # para mate en N: la línea debe acabar en mate
                b2 = chess.Board(fen)
                for san in sanes:
                    b2.push(b2.parse_san(san))
                if not b2.is_checkmate():
                    malos_mate += 1
    print(f"{tema}: {len(filas)} miradas · línea ilegible {malos_tema} · no cumple el tema {malos_mate}")
    print("   longitudes de línea:", dict(sorted(longitudes.items())))
