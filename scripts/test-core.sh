#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -z "${JAVA_HOME:-}" ]] && ! command -v javac >/dev/null 2>&1; then
    for candidate in /workspace/toolchains/jdk-25*; do
        if [[ -x "$candidate/bin/javac" ]]; then export JAVA_HOME="$candidate"; break; fi
    done
fi
mkdir -p build/core-test
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -d build/core-test src/main/java/dev/yksir/bingomanhunt/core/*.java src/test/java/dev/yksir/bingomanhunt/core/ManhuntMatchTest.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -ea -cp build/core-test dev.yksir.bingomanhunt.core.ManhuntMatchTest
