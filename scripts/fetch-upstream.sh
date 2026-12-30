#!/bin/sh
# Fetch the upstream Kanade Android package (local Maven repo zip) from the
# ShirabeNetwork/Kanade 0.4.2-beta Release and verify its SHA256.
# Binaries are not stored in this repository; they are fetched at build time.
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ZIP="$ROOT/kanade-maven-0.4.2-beta.zip"
URL="https://github.com/ShirabeNetwork/Kanade/releases/download/v0.4.2-beta/kanade-maven-0.4.2-beta.zip"
SHA256="22519ce2822ec4d24613bd703af6017c6513a6297fa927d999a38615727cb536"
AAR="$ROOT/local-maven/io/github/shirabenetwork/kanade-android/0.4.2-beta/kanade-android-0.4.2-beta.aar"

if [ -f "$AAR" ]; then
  echo "upstream package already present"
  exit 0
fi
if [ ! -f "$ZIP" ]; then
  curl -fsSL -o "$ZIP" "$URL"
fi
echo "$SHA256  $ZIP" | sha256sum -c -
mkdir -p "$ROOT/local-maven"
unzip -qo "$ZIP" -d "$ROOT/local-maven"
# The zip may nest a top-level directory; normalize if needed.
if [ ! -f "$AAR" ]; then
  FOUND="$(find "$ROOT/local-maven" -name 'kanade-android-0.4.2-beta.aar' | head -1)"
  if [ -n "$FOUND" ]; then
    SRC_DIR="$(dirname "$(dirname "$(dirname "$(dirname "$(dirname "$FOUND")")")")")"
    cp -r "$SRC_DIR"/. "$ROOT/local-maven/"
  fi
fi
[ -f "$AAR" ] || { echo "AAR not found after unzip" >&2; exit 1; }
echo "upstream package ready: $AAR"
