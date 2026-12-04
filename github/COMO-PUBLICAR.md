# Cómo publicar esto en GitHub (para quien no ha usado git)

Esta guía es interna del proyecto: no hace falta que quien visite el repositorio la lea.

## Antes de nada

- Cuenta en GitHub (gratis): <https://github.com/signup>.
- El repositorio **público**, sin README inicial (si lo crea GitHub, luego choca al subir el nuestro).
- Nombre: **`ebano-training`** (minúsculas, con guion: GitHub no admite espacios).

## Lo más rápido: subirlo desde aquí

El proyecto ya es un repositorio git con el primer commit hecho. Con un *token* de GitHub (no la
contraseña):

1. En GitHub: **Settings → Developer settings → Personal access tokens → Tokens (classic) → Generate
   new token**, marca `repo` y copia el token (solo se ve una vez).
2. En el ordenador, dentro de la carpeta del proyecto:

```bash
git remote add origin https://github.com/TU-USUARIO/ebano-training.git
git push -u origin main
```

Cuando pida contraseña, se pega **el token**, no la contraseña de GitHub.

## Subirlo sin usar la terminal (arrastrando archivos)

1. **New repository** → nombre `ebano-training` → *Public* → **Create repository** sin marcar «Add a
   README».
2. **Add file → Upload files**.
3. Arrastra **el contenido** de la carpeta (no la carpeta en sí): `README.md`, `LICENSE`,
   `CONTRIBUTING.md`, `INSTALACION.md`, `MANUAL-DE-USO.md`, `COMO-FUNCIONA.md`, `LIMITACIONES.md`,
   `ROADMAP.md`, `CREDITOS.md`, `PREGUNTAS-FRECUENTES.md`, `.gitignore`, `app-android/`, `tools/`,
   `capturas/`, `documentos/`, y los logos.
4. GitHub corta a **100 archivos por tanda**: si se queja, sube por carpetas
   (`app-android/app/src/main/java/es/ebano/training/` primero, luego el resto).
5. Revisa la portada: tiene que verse el escudo, la captura y la tabla de «Hecho con». En la columna
   derecha debe poner **AGPL-3.0 license**.

## Los APK: en «Releases», no en el repositorio

Los APK no se suben al código (están en `.gitignore`). Para que la gente los descargue:

1. **Releases → Draft a new release**.
2. *Tag*: `v0.26.1` (y *Target*: `main`).
3. Título: `ÉbanoTraining 0.26.1`.
4. Descripción: qué cambia (dos o tres líneas).
5. Adjunta `EbanoTraining-0.26.1-arm64.apk` y `-x86_64.apk`.
6. **Publish release**.

El enlace que hay que repartir es el de la *release*, no el del repositorio.

## Comprobaciones después de publicar

- Abrir la portada en una ventana de incógnito: las imágenes de `capturas/` cargan.
- Que la licencia aparece detectada (columna derecha: «AGPL-3.0 license»).
- Que no se ha subido nada gordo: el repositorio debe pesar unos 15-20 MB (capturas y `jniLibs`).
  Si pesa más, hay un `.db`, un `.onnx` o un `build/` colado.
- Que los enlaces de los documentos funcionan (GitHub distingue mayúsculas y acentos).

## Cosas que nunca se suben

- `modelos/` (`.onnx`, `.nnue`): cientos de MB.
- `biblioteca/*.db` y `biblioteca/*.csv`: 122 MB y 50 MB.
- `apk/`: va en *Releases*.
- `app-android/nativo/`: el código de Stockfish y sus binarios intermedios.
- `app-android/local.properties`: tiene la ruta del SDK de tu ordenador.
