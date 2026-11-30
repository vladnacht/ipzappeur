#!/usr/bin/env bash
# Creates the release signing key, once, and the keystore.properties file the build reads.
# Run it yourself in a terminal: the password is typed here and nowhere else.
# Neither the key nor keystore.properties ever goes into the repository.
set -euo pipefail
cd "$(dirname "$0")/.."

KEYSTORE="${1:-$HOME/ipzappeur-release.jks}"
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
KEYTOOL="$JAVA_HOME/bin/keytool"

if [ ! -x "$KEYTOOL" ]; then
  echo "keytool introuvable. Installez le JDK 17 (brew install openjdk@17) ou définissez JAVA_HOME." >&2
  exit 1
fi
if [ -e "$KEYSTORE" ] || [ -e keystore.properties ]; then
  echo "Une clé existe déjà ($KEYSTORE ou keystore.properties). Rien n'est modifié." >&2
  echo "Ne la remplacez jamais après une première publication : les mises à jour ne s'installeraient plus." >&2
  exit 1
fi

read -r -s -p "Choisissez un mot de passe pour la clé (6 caractères minimum) : " PASS; echo
read -r -s -p "Retapez-le : " PASS2; echo
if [ "$PASS" != "$PASS2" ]; then echo "Les deux saisies diffèrent." >&2; exit 1; fi
if [ "${#PASS}" -lt 6 ]; then echo "Mot de passe trop court." >&2; exit 1; fi

# Passed through the environment so the password never shows in the process list.
IPZ_KEY_PASS="$PASS" "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -alias ipzappeur \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=IPZappeur" \
  -storepass:env IPZ_KEY_PASS -keypass:env IPZ_KEY_PASS

umask 177
ESCAPED=${PASS//\\/\\\\}
cat > keystore.properties <<PROPS
storeFile=$KEYSTORE
storePassword=$ESCAPED
keyAlias=ipzappeur
keyPassword=$ESCAPED
PROPS

echo
echo "Clé créée : $KEYSTORE"
echo "Réglages de signature : keystore.properties (ignoré par git)"
echo "Sauvegardez ce fichier .jks et son mot de passe en lieu sûr : sans eux, plus aucune mise à jour possible."
echo "Ensuite : bash tools/build-apk.sh"
