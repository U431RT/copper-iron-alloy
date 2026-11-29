#!/usr/bin/env bash
# Builds copper_iron_alloy for Minecraft 1.21.1 / NeoForge 21.1.250 and installs it.
set -euo pipefail

JDK="${JDK:-C:/Program Files/Java/jdk-21}"
MC="D:/GAME/Minecraft 1.21.1/.minecraft"
ROOT="$(cd "$(dirname "$0")" && pwd)"
VERSION="1.0.1+mc1.21.1"
JAR_NAME="copper_iron_alloy-${VERSION}.jar"

cd "$ROOT"
mkdir -p build

echo "==> collecting classpath"
(
  cd "/d/GAME/Minecraft 1.21.1/.minecraft"
  find libraries -name "*.jar" | sed 's#^#D:/GAME/Minecraft 1.21.1/.minecraft/#'
  echo "D:/GAME/Minecraft 1.21.1/.minecraft/versions/1.21.1-NeoForge_21.1.250/1.21.1-NeoForge_21.1.250.jar"
) > build/jars.txt

awk '{printf "%s;", $0}' build/jars.txt > build/cp.txt
printf -- '-cp "%s"\n-d build/classes\n--release 21\n-nowarn\n-proc:none\n-encoding UTF-8\n' "$(cat build/cp.txt)" > build/javac.args

echo "==> compiling"
rm -rf build/classes
mkdir -p build/classes
find src/main/java -name "*.java" > build/srcs.txt
"$JDK/bin/javac" @build/javac.args @build/srcs.txt

echo "==> packing resources"
cp -r src/main/resources/. build/classes/

echo "==> building jar"
rm -f "build/${JAR_NAME}"
"$JDK/bin/jar" cf "build/${JAR_NAME}" -C build/classes .

echo "==> installing"
mkdir -p "$MC/mods"
cp "build/${JAR_NAME}" "$MC/mods/${JAR_NAME}"
ls -la "$MC/mods/${JAR_NAME}"
echo "done"
