#!/usr/bin/env bash
# Requires an installed kotlinc; does not need Android SDK, Gradle or internet.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
kotlinc "$ROOT"/core/model/src/main/kotlin/org/wifibridge/model/*.kt \
  "$ROOT"/core/transport/src/main/kotlin/org/wifibridge/transport/*.kt \
  "$ROOT"/scripts/SmokeMain.kt -include-runtime -d "$TMP/smoke.jar"
java -jar "$TMP/smoke.jar"
