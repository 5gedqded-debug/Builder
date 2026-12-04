#!/bin/bash
# Проверка ядра вне Android: компиляция + бот по всем 35 реальным уровням PC-версии.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
kotlinc core/src/*.kt core/test/*.kt -include-runtime -d "$OUT/check.jar"
java -jar "$OUT/check.jar"
