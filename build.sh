#!/bin/sh
# Usage: ./build.sh JDK21_BIN PAPER_LIBRARIES_DIR VANE_JARS_DIR
# On Linux and macOS run it with PATHSEP=: in front. The results are the plugin and the texture pack, in out/.
set -e
cd "$(dirname "$0")"
rm -rf out
mkdir -p out/classes
CP="$(find "$2" "$3" -name '*.jar' | tr '\n' "${PATHSEP:-;}")"
"$1/javac" -proc:none -encoding UTF-8 --release 21 -Xlint:all,-classfile,-path -cp "$CP" -d out/classes src/fenix/excalibur/*.java
cp resources/* out/classes/
"$1/jar" cf out/excalibur-fenix-1.2.0.jar -C out/classes . src
# A fixed date keeps the sha1 of the texture pack the same in every build.
"$1/jar" --create --no-manifest --date=2026-01-01T00:00:00Z --file out/excalibur-fenix-textures-1.0.0.zip -C resource-pack .
