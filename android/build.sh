#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
link_flags=()
case "${1:-debug}" in
    debug)
        link_flags+=(--debug-mode)
        dex_mode=--debug
        ;;
    release)
        dex_mode=--release
        ;;
    *)
        echo "Usage: $0 [debug|release]" >&2
        exit 2
        ;;
esac
tools="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}/build-tools/35.0.0"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
minimum="$ANDROID_HOME/platforms/android-26/android.jar"
mkdir -p build
work=$(mktemp -d "$PWD/build/tmp.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes"
compile() {
    java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 -d "$work/classes" "$@"
}
# Only the guarded content capture helper needs APIs above 26.
compile -bootclasspath "$platform" src/app/spgp/Privacy.java
compile -bootclasspath "$minimum:$tools/core-lambda-stubs.jar" -classpath "$work/classes" src/app/spgp/{MainActivity,Spgp}.java
"$tools/aapt2" compile --dir res -o "$work/resources.zip"
"$tools/aapt2" link "${link_flags[@]}" "$work/resources.zip" -I "$platform" --manifest AndroidManifest.xml -o "$work/base.apk"
"$tools/d8" "$dex_mode" --min-api 26 --lib "$platform" --output "$work" "$work"/classes/app/spgp/*.class
zip -qj "$work/base.apk" "$work/classes.dex"
"$tools/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"
if [[ "$dex_mode" == --release ]]; then
    mv "$work/aligned.apk" build/SPGP-unsigned.apk
    exit 0
fi
keytool -genkeypair -keystore "$work/debug.p12" -storetype PKCS12 -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 365 -dname "CN=Android Debug,O=Android,C=US" -noprompt
"$tools/apksigner" sign --ks "$work/debug.p12" --ks-pass pass:android --v4-signing-enabled false --out build/SPGP.apk "$work/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs build/SPGP.apk
"$tools/aapt" dump badging build/SPGP.apk
sha256sum build/SPGP.apk
