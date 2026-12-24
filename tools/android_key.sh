#!/usr/bin/env bash
# The one key that signs every APK. Android only installs an update that is signed with the same key as the app before it.
#
#   tools/android_key.sh new <file>     makes a key and writes it as one line: password:keystore in base64
#   tools/android_key.sh whose <apk>    says with which key an APK is signed
#   source tools/android_key.sh         in CI: takes the line from ANDROID_SIGNING_KEY and gives it to Gradle
#
# The line belongs in the secret ANDROID_SIGNING_KEY on GitHub and in a safe place of your own. Never in this repository.

android_key_new() {
  set -euo pipefail
  [ ! -e "$1" ] || { echo "$1 is there already. A key that is in use cannot be replaced." >&2; exit 1; }
  local password
  folder=$(mktemp -d)
  trap 'rm -rf "$folder"' EXIT # not a local name, because the trap runs after the function
  password=$(openssl rand -hex 24)
  PASSWORD=$password keytool -genkeypair -keystore "$folder/key" -storetype PKCS12 -storepass:env PASSWORD -alias cadans -keyalg RSA -keysize 3072 -validity 18250 -dname "CN=Cadans" 2> /dev/null
  (umask 077 && printf '%s:%s\n' "$password" "$(base64 < "$folder/key" | tr -d '\n')" > "$1")
  echo "Made $1"
}

android_key_whose() {
  set -euo pipefail
  local signer
  signer=$(find "${ANDROID_HOME:?}/build-tools" -name apksigner | sort -V | tail -1)
  "$signer" verify --min-sdk-version 26 --print-certs "$1" | grep -E "certificate (DN|SHA-256 digest)" | sed -E 's/^.*certificate (DN|SHA)/Signed by \1/'
}

android_key_use() {
  # A phone or a browser may put a line break or a space at the end.
  local line
  line=$(printf '%s' "${ANDROID_SIGNING_KEY:-}" | tr -d '[:space:]')
  if [ -z "$line" ]; then
    echo "::warning title=No key of its own::The secret ANDROID_SIGNING_KEY is not set, so this APK does not install over the one before it. See docs/DEPLOYMENT.md."
    return 0
  fi
  export CADANS_KEYSTORE="${RUNNER_TEMP:?}/release.keystore"
  export CADANS_KEYSTORE_PASSWORD="${line%%:*}"
  echo "::add-mask::$CADANS_KEYSTORE_PASSWORD"
  if ! printf '%s' "${line#*:}" | base64 -d > "$CADANS_KEYSTORE" 2> /dev/null || ! keytool -list -keystore "$CADANS_KEYSTORE" -storepass:env CADANS_KEYSTORE_PASSWORD -alias cadans > /dev/null 2>&1; then
    echo "::error title=The key cannot be read::ANDROID_SIGNING_KEY has to be the whole line from the file that tools/android_key.sh made."
    return 1
  fi
}

case "${1:-}" in
  new) android_key_new "${2:?which file}" ;;
  whose) android_key_whose "${2:?which APK}" ;;
  *) android_key_use ;;
esac
