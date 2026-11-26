#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/com/stilltune/tuner/{PitchDetector,Tuning}.java tests/PitchDetectorTest.java
java -cp "$out" PitchDetectorTest
