#!/usr/bin/env bash
# Runs the core unit tests with only a JDK (no Gradle, no Android SDK).
# JUnit 4, Hamcrest and org.json are fetched once from Maven Central into .toolcache/.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CACHE="$ROOT/.toolcache/jars"
OUT="$ROOT/build/core-tests"
mkdir -p "$CACHE"
fetch() { # group/artifact/version/file
  local dest="$CACHE/$(basename "$1")"
  [ -s "$dest" ] || curl -fsSL "https://repo.maven.apache.org/maven2/$1" -o "$dest"
}
fetch junit/junit/4.13.2/junit-4.13.2.jar
fetch org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar
fetch org/json/json/20240303/json-20240303.jar
CP="$CACHE/junit-4.13.2.jar:$CACHE/hamcrest-core-1.3.jar:$CACHE/json-20240303.jar"
rm -rf "$OUT" && mkdir -p "$OUT/main" "$OUT/test"
javac --release 8 -Xlint:-options -nowarn -cp "$CACHE/json-20240303.jar" -d "$OUT/main" $(find "$ROOT/core/src/main/java" -name '*.java')
javac --release 8 -Xlint:-options -nowarn -cp "$OUT/main:$CP" -d "$OUT/test" $(find "$ROOT/core/src/test/java" -name '*.java')
TESTS=$(cd "$OUT/test" && find . -name '*Test.class' | sed 's|^\./||; s|\.class$||; s|/|.|g')
java -cp "$OUT/main:$OUT/test:$CP" org.junit.runner.JUnitCore $TESTS
