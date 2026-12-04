# Preguntas frecuentes

**¿Cuánto cuesta usar la app?**
Nada. No hay cuentas, ni suscripción, ni publicidad. Solo la primera descarga (~300 MB).

**¿Necesito internet?**
Solo la primera vez, para bajar Maia, el motor y los ejercicios. Después funciona entera sin conexión.
También hay un botón «buscar en FIDE» que consulta la ficha pública si tiene red; si no, se escriben
los Elo a mano.

**¿Manda mis partidas a algún sitio?**
No. Las partidas se guardan en el almacenamiento de la app. No hay analítica ni servidores propios.

**¿Por qué Maia y no Stockfish para jugar?**
Porque Stockfish te gana siempre y no enseña nada. Maia está entrenada con partidas humanas: comete
errores parecidos a los de un aficionado y su nivel se puede ajustar. Aun así se puede cambiar a
Stockfish con el botón **Oponente**.

**¿De dónde salen los 387.000 ejercicios?**
De la base pública de puzzles de Lichess, que es de dominio público (CC0). Se filtran por calidad y se
reparten por dificultad y por tema.

**¿Y los finales?**
De listudy.org. Se descargaron sus posiciones y se verificaron una a una con Stockfish: si el motor no
confirma que se gana o que son tablas, la posición se descarta.

**¿Y los estudios de «Aprende»?**
Son estudios públicos de Lichess, en castellano, elegidos por cantidad de texto y por porcentaje de
castellano. Van con el nombre de su autor y su enlace.

**¿Puedo meter mis propias clases?**
Sí: guarda el estudio como PGN y usa **Aprende → Añadir un PGN propio**. Sale como un pack más, con
todos sus capítulos.

**¿Funciona en mi móvil?**
Necesita Android 7 o superior y ser de 64 bits (casi todos desde 2016). Unos 600 MB libres.

**¿Y en una tablet?**
Sí, la misma APK `arm64`.

**¿Por qué no está en Google Play?**
Porque se reparte por APK en el club y no hace falta más. Si alguien quiere llevarla, es software
libre: se puede publicar (ver [ROADMAP.md](ROADMAP.md), punto 7).

**El análisis tarda mucho en mi móvil.**
Es lo esperado en un teléfono modesto: Stockfish va a profundidad 12. En el emulador una partida de 38
jugadas tarda unos 30 s.

**He visto un error en un ejercicio (dos soluciones, tema mal puesto).**
Los ejercicios son de Lichess y la app acepta solo la línea de Lichess. Abre un *issue* con el ID del
ejercicio (sale en la pantalla) y se puede filtrar.

**¿Puedo usarlo en mi club?**
Sí, con la licencia AGPL-3.0: úsalo, cópialo y modifícalo. Si publicas una versión modificada, tiene
que seguir siendo libre y con el código disponible.

**¿Puedo venderlo?**
Puedes cobrar por instalarlo o por soporte, pero el código y las modificaciones tienen que seguir
siendo libres (AGPL-3.0). No se puede hacer una versión cerrada.

**¿Habrá versión en inglés o para iPhone?**
No está previsto. Todo el proyecto está pensado en castellano y para Android.

**¿Cómo reporto un fallo?**
Abre un *issue* en el repositorio con: qué hacías, qué esperabas y qué pasó (y una captura si puedes).
Si es de un ejercicio, el número de ejercicio ayuda mucho.

**¿Quién lo mantiene?**
El club, con su monitor de ajedrez al frente. Es un proyecto pequeño: si quieres ayudar, mira
[CONTRIBUTING.md](CONTRIBUTING.md).
