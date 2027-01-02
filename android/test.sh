#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
classes=$(mktemp -d ./test.XXXXXXXX)
trap 'rm -rf "$classes"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$classes" src/app/spgp/Spgp.java test/Check.java
node test/compare.mjs "$classes"
