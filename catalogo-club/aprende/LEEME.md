# PGN del club para «Aprende»

Aquí van los estudios y partidas comentadas que el club quiera que aparezcan en la app sin publicar
una versión nueva. Un fichero `.pgn` = un pack; cada bloque `[Event "..."]` del fichero es un capítulo.

## Cómo añadir uno

1. Copia el `.pgn` en esta carpeta con un nombre sin espacios ni tildes, por ejemplo
   `torneo-navidad-ebano.pgn`.
2. Ejecuta `python tools/actualizar_catalogo.py` (o sube el fichero con `git push`: GitHub Actions lo
   regenera solo).
3. En la app: **Aprende → Buscar nuevos del club ↻**. Sale el pack y se descarga en un toque.

## Reglas

- Texto **en castellano** y comentarios con `{...}`, que son los que se leen en la app.
- Si corriges un PGN ya publicado, la versión sube sola y la app vuelve a ofrecerlo como actualización.
- La app se lo baja de `raw.githubusercontent.com`, así que no hace falta tocar el APK.
