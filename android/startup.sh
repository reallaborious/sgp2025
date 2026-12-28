#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/jars
jars="$PWD/build/jars"
work=$(mktemp -d "$PWD/build/test.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
cp="$work:${ANDROID_HOME:?Set ANDROID_HOME}/platforms/android-35/android.jar"
while read -r checksum url; do
    name=${url##*/}
    dest="$jars/$name"
    if [[ ! -f "$dest" ]]; then
        echo "Fetching $name"
        curl -fsSL --connect-timeout 15 --speed-limit 1024 --speed-time 30 --max-time 180 --retry 2 "$url" -o "$work/download"
        mv "$work/download" "$dest"
    fi
    printf '%s  %s\n' "$checksum" "$dest" | sha256sum -c --status
    case "$name" in
        android-all-*) continue ;;
        *.aar) unzip -p "$dest" classes.jar > "$work/$name.jar"; dest="$work/$name.jar" ;;
    esac
    cp="$cp:$dest"
done < test/dependencies.sha256
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp "$cp" -d "$work" src/app/spgp/*.java test/StartupTest.java
java -Djava.io.tmpdir="$work" -Drobolectric.offline=true -Drobolectric.dependency.dir="$jars" -cp "$cp" org.junit.runner.JUnitCore app.spgp.StartupTest
