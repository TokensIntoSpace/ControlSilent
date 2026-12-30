#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dest" \
    app/src/main/java/dev/mysoft/quiet/{Logic,Motion,Countdown,Release}.java tests/*.java
for suite in LogicTest CountdownTest ReleaseTest; do
    java -cp "$dest" "dev.mysoft.quiet.$suite"
done
