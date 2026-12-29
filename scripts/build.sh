#!/bin/sh
# Manual debug build: javac + d8 + aapt2 + apksigner (no Gradle daemon needed).
# Requires JDK 17 and Android SDK build-tools 34.0.0 + platform android-34.
# Env: ANDROID_HOME (or ANDROID_SDK_ROOT), JAVA_HOME optional if java on PATH.
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/workspace/tools/android-sdk}}"
BT="$SDK/build-tools/34.0.0"
if [ -z "${JAVA_HOME:-}" ] && [ -d "$HOME/workspace/tools/jdk17" ]; then
  JAVA_HOME="$HOME/workspace/tools/jdk17"
fi
if [ -n "${JAVA_HOME:-}" ]; then
  export JAVA_HOME
  PATH="$JAVA_HOME/bin:$PATH"
  export PATH
fi
JAVAC="$(command -v javac)"
KEYTOOL="$(command -v keytool)"
WORK="$ROOT/build/manual"
AAR="$ROOT/local-maven/io/github/shirabenetwork/kanade-android/0.4.0-beta/kanade-android-0.4.0-beta.aar"
KOTLIN_JAR="$ROOT/build/kotlin-stdlib.jar"
KOTLIN_SHA256="fb169596659a518357c4b2c16f43dc75ab1c4980565ed4b4a317a050e5e39006"
OUT="$ROOT/build/outputs/kanade-android-0.4.0-beta-exp1-arm64.apk"

sh "$ROOT/scripts/fetch-upstream.sh"

rm -rf "$WORK"
mkdir -p "$WORK/aar" "$WORK/classes" "$WORK/dex" "$WORK/gen" "$(dirname "$OUT")"
unzip -qo "$AAR" -d "$WORK/aar"
if [ ! -f "$KOTLIN_JAR" ]; then
  curl -fsSL -o "$KOTLIN_JAR" \
    https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.0.20/kotlin-stdlib-2.0.20.jar
fi
echo "$KOTLIN_SHA256  $KOTLIN_JAR" | sha256sum -c -

# Resources + manifest -> base apk + R.java
"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$WORK/res.zip"
"$BT/aapt2" link -o "$WORK/base.apk" -I "$SDK/platforms/android-34/android.jar" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  --java "$WORK/gen" --min-sdk-version 24 --target-sdk-version 34 \
  --version-code 1 --version-name 0.4.0-beta-exp1 "$WORK/res.zip"

# Compile app sources
find "$ROOT/app/src/main/java" "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
"$JAVAC" -encoding UTF-8 -source 17 -target 17 \
  -cp "$SDK/platforms/android-34/android.jar:$WORK/aar/classes.jar:$KOTLIN_JAR" \
  -d "$WORK/classes" @"$WORK/sources.txt"

# Dex app + library + kotlin stdlib
# shellcheck disable=SC2046
"$BT/d8" --lib "$SDK/platforms/android-34/android.jar" --min-api 24 \
  --output "$WORK/dex" \
  $(find "$WORK/classes" -name '*.class') "$WORK/aar/classes.jar" "$KOTLIN_JAR"

# Assemble: base resources + dex + assets + arm64 native libs (stored)
cp "$WORK/base.apk" "$WORK/unsigned.apk"
cd "$WORK"
zip -q unsigned.apk dex/classes.dex -j
mkdir -p pkg/assets pkg/lib/arm64-v8a
cp -r aar/assets/* pkg/assets/
cp aar/jni/arm64-v8a/*.so pkg/lib/arm64-v8a/
cd pkg && zip -q -0 -r ../unsigned.apk assets lib && cd ..

"$BT/zipalign" -f -p 4 unsigned.apk aligned.apk

# Debug keystore (generated locally / in CI, never committed)
KS="$ROOT/build/debug.keystore"
if [ ! -f "$KS" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT" aligned.apk
"$BT/apksigner" verify --verbose "$OUT" | head -5
"$BT/aapt2" dump badging "$OUT" | head -8
ls -lh "$OUT"
sha256sum "$OUT"
