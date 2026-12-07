"""Crea un PGN de ejemplo del club, con dos capítulos comentados, para probar el catálogo."""
import chess.pgn
import io

def capitulo(evento, titulo, fen, jugadas, comentarios):
    juego = chess.pgn.Game()
    juego.headers["Event"] = evento
    juego.headers["Site"] = "Club de Ajedrez Ébano"
    juego.headers["Date"] = "2026.12.07"
    juego.headers["White"] = "Estudio del club"
    juego.headers["Black"] = "-"
    juego.headers["Result"] = "*"
    juego.setup(chess.Board(fen))
    nodo = juego
    for i, (san, comentario) in enumerate(zip(jugadas, comentarios)):
        nodo = nodo.add_variation(nodo.board().parse_san(san))
        if comentario:
            nodo.comment = comentario
    return juego

juego1 = capitulo(
    "Mates básicos del club",
    "Mate con torre",
    "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1",
    ["Rd8#"],
    ["La torre entra en la última fila y el rey negro no tiene escapatoria: "
     "los peones de f7, g7 y h7 le cierran la puerta. Este es el mate de torre más sencillo."],
)

juego2 = capitulo(
    "Mates básicos del club",
    "Mate con dama",
    "6k1/5ppp/8/8/8/8/5PPP/3Q2K1 w - - 0 1",
    ["Qd8#"],
    ["La dama hace lo mismo que la torre, pero desde más lejos: controla toda la octava fila "
     "y el rey queda sin casillas. Fíjate en que los peones propios son los que le quitan "
     "la fuga al rey."],
)

salida = io.StringIO()
print(juego1, file=salida, end="\n\n")
print(juego2, file=salida, end="\n\n")
open("catalogo-club/aprende/mates-basicos-ebano.pgn", "w", encoding="utf-8").write(salida.getvalue())
print(salida.getvalue()[:400])
