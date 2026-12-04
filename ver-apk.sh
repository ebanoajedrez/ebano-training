#!/usr/bin/env bash
# Abre ÉbanoTraining en el emulador del PC (con ventana, para poder tocar la app).
set -e
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_AVD_HOME="$HOME/.android/avd"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
DIR="$(cd "$(dirname "$0")" && pwd)"
# el emulador es x86_64: se prefiere ese APK
APK="$(ls -t "$DIR"/apk/*x86_64*.apk 2>/dev/null | head -1)"
[ -n "$APK" ] || APK="$(ls -t "$DIR"/apk/EbanoTraining-*.apk 2>/dev/null | head -1)"

if ! adb devices 2>/dev/null | grep -q "emulator-.*device"; then
  echo "Arrancando el emulador…"
  # setsid + nohup: el emulador sigue vivo aunque se cierre esta terminal
  setsid nohup "$ANDROID_HOME/emulator/emulator" -avd prueba -no-boot-anim -no-audio \
      -gpu swiftshader_indirect -no-snapshot > /tmp/ebonotraining-emulador.log 2>&1 &
  disown 2>/dev/null || true
fi

adb wait-for-device
echo "Esperando a que arranque Android…"
for _ in $(seq 1 120); do
  if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
  sleep 2
done

echo "Instalando la app…"
adb install -r "$APK" >/dev/null
adb shell am start -n es.ebano.training/.MainActivity >/dev/null
echo "APP_LISTA"
