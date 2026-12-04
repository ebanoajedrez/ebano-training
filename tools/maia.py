#!/usr/bin/env python3
"""Maia-3 en Python: referencia para portar el codificador a Kotlin.

- Construye la entrada exacta del ONNX: `tokens [1,64,96]` (8 posiciones x 12 rasgos),
  `self_elo` y `oppo_elo` int32.
- Filtra las jugadas ilegales y elige jugada por la política (temperatura / argmax).
- Sirve para comprobar que el modelo responde con jugadas de ajedrez sensatas.

Uso:
    python3 maia.py --modelo modelos/maia3_5m.onnx --elo 1500 --partida 40
"""
import argparse
import time

import chess
import numpy as np
import onnxruntime as ort

PIECE_MAP = {chess.PAWN: 1, chess.KNIGHT: 2, chess.BISHOP: 3, chess.ROOK: 4, chess.QUEEN: 5, chess.KING: 6}
HISTORIAL = 8


def todos_los_movimientos():
    movs = []
    for a in range(64):
        for b in range(64):
            movs.append(chess.square_name(a) + chess.square_name(b))
    for f1 in "abcdefgh":
        for f2 in "abcdefgh":
            for p in "qrbn":
                movs.append(f"{f1}7{f2}8{p}")
    return movs


MOVIMIENTOS = todos_los_movimientos()
INDICE = {m: i for i, m in enumerate(MOVIMIENTOS)}


def espejo_casilla(c):
    return c[0] + str(9 - int(c[1]))


def espejo_movimiento(uci):
    return espejo_casilla(uci[:2]) + espejo_casilla(uci[2:4]) + uci[4:]


def tokens_de(board):
    """(64,12) one-hot; si mueven negras se voltea el tablero (las negras siempre abajo)."""
    b = board.mirror() if board.turn == chess.BLACK else board
    t = np.zeros((64, 12), dtype=np.float32)
    for sq in chess.SQUARES:
        p = b.piece_at(sq)
        if p:
            k = PIECE_MAP[p.piece_type] + (6 if p.color == chess.BLACK else 0) - 1
            t[sq][k] = 1.0
    return t


class Maia:
    def __init__(self, ruta, elo=1500, elo_rival=None, temperatura=1.0, top_p=0.9):
        self.ses = ort.InferenceSession(ruta, providers=["CPUExecutionProvider"])
        self.elo = elo
        self.elo_rival = elo if elo_rival is None else elo_rival
        self.temperatura = temperatura
        self.top_p = top_p
        self.ultimo_ms = 0.0

    def entrada(self, board):
        t = tokens_de(board)
        tokens = np.stack([t] * HISTORIAL, axis=1).reshape(1, 64, HISTORIAL * 12)
        return {
            "tokens": tokens.astype(np.float32),
            "self_elo": np.array([self.elo], dtype=np.int32),
            "oppo_elo": np.array([self.elo_rival], dtype=np.int32),
        }

    def politica(self, board):
        salida = self.ses.run(["logits_move", "logits_value"], self.entrada(board))
        logits = salida[0][0]
        valor = salida[1][0]
        return logits, valor

    def elegir(self, board):
        t0 = time.perf_counter()
        logits, valor = self.politica(board)
        self.ultimo_ms = (time.perf_counter() - t0) * 1000

        legales, indices = [], []
        for mov in board.legal_moves:
            uci = mov.uci() if board.turn == chess.WHITE else espejo_movimiento(mov.uci())
            if uci in INDICE:
                legales.append(mov)
                indices.append(INDICE[uci])
        if not legales:
            return None

        z = logits[indices]
        z = z - z.max()
        p = np.exp(z)
        p /= p.sum()
        if self.temperatura <= 0.01:
            mejor = int(np.argmax(p))
            return legales[mejor], p[mejor], valor
        if self.top_p < 1.0:
            orden = np.argsort(-p)
            acumulado, corte = 0.0, len(orden)
            for i, k in enumerate(orden):
                acumulado += p[k]
                if acumulado >= self.top_p:
                    corte = i + 1
                    break
            permitidos = np.zeros_like(p)
            permitidos[orden[:corte]] = p[orden[:corte]]
            p = permitidos / permitidos.sum()
        return legales[int(np.random.choice(len(legales), p=p))], None, valor


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--modelo", default="modelos/maia3_5m.onnx")
    ap.add_argument("--elo", type=int, default=1500)
    ap.add_argument("--elo-rival", type=int, default=None)
    ap.add_argument("--temperatura", type=float, default=1.0)
    ap.add_argument("--top-p", type=float, default=0.9)
    ap.add_argument("--partida", type=int, default=30, help="jugadas a jugar en una partida de prueba")
    ap.add_argument("--fen", default=None)
    args = ap.parse_args()

    maia = Maia(args.modelo, args.elo, args.elo_rival, args.temperatura, args.top_p)
    board = chess.Board(args.fen) if args.fen else chess.Board()

    print(f"Maia {args.elo} jugando contra sí misma {args.partida} jugadas")
    tiempos = []
    for i in range(args.partida):
        if board.is_game_over():
            print("fin:", board.result(), board.outcome())
            break
        jugada, _, valor = maia.elegir(board)
        if jugada is None:
            print("sin jugada legal codificada")
            break
        san = board.san(jugada)
        tiempos.append(maia.ultimo_ms)
        board.push(jugada)
        print(f"{board.fullmove_number if board.turn == chess.WHITE else board.fullmove_number - 1}."
              f"{'' if board.turn == chess.WHITE else '..'} {san:6s} "
              f"{maia.ultimo_ms:6.1f} ms  W/D/L={valor[2]:.2f}/{valor[1]:.2f}/{valor[0]:.2f}")

    if tiempos:
        print(f"\nmedia {np.mean(tiempos):.1f} ms · máx {np.max(tiempos):.1f} ms · "
              f"min {np.min(tiempos):.1f} ms · {len(tiempos)} jugadas")


if __name__ == "__main__":
    main()
