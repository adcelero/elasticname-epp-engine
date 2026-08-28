#!/bin/bash
# ==============================================================================
# ADCELERO 2.0 - MASTER MULTI-MODULE BUILD SCRIPT FOR SCALA & PLAY FRAMEWORK
# ==============================================================================

set -e # Exit immediately on any error

BASE_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
SBT_JAR="$BASE_DIR/sbt-launch.jar"
SBT_URL="https://repo.scala-sbt.org/scalasbt/maven-releases/org/scala-sbt/sbt-launch/1.3.13/sbt-launch.jar"
LOCAL_JDK="$BASE_DIR/jdk11"

# Automatically use local JDK 11 if we downloaded it
if [ -d "$LOCAL_JDK/Contents/Home" ]; then
    export JAVA_HOME="$LOCAL_JDK/Contents/Home"
    export PATH="$JAVA_HOME/bin:$PATH"
    echo "[Build Engine] Używam pobranego lokalnie JDK 11 z: $JAVA_HOME"
fi

echo "[Build Engine] 1. Weryfikacja środowiska Java..."
java -version || { echo "[Build Error] Brak środowiska Java (Wymagane OpenJDK 8 lub 11 dla Scala 2.12)!"; exit 1; }

echo "[Build Engine] 2. Przygotowywanie sbt-launch.jar..."
if [ ! -f "$SBT_JAR" ]; then
    if command -v curl &> /dev/null; then
        curl -sL "$SBT_URL" -o "$SBT_JAR"
    elif command -v wget &> /dev/null; then
        wget -q "$SBT_URL" -O "$SBT_JAR"
    else
        echo "[Build Error] Brak curl/wget do pobrania sbt-launch.jar!"
        exit 1
    fi
fi

run_sbt() {
    java -Xms512M -Xmx1536M -Xss2M -jar "$SBT_JAR" "$@"
}

echo "[Build Engine] 3. Krok 1/3: Budowanie, testowanie i publikacja modułu Protocol..."
cd "$BASE_DIR/Protocol"
run_sbt clean compile test publishLocal

echo "[Build Engine] 4. Krok 2/3: Budowanie, testowanie i publikacja modułu DialectPL..."
cd "$BASE_DIR/DialectPL"
run_sbt clean compile test publishLocal

echo "[Build Engine] 5. Krok 3/3: Kompilacja, testowanie i przygotowanie paczki stage dla elasticnameengine..."
cd "$BASE_DIR/elasticnameengine"
run_sbt clean compile test stage

if [ -d "$BASE_DIR/elasticnameengine/target/universal/stage" ]; then
    echo "[Build Engine] SUKCES! Katalog stage został poprawnie wygenerowany:"
    ls -la "$BASE_DIR/elasticnameengine/target/universal/stage"
else
    echo "[Build Error] KRYTYCZNY BŁĄD: Nie znaleziono katalogu stage po kompilacji!"
    exit 1
fi
