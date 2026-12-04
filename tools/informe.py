#!/usr/bin/env python3
"""Informe «humano» de una partida de ajedrez.

Además de los números al estilo Lichess, cuenta en castellano llano qué se hizo bien y
dónde y por qué se falló. Sin IA generativa: motor + hechos medidos + plantillas.

Uso:
    python3 informe.py partida.pgn [-o informe.md] [--depth 12] [--jugador white|black]

Requiere python-chess y un binario de Stockfish.
"""
import argparse
import math
import re
import shutil
import sys
from dataclasses import dataclass, field
from datetime import date
from pathlib import Path

import chess
import chess.engine
import chess.pgn

MOTOR_POR_DEFECTO = "/home/jfebles/Documentos/Planilla2PGN/engines/stockfish/stockfish"

# Las jugadas del informe, con los símbolos de las piezas (el PGN exportado sigue en letras).
SIMBOLOS = {"K": "♔", "Q": "♕", "R": "♖", "B": "♗", "N": "♘"}


def con_simbolos(texto: str) -> str:
    """Nf3 -> ♘f3, Bb5+ -> ♗b5+, e8=Q -> e8=♕."""
    patron = r"\b([KQRBN])((?:[a-h]|[1-8])?x?[a-h][1-8](?:=[QRBN])?[+#]?)\b"
    return re.sub(patron, lambda m: SIMBOLOS[m.group(1)] + m.group(2), texto)
VALOR = {chess.PAWN: 1, chess.KNIGHT: 3, chess.BISHOP: 3, chess.ROOK: 5, chess.QUEEN: 9, chess.KING: 0}
NOMBRE_PIEZA = {
    chess.PAWN: "peón", chess.KNIGHT: "caballo", chess.BISHOP: "alfil",
    chess.ROOK: "torre", chess.QUEEN: "dama", chess.KING: "rey",
}
FEMENINO = {"torre", "dama"}


# --------------------------------------------------------------------------- utilidades
def ganancia(cp: int) -> float:
    """Probabilidad de ganar (0-100) a partir de centipeones, como Lichess."""
    cp = max(min(cp, 1000), -1000)
    return 50 + 50 * (2 / (1 + math.exp(-0.00368208 * cp)) - 1)


def precision(pierde: float) -> float:
    a = 103.1668 * math.exp(-0.04354 * max(pierde, 0)) - 3.1669
    return max(0.0, min(100.0, a))


def plural(n: int, singular: str, plur: str | None = None) -> str:
    return f"{n} {singular if n == 1 else (plur or singular + 's')}"


def material(tablero: chess.Board, color: chess.Color) -> int:
    return sum(VALOR[p.piece_type] for p in tablero.piece_map().values() if p.color == color)


def piezas(tablero: chess.Board) -> int:
    return len(tablero.piece_map())


def fase(tablero: chess.Board) -> str:
    if tablero.ply() < 24:
        return "apertura"
    if piezas(tablero) <= 12 or (tablero.queens == 0 and piezas(tablero) <= 16):
        return "final"
    return "medio juego"


def cargar_aperturas():
    """Nombres de apertura de Lichess (CC0), en tools/aperturas/*.tsv."""
    indice = {}
    for letra in "abcde":
        ruta = Path(__file__).parent / "aperturas" / f"{letra}.tsv"
        if not ruta.exists():
            continue
        with ruta.open(encoding="utf-8") as f:
            next(f, None)
            for linea in f:
                partes = linea.rstrip("\n").split("\t")
                if len(partes) >= 3:
                    indice[partes[2]] = (partes[0], partes[1])
    return indice


def apertura_de(partida: chess.pgn.Game, indice) -> tuple[str | None, str | None, int]:
    """Devuelve (ECO, nombre, jugadas de teoría)."""
    if not indice:
        return None, None, 0
    tablero = partida.board()
    sangria, nombre, plies = None, None, 0
    for i, nodo in enumerate(partida.mainline(), start=1):
        tablero.push(nodo.move)
        texto = tablero.variation_san(partida.mainline()[:0].moves and []) if False else None
        # construimos el PGN de la línea hasta aquí con la API de python-chess
        linea = chess.pgn.Game()
        tablero2 = chess.Board()
        for n2 in list(partida.mainline())[:i]:
            tablero2.push(n2.move)
        linea.setup(tablero2)
        clave = linea.board().variation_san([]) if False else None
        pgn_linea = _pgn_linea(partida, i)
        if pgn_linea in indice:
            eco, nom = indice[pgn_linea]
            sangria, nombre, plies = eco, nom, i
    return sangria, nombre, plies


def _pgn_linea(partida: chess.pgn.Game, plies: int) -> str:
    tablero = partida.board()
    salida = []
    for i, nodo in enumerate(partida.mainline(), start=1):
        if i > plies:
            break
        if tablero.turn == chess.WHITE:
            salida.append(f"{tablero.fullmove_number}.")
        salida.append(tablero.san(nodo.move))
        tablero.push(nodo.move)
    return " ".join(salida)


# --------------------------------------------------------------------------- análisis
@dataclass
class Jugada:
    numero: int
    color: chess.Color
    san: str
    tablero: chess.Board
    fase: str
    cp_antes: int
    cp_despues: int
    gan_antes: float
    gan_despues: float
    mejor: str | None
    segunda: str | None
    cp_mejor: int
    cp_segunda: int | None
    respuesta: str | None
    pierde_gan: float
    precision: float
    clasificacion: str
    motivos: list[str] = field(default_factory=list)


def clasificar(pierde: float) -> str:
    if pierde < 2:
        return "buena"
    if pierde < 8:
        return "imprecisión"
    if pierde < 18:
        return "error"
    return "error grave"


def info_motor(motor, tablero, profundidad):
    infos = motor.analyse(tablero, chess.engine.Limit(depth=profundidad), multipv=2)
    if isinstance(infos, dict):
        infos = [infos]
    mejor = infos[0]
    cp_mejor = mejor["score"].pov(tablero.turn).score(mate_score=10000)
    san_mejor = tablero.san(mejor["pv"][0]) if mejor.get("pv") else None
    cp_segunda, san_segunda = None, None
    if len(infos) > 1 and infos[1].get("pv"):
        cp_segunda = infos[1]["score"].pov(tablero.turn).score(mate_score=10000)
        san_segunda = tablero.san(infos[1]["pv"][0])
    return cp_mejor, san_mejor, cp_segunda, san_segunda


def analizar(partida: chess.pgn.Game, motor, profundidad: int) -> list[Jugada]:
    tablero = partida.board()
    jugadas: list[Jugada] = []
    cache = {}
    for nodo in partida.mainline():
        antes = tablero.copy()
        if antes.fen() not in cache:
            cache[antes.fen()] = info_motor(motor, antes, profundidad)
        cp_mejor, san_mejor, cp_segunda, san_segunda = cache[antes.fen()]

        movida = nodo.move
        san = antes.san(movida)
        tablero.push(movida)
        despues = tablero.copy()

        if despues.fen() not in cache:
            cache[despues.fen()] = info_motor(motor, despues, profundidad)
        cp_siguiente = cache[despues.fen()][0]

        gan_antes = ganancia(cp_mejor)
        gan_despues = ganancia(-cp_siguiente)
        pierde = max(0.0, gan_antes - gan_despues)

        j = Jugada(
            numero=antes.fullmove_number, color=antes.turn, san=san, tablero=antes,
            fase=fase(antes), cp_antes=cp_mejor, cp_despues=-cp_siguiente,
            gan_antes=gan_antes, gan_despues=gan_despues,
            mejor=san_mejor, segunda=san_segunda, cp_mejor=cp_mejor, cp_segunda=cp_segunda,
            respuesta=cache[despues.fen()][1],
            pierde_gan=pierde, precision=precision(pierde), clasificacion=clasificar(pierde),
        )
        j.motivos = motivos(j, despues, movida)
        jugadas.append(j)
    return jugadas


def motivos(j: Jugada, despues: chess.Board, movida) -> list[str]:
    """Explica, en castellano llano, qué había detrás del error."""
    m: list[str] = []
    if j.clasificacion in ("buena", "imprecisión"):
        return m

    if j.respuesta:
        try:
            r = despues.parse_san(j.respuesta)
            if despues.is_capture(r):
                victima = despues.piece_at(r.to_square)
                if victima is not None:
                    nombre = NOMBRE_PIEZA[victima.piece_type]
                    puntos = VALOR[victima.piece_type]
                    if r.to_square == movida.to_square:
                        m.append(f"la pieza que acabas de mover se quedó sin defensa: "
                                 f"{j.respuesta} la captura ({plural(puntos, 'punto')} de material)")
                    else:
                        m.append(f"había un {nombre} de más en {chess.square_name(r.to_square)}: "
                                 f"{j.respuesta} se lo llevaba")
        except ValueError:
            pass

    if j.cp_despues <= -9000:
        m.append("la posición entraba en mate forzado")

    rey = despues.king(j.color)
    if despues.ply() < 40 and rey is not None and chess.square_file(rey) in (3, 4) \
            and not despues.has_castling_rights(j.color):
        m.append("el rey estaba en el centro y sin enrocar, con el centro abierto")

    for casilla, pieza in despues.piece_map().items():
        if pieza.color != j.color or pieza.piece_type == chess.KING:
            continue
        if casilla == movida.to_square:
            continue                      # la pieza que acabas de mover ya se explica arriba
        if despues.is_attacked_by(not j.color, casilla) and not despues.is_attacked_by(j.color, casilla):
            nombre = NOMBRE_PIEZA[pieza.piece_type]
            adjetivo = "atacada" if nombre in FEMENINO else "atacado"
            m.append(f"tu {nombre} de {chess.square_name(casilla)} se quedó {adjetivo} y sin defensa")
            break
    return m


# --------------------------------------------------------------------------- informe
def nombre_lado(cab, color):
    return cab.get("White" if color else "Black", "Blancas" if color else "Negras")


def informe(partida: chess.pgn.Game, jugadas: list[Jugada], jugador: chess.Color,
            aperturas=None) -> str:
    cab = partida.headers
    res = cab.get("Result", "*")
    lados = {True: nombre_lado(cab, True), False: nombre_lado(cab, False)}
    rival = not jugador
    mias = [j for j in jugadas if j.color == jugador]
    suyas = [j for j in jugadas if j.color != jugador]
    pre = sum(j.precision for j in mias) / len(mias) if mias else 0
    pre_rival = sum(j.precision for j in suyas) / len(suyas) if suyas else 0
    errores = [j for j in mias if j.clasificacion in ("error", "error grave")]
    graves = [j for j in mias if j.clasificacion == "error grave"]
    errores_rival = [j for j in suyas if j.clasificacion in ("error", "error grave")]
    aciertos = [j for j in mias if j.clasificacion == "buena" and j.cp_segunda is not None
                and j.cp_mejor - j.cp_segunda >= 150 and abs(j.cp_antes) < 300]
    peores = [j for j in sorted(mias, key=lambda j: -j.pierde_gan) if j.pierde_gan >= 5][:3]

    por_fase: dict[str, dict[str, int]] = {}
    for j in mias:
        d = por_fase.setdefault(j.fase, {"n": 0, "errores": 0})
        d["n"] += 1
        if j.clasificacion in ("error", "error grave"):
            d["errores"] += 1

    eco, nombre_ap, plies_teoria = apertura_de(partida, aperturas or {})
    gano = (res == "1-0" and jugador == chess.WHITE) or (res == "0-1" and jugador == chess.BLACK)

    L: list[str] = []
    L.append(f"# Informe: {lados[True]} – {lados[False]}")
    L.append("")
    L.append(f"**{cab.get('Event','Partida')}** · {cab.get('Site','')} · {cab.get('Date','')} · "
             f"ronda {cab.get('Round','-')}  ")
    L.append(f"**Resultado:** {res}")
    if nombre_ap:
        cierre = f" (teoría hasta la jugada {plies_teoria // 2 + 1})" if plies_teoria > 6 else ""
        L.append(f"**Apertura:** {nombre_ap} `{eco}`{cierre}")
    L.append("")

    # ---------------------------------------------------------------- resumen
    L.append("## Cómo fue, en una frase")
    L.append("")
    L.append(frase_resumen(mias, graves, gano, pre, pre_rival))
    L.append("")

    # ---------------------------------------------------------------- números
    L.append("## Los números")
    L.append("")
    L.append(f"| | Jugadas | Precisión | Errores | Graves |")
    L.append("|---|---|---|---|---|")
    L.append(f"| {lados[jugador]} (tú) | {len(mias)} | {pre:.0f} % | {len(errores)} | {len(graves)} |")
    L.append(f"| {lados[rival]} | {len(suyas)} | {pre_rival:.0f} % | {len(errores_rival)} | "
             f"{sum(1 for j in suyas if j.clasificacion == 'error grave')} |")
    L.append("")
    L.append("*Precisión con la fórmula de Lichess, para que los números te suenen.*")
    L.append("")

    # ---------------------------------------------------------------- momentos
    L.append("## Los momentos que más costaron")
    L.append("")
    if not peores:
        L.append("Ninguno: no hay una jugada que se pueda señalar como el error de la partida. "
                 "Lo que hubo fueron detalles sueltos.")
        L.append("")
    for j in peores:
        L.append(f"### {j.numero}{'.' if j.color else '...'} {j.san} · {j.clasificacion}")
        L.append("")
        L.append(f"La probabilidad de ganar cayó {j.pierde_gan:.0f} puntos "
                 f"(de {j.gan_antes:.0f} % a {j.gan_despues:.0f} %).")
        if j.mejor and j.mejor != j.san:
            extra = explicar_mejor(j)
            L.append(f"Lo que pedía la posición era **{j.mejor}**{extra}.")
        for m in j.motivos:
            L.append(f"- {m[0].upper() + m[1:]}.")
        L.append(f"- Quedó en {formatear_eval(j.cp_despues)} para ti ({j.fase}).")
        L.append("")

    # ---------------------------------------------------------------- rival
    if errores_rival:
        L.append("## Dónde falló el rival (y si lo aprovechaste)")
        L.append("")
        aprovechados = 0
        for j in sorted(errores_rival, key=lambda j: -j.pierde_gan)[:3]:
            idx = jugadas.index(j)
            siguiente = jugadas[idx + 1] if idx + 1 < len(jugadas) else None
            premio = (siguiente is not None and siguiente.color == jugador
                      and siguiente.san == siguiente.mejor)
            if premio:
                aprovechados += 1
            L.append(f"- **{j.numero}{'.' if j.color else '...'} {j.san}** ({j.clasificacion}): "
                     f"le bajó {j.pierde_gan:.0f} puntos. "
                     + ("Jugaste la mejor respuesta justo después." if premio
                        else "No lo aprovechaste del todo."))
        L.append("")
        L.append(f"*Errores del rival: {len(errores_rival)} · aprovechados {aprovechados} de los "
                 f"{min(len(errores_rival), 3)} más caros.*")
        L.append("")

    # ---------------------------------------------------------------- aciertos
    L.append("## Lo que hiciste bien")
    L.append("")
    if aciertos:
        for j in aciertos[:3]:
            L.append(f"- **{j.numero}{'.' if j.color else '...'} {j.san}**: la mejor jugada en una "
                     "posición donde prácticamente solo había una buena.")
    buenas = [j for j in mias if j.clasificacion == "buena"]
    if buenas:
        L.append(f"- {plural(len(buenas), 'jugada correcta', 'jugadas correctas')} de {len(mias)}: la base está.")
    if any(j.fase == "final" for j in mias) and not any(
            j.fase == "final" and j.clasificacion in ("error", "error grave") for j in mias):
        L.append("- El final, limpio: ahí se nota el trabajo de técnica.")
    if not aciertos and not buenas:
        L.append("- Poco que destacar esta vez; el material para trabajar está en el plan de abajo.")
    L.append("")

    # ---------------------------------------------------------------- patrón
    L.append("## Tu patrón de error")
    L.append("")
    L.append(patron(errores, por_fase))
    L.append("")

    # ---------------------------------------------------------------- plan
    L.append("## Plan para la próxima semana")
    L.append("")
    for t in plan(errores, por_fase):
        L.append(f"- {t}")
    L.append("")

    # ---------------------------------------------------------------- cierre
    L.append("---")
    L.append("")
    L.append(f"*Informe generado el {date.today().strftime('%d/%m/%Y')} con Stockfish, la misma "
             "fórmula de precisión que Lichess y plantillas propias. Nada ha salido de este dispositivo.*")
    return "\n".join(L)


def explicar_mejor(j: Jugada) -> str:
    """Un porqué breve de la jugada que recomendaba el motor."""
    if not j.mejor:
        return ""
    try:
        mov = j.tablero.parse_san(j.mejor)
    except ValueError:
        return ""
    if j.tablero.is_capture(mov):
        victima = j.tablero.piece_at(mov.to_square)
        if victima is not None:
            return f", que ganaba {NOMBRE_PIEZA[victima.piece_type]}"
    if j.tablero.gives_check(mov):
        return ", que daba jaque y ganaba tiempo"
    if j.tablero.is_castling(mov):
        return ", que ponía el rey a salvo"
    if j.cp_segunda is not None and j.cp_mejor - j.cp_segunda >= 120:
        return ", la única que mantenía la ventaja"
    return ""


def formatear_eval(cp: int) -> str:
    if cp >= 9000:
        return "mate a favor"
    if cp <= -9000:
        return "mate en contra"
    return f"{'+' if cp > 0 else ''}{cp / 100:.1f}"


def frase_resumen(mias, graves, gano, pre, pre_rival) -> str:
    if not mias:
        return "No hay jugadas de ese color en la partida."
    principio = [j for j in mias if j.numero <= 10 and j.clasificacion in ("error", "error grave")]
    if graves:
        cuando = graves[0].numero
        texto = (f"El partido se decidió en la jugada {cuando}: un error grave cambió el signo. "
                 f"Precisión {pre:.0f} % frente a {pre_rival:.0f} % del rival.")
    elif gano:
        texto = (f"Partida controlada: {pre:.0f} % de precisión y ningún error grave. "
                 "Ganaste sin sustos.")
    elif pre >= pre_rival:
        texto = (f"Jugaste mejor de lo que dice el resultado ({pre:.0f} % frente a {pre_rival:.0f} %), "
                 "pero se escapó por detalles.")
    else:
        texto = (f"Partida igualada que se escapó: {pre:.0f} % de precisión y "
                 f"{plural(len([j for j in mias if j.clasificacion in ('error', 'error grave')]), 'error', 'errores')} "
                 "en los momentos que no admitían uno.")
    if principio:
        texto += (f" Ojo: en la apertura ya hubo {plural(len(principio), 'fallo')}; "
                  "esa parte hay que repasarla.")
    return texto


def patron(errores, por_fase) -> str:
    if not errores:
        return ("No hay errores que analizar. El patrón, esta vez, es la ausencia de patrón: "
                "repite lo que has hecho aquí.")
    fase_peor = max(por_fase.items(), key=lambda kv: kv[1]["errores"] / max(kv[1]["n"], 1))[0]
    reparto = ", ".join(f"{k} {v['errores']}/{v['n']}" for k, v in por_fase.items())
    texto = (f"{plural(len(errores), 'error', 'errores')} repartidos así: {reparto}. "
             f"El peso se concentra en **{fase_peor}**.")
    graves = [j for j in errores if j.clasificacion == "error grave"]
    if len(graves) >= 2 and max(j.numero for j in graves) - min(j.numero for j in graves) < 12:
        texto += (" Además, los errores graves llegan en racimo, en pocas jugadas seguidas: "
                  "eso es cansancio o falta de una comprobación antes de mover.")
    conteo = {}
    for j in errores:
        for m in j.motivos:
            if "captura" in m or "gratis" in m or "sin defensa" in m:
                conteo["piezas sin defender"] = conteo.get("piezas sin defender", 0) + 1
            elif "mate" in m:
                conteo["mates permitidos"] = conteo.get("mates permitidos", 0) + 1
            elif "rey" in m:
                conteo["rey sin asegurar"] = conteo.get("rey sin asegurar", 0) + 1
    if conteo:
        top = max(conteo.items(), key=lambda kv: kv[1])
        texto += f" El motivo que más se repite: **{top[0]}** ({plural(top[1], 'vez', 'veces')})."
    return texto


def plan(errores, por_fase) -> list[str]:
    tareas = []
    motivos = " ".join(m for j in errores for m in j.motivos)
    if "sin defensa" in motivos or "gratis" in motivos:
        tareas.append("**Antes de mover, cuenta las piezas colgadas**: 10 ejercicios de «pieza "
                      "colgada» y «captura gratis» (temas `hangingPiece`, `captureTheDefender`).")
    if "mate" in motivos:
        tareas.append("**Mates en 2**: series cortas a diario; es el mate que más se escapa a "
                      "nivel de club (tema `mateIn2`).")
    if any(j.fase == "final" for j in errores):
        tareas.append("**Finales básicos**: rey y peón, Lucena y Philidor. Dos finales jugados "
                      "contra el motor por sesión, no solo mirados.")
    if any(j.fase == "apertura" for j in errores):
        tareas.append("**Repasar la salida**: fija la línea de tu repertorio y juega cinco partidas "
                      "seguidas con ella hasta que salga sin pensar.")
    fase_peor = max(por_fase.items(), key=lambda kv: kv[1]["errores"])[0] if por_fase else "medio juego"
    tareas.append(f"**Partidas lentas en {fase_peor}**: 15+10 contra Maia en tu nivel, una al día, "
                  "y revisar solo las jugadas marcadas.")
    if len(tareas) < 3:
        tareas.append("**La comprobación de diez segundos** antes de cada jugada: ¿me dan jaque?, "
                      "¿hay capturas?, ¿qué amenaza el rival? Es la rutina que más errores evita "
                      "a nivel de club y no cuesta estudiar nada.")
    return tareas[:4]


# --------------------------------------------------------------------------- main
def main():
    ap = argparse.ArgumentParser(description="Informe humano de una partida.")
    ap.add_argument("pgn")
    ap.add_argument("-o", "--salida")
    ap.add_argument("--depth", type=int, default=12)
    ap.add_argument("--jugador", choices=["white", "black"], default=None)
    ap.add_argument("--motor", default=MOTOR_POR_DEFECTO)
    args = ap.parse_args()

    ruta = shutil.which(args.motor) or args.motor
    with open(args.pgn, encoding="utf-8") as f:
        partida = chess.pgn.read_game(f)
    if partida is None:
        sys.exit("No he podido leer el PGN")
    jugador = chess.WHITE if (args.jugador or "white") == "white" else chess.BLACK

    motor = chess.engine.SimpleEngine.popen_uci(ruta)
    try:
        motor.configure({"Threads": 2, "Hash": 128})
        jugadas = analizar(partida, motor, args.depth)
    finally:
        motor.quit()

    texto = con_simbolos(informe(partida, jugadas, jugador, cargar_aperturas()))
    if args.salida:
        Path(args.salida).write_text(texto, encoding="utf-8")
        print(f"Informe escrito en {args.salida}")
    else:
        print(texto)


if __name__ == "__main__":
    main()
