#!/usr/bin/env bash
# 与 build.ps1 等价的 bash 版构建。
# 本机 PowerShell 5.1 不支持 build.ps1 里的 -Encoding utf8NoBOM（需要 PowerShell 7+）。
# 用法：bash build-bash.sh [Minecraft 实例路径]
set -euo pipefail
MC="${1:-D:/GAME/Minecraft 1.21.1/.minecraft}"
JDK="${JDK:-C:/Program Files/Java/jdk-21}"
PROJ="$(cd "$(dirname "$0")" && pwd)"
VERSION="$(sed -n 's/^version = "\(.*\)"$/\1/p' "$PROJ/src/main/resources/META-INF/neoforge.mods.toml" | head -1)"
JARNAME="copper_iron_alloy-${VERSION}+mc1.21.1.jar"

cd "$PROJ"
rm -rf build/classes-build && mkdir -p build/classes-build build/buildtools

# 与 build.ps1 相同的 classpath：实例 libraries + 版本 jar
{
  find "$MC/libraries" -name '*.jar'
  echo "$MC/versions/1.21.1-NeoForge_21.1.250/1.21.1-NeoForge_21.1.250.jar"
} > build/jars.txt
CP=$(paste -sd';' build/jars.txt)

# 编译访问辅助（NeoForge 在运行期放宽了原版访问标志，编译期用这个补上同样的视图）
"$JDK/bin/javac.exe" -proc:none -cp "$CP" -d build/buildtools tools/CompileAccess.java
printf -- '-cp "build/buildtools;%s"\nCompileAccess\n"%s"\nbuild/compile-access.jar\n' "$CP" "$CP" > build/access.args
"$JDK/bin/java.exe" @build/access.args

printf -- '-cp "build/compile-access.jar;%s"\n-d "build/classes-build"\n--release 21\n-proc:none\n-encoding UTF-8\n' "$CP" > build/javac.args
find src/main/java -name '*.java' > build/sources.args
"$JDK/bin/javac.exe" @build/javac.args @build/sources.args

cp -r src/main/resources/. build/classes-build/
rm -f "build/$JARNAME"
"$JDK/bin/jar.exe" --create --file "build/$JARNAME" -C build/classes-build .
ls -la "build/$JARNAME"
