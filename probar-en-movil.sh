#!/bin/bash
# Instala el APK arm64 en el móvil conectado por USB y comprueba lo básico.
set -e
APK="$(dirname "$0")/apk/EbanoTraining-0.9.0-arm64.apk"
export PATH=$HOME/Android/Sdk/platform-tools:$PATH
adb devices | sed -n '2p' | grep -q device || { echo "Conecta el móvil con depuración USB activada."; exit 1; }
echo "Móvil: $(adb shell getprop ro.product.model | tr -d '\r') · $(adb shell getprop ro.product.cpu.abi | tr -d '\r')"
adb install -r "$APK"
echo "Instalado. Ábrelo y pulsa «Jugar contra Maia»: debe ofrecer descargar el modelo."
adb shell am start -n es.ebano.training/.MainActivity >/dev/null
