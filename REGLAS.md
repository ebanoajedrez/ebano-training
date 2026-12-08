# Reglas del proyecto — para quien toque el repositorio

Este es el documento que se pidió como `AGENTS.md`: el sistema no me dejó crear ese nombre (fichero
protegido), así que va aquí. Si quieres que se llame `AGENTS.md`, renómbralo tú o dímelo y lo hago con
tu permiso.

ÉbanoTraining es una app de ajedrez **offline** del Club de Ajedrez Ébano, hecha por una persona que
**no programa** y que decide leyendo resultados, no código.

## Idioma

- Todo en **castellano**: interfaz, comentarios, documentación, mensajes de commit y notas de release.
- En pantalla, figuras de ajedrez y tildes normales; nada de jerga técnica.

## Cómo se trabaja

1. **Primero se comprueba, luego se toca.** Ante un informe de fallos ajeno: verificar cada punto
   contra el código y contra los datos, y dar veredicto con prueba antes de cambiar nada.
2. **El alcance lo fija el dueño.** Si se pide un análisis, no se arregla nada «de paso».
3. **Cada arreglo, con su prueba.** Un test JUnit en `app-android/app/src/test/` o un script en
   `tools/` que falle con el código viejo. Si un test daba por bueno el fallo, se corrige el test.
4. **Se prueba en el emulador con capturas** (AVD `prueba`), no solo compilando.
5. **Nada de datos inventados.** Si algo no se ha podido probar, se dice.

## Arquitectura (no romper esto)

- **Sin internet tras la primera descarga**; sin permisos, sin telemetría, sin cuentas.
- Los ficheros grandes (Maia `.onnx`, red `.nnue`, `biblioteca.db`) están en el release **`datos-v1`**
  del repositorio; no van en el APK ni se sirven desde Drive.
- `Descargas.kt` es la única puerta de descarga: espacio libre, `.part` con Range y SHA-256 antes de
  renombrar.
- Los PGN del club se publican en `catalogo-club/aprende/`; `tools/actualizar_catalogo.py` genera el
  `catalogo.json`.
- APK **por arquitecturas** (`arm64-v8a` y `x86_64`).

## Reglas del juego (producto)

- **EBANELO**: empieza en 1000 o en el Elo FIDE del perfil; rangos Canterano → Tercera → Segunda →
  Primera → Preferente → Maestro Ébano.
- Puntos: ejercicio +2 (+1 con pista), tope 25/día con análisis; partida +4 (+5 contra 1800+), tope
  50/día; finales ×1,5. Fallar resta 2 y **no** cuenta como ejercicio hecho. Pasar con «Siguiente» un
  ejercicio sin resolver **no** suma.
- **Solo se analiza al alumno**: las jugadas de Maia, Stockfish o el rival no llevan nota ni marca.
- Sin publicidad, sin compras, sin ranking online.

## Compilar y publicar

```
export JAVA_HOME=$HOME/.local/opt/jdk-17.0.21.1+2
export ANDROID_HOME=$HOME/Android/Sdk
cd app-android && ./gradlew :app:assembleDebug && ./gradlew :app:testDebugUnitTest
```

Antes de publicar: subir `versionCode` y `versionName`, añadir la entrada en `CHANGELOG.md`, copiar los
APK a `apk/` y crear la release con `gh release create`. Licencia **AGPL-3.0**.

## Lo que no se hace

- Nada con credenciales, tokens ni claves en el repositorio.
- No se cambian las URLs de datos a servicios con cuotas o que se puedan cerrar.
- No se borra historial ni se reescriben commits publicados.
