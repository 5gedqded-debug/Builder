#!/bin/bash
# Проверка ядра игры вне Android: компиляция + прогон бота по всем 41 уровню (нужны kotlinc или kotlin-compiler-embeddable).
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
kotlinc core/src/*.kt core/test/*.kt -include-runtime -d "$OUT/check.jar"
java -jar "$OUT/check.jar"
