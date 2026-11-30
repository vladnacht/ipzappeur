#!/usr/bin/env bash
# Builds the release APK into build-out/ and says which key signed it.
# With keystore.properties at the project root the APK is the official one; without it,
# it is signed with the debug key and only good for trying the app out.
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
if [ ! -x "$JAVA_HOME/bin/java" ]; then
  echo "JDK 17 introuvable. Installez-le (brew install openjdk@17) ou définissez JAVA_HOME." >&2
  exit 1
fi

./gradlew testDebugUnitTest assembleRelease

VERSION=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts | head -1)
mkdir -p build-out
if [ -f keystore.properties ]; then
  OUT="build-out/IPZappeur-$VERSION.apk"
else
  OUT="build-out/IPZappeur-$VERSION-essai.apk"
fi
cp app/build/outputs/apk/release/app-release.apk "$OUT"

SDK=$(sed -n 's/^sdk.dir=//p' local.properties 2>/dev/null || true)
SDK="${SDK:-${ANDROID_HOME:-}}"
APKSIGNER=$(ls "$SDK"/build-tools/*/apksigner 2>/dev/null | sort | tail -1 || true)
echo
echo "APK : $OUT ($(du -h "$OUT" | cut -f1 | tr -d ' '))"
if [ -n "$APKSIGNER" ]; then
  "$APKSIGNER" verify --print-certs "$OUT" | sed -n 's/^Signer #1 certificate DN: /Signé par : /p'
fi
if [ ! -f keystore.properties ]; then
  echo "Attention : APK d'essai, signé avec la clé de debug. Pour l'APK officiel, lancez d'abord tools/make-keystore.sh."
fi
