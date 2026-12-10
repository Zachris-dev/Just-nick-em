#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/test
javac --release 8 -d build/test src/main/java/justnickem/Policy.java src/test/java/justnickem/PolicyTest.java
java -cp build/test justnickem.PolicyTest
python3 tools/validate.py
python3 tools/test_packages.py
bash tools/test_hook.sh
