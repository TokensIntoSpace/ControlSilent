#!/usr/bin/env bash
# Linux, JDK 17+, Android SDK Platform 36 and Build Tools 35.0.0.
# ANDROID_HOME=/path/to/sdk bash scripts/build.sh
set -euo pipefail
cd "$(dirname "$0")/.."
platform="${ANDROID_JAR:-${ANDROID_HOME:-}/platforms/android-36/android.jar}"
tools="${BUILD_TOOLS:-${ANDROID_HOME:-}/build-tools/35.0.0}"
src=app/src/main
mkdir -p build
work=$(mktemp -d build/app-XXXXXXXX)
trap 'rm -rf "$work"' EXIT
mkdir "$work"/{gen,classes,dex}
read -r code version < release/version.txt
"$tools/aapt2" compile --dir "$src/res" -o "$work/res.zip"
sed 's/<manifest /<manifest package="dev.mysoft.quiet" /' "$src/AndroidManifest.xml" > "$work/AndroidManifest.xml"
"$tools/aapt2" link -I "$platform" -o "$work/bare.apk" --manifest "$work/AndroidManifest.xml" \
    --java "$work/gen" --min-sdk-version 31 --target-sdk-version 35 \
    --version-code "$code" --version-name "$version" "$work/res.zip"
mapfile -t sources < <(find "$work/gen" "$src/java" -name '*.java' | sort)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 \
    -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$work/classes" "${sources[@]}"
mapfile -t classes < <(find "$work/classes" -name '*.class' | sort)
"$tools/d8" --min-api 31 --lib "$platform" --output "$work/dex" "${classes[@]}"
zip -qj "$work/bare.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/bare.apk" "build/ControlSilent-$version-unsigned.apk"
