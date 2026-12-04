# Instalación

Hay dos caminos: instalar la app en un móvil (lo normal) o compilarla desde el código.

## 1. Instalar en el móvil

1. Entra en la sección **Releases** del repositorio y descarga `EbanoTraining-<versión>-arm64.apk`
   (es el de los móviles actuales; el `x86_64` es solo para emuladores).
2. Abre el archivo en el móvil. Android pedirá permiso para instalar apps de origen desconocido:
   concédelo solo para esa instalación y desactívalo después si quieres.
3. Abre **ÉbanoTraining**. La primera vez aparece una pantalla de preparación que descarga lo que
   necesita: Maia (88 MB), el motor de análisis (94 MB) y los ejercicios (49 MB).

Si no hay wifi, pulsa **«Seguir sin descargar»**: entrarás con los ejercicios que van dentro del APK
y podrás bajar el resto más tarde desde **Ajustes ⚙ → Descargar ahora**.

**Requisitos:** Android 7.0 (API 24) o superior, 64 bits (arm64) y unos 600 MB libres (300 de
descargas y el resto para trabajar).

**Si algo falla:**

| Síntoma | Qué hacer |
|---|---|
| «No se puede instalar» | el APK es de otra arquitectura: usa el `arm64` |
| La preparación se queda parada | revisa la conexión y vuelve a intentarlo desde Ajustes ⚙ |
| «Falta la red de Stockfish» al analizar | Ajustes ⚙ → Descargar ahora |
| «No hay modelo de Maia» al jugar | igual: Ajustes ⚙ → Descargar ahora |

## 2. Compilar desde el código

### Requisitos

- **JDK 17** (probado con Temurin 17.0.21).
- **Android SDK** con la plataforma 34 y las build-tools. Gradle 8.9 se descarga solo con el wrapper.
- **NDK 27.0.12077973** solo si quieres recompilar Stockfish (el binario ya está incluido).
- Para los generadores de ejercicios: Python 3.10+ con `python-chess`.

### Compilar

```bash
export JAVA_HOME=$HOME/.local/opt/jdk-17.0.21.1+2   # tu JDK 17
export ANDROID_HOME=$HOME/Android/Sdk
cd app-android
./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Sale un APK por arquitectura:

```
app/build/outputs/apk/debug/app-arm64-v8a-debug.apk   ← móviles
app/build/outputs/apk/debug/app-x86_64-debug.apk      ← emulador
```

O directamente `./build.sh`, que hace lo mismo y copia el resultado a `apk/`.

### Fallos típicos

| Error | Causa y arreglo |
|---|---|
| `JAVA_HOME is not set` | exporta el JDK 17 antes de compilar |
| `SDK location not found` | falta `app-android/local.properties` con `sdk.dir=/ruta/al/Sdk` |
| `Unresolved reference: R` | se ha tocado un layout: limpia con `./gradlew clean` |
| Al recompilar el motor: `make: *** [Makefile:1245: config-sanity] Error 1` | el target `build` intenta **ejecutar** el binario cruzado; usa `make all` y copia a mano |

### Recompilar Stockfish (opcional)

```bash
export PATH=$HOME/Android/Sdk/ndk/27.0.12077973/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH
cd stockfish/src
make -j$(nproc) all ARCH=armv8 COMP=ndk EXTRACXXFLAGS=-DNNUE_EMBEDDING_OFF
cp stockfish ../../app-android/app/src/main/jniLibs/arm64-v8a/libstockfish.so
llvm-strip --strip-all ../../app-android/app/src/main/jniLibs/arm64-v8a/libstockfish.so
```

Sale 1,4 MB. La red neuronal (94 MB) no va dentro: la app la descarga y se la pasa al motor por UCI.

### Emulador

```bash
emulator -avd prueba -no-window -no-audio -gpu swiftshader_indirect
adb install -r app/build/outputs/apk/debug/app-x86_64-debug.apk
adb shell am start -n es.ebano.training/.MainActivity
```

En el emulador Maia tarda unos 53 ms por jugada y el análisis de una partida de 38 jugadas unos 30 s
a profundidad 12. En un móvil real esos números cambian: no los he medido.

## 3. Regenerar los datos (opcional)

```bash
# ejercicios incluidos en el APK (mates, patrones, táctica)
python3 tools/generar-ejercicios.py

# biblioteca grande: 50 MiB de CSV → base SQLite
python3 tools/db_desde_csv.py biblioteca/lichess_pack_50mb.csv biblioteca/biblioteca.db

# finales de listudy
python3 tools/finales_listudy.py

# estudios en castellano de Lichess (necesita el navegador para listar los temas)
python3 tools/estudios.py && python3 tools/estudios_elegir.py --guardar
```
