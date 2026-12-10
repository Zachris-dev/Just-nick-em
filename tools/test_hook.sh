#!/usr/bin/env bash
# Exercise the real hook in a temporary Git repository with a fake build entrypoint.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/repo/tools" "$tmp/repo/.githooks" "$tmp/game core"
touch "$tmp/luna jar"
cp "$root/.githooks/pre-commit" "$tmp/repo/.githooks/pre-commit"
unset $(git rev-parse --local-env-vars)
cd "$tmp/repo"
git init -q
git config commit.gpgsign false
git config user.name "Hook Test"
git config user.email "hook@example.invalid"
git config core.hooksPath .githooks
export JNE_GAME_CORE="$tmp/game core"
export JNE_LUNALIB_JAR="$tmp/luna jar"
unset JNE_MARKET_CONDITIONS
cat > tools/build.py <<'PY'
import pathlib, sys
assert len(sys.argv)==5 and sys.argv[1]=='--game-core' and sys.argv[3]=='--lunalib-jar'
assert pathlib.Path(sys.argv[2]).is_dir() and pathlib.Path(sys.argv[4]).is_file()
assert pathlib.Path('probe').read_text() == 'pass\n'
PY
printf 'pass\n' > probe
git add .
printf 'unstaged failure\n' > probe
git commit -qm "Staged snapshot succeeds despite unstaged edits"
good="$(git rev-parse HEAD)"
git add probe
if git commit -qm "Must not commit failed build"; then
    echo "Hook accepted failing staged snapshot" >&2; exit 1
fi
[[ "$(git rev-parse HEAD)" == "$good" ]]
printf 'pass\n' > probe
git add probe
printf 'new\n' > another
git add another
if (unset JNE_LUNALIB_JAR; git commit -qm "Must not commit without inputs"); then
    echo "Hook accepted missing build inputs" >&2; exit 1
fi
[[ "$(git rev-parse HEAD)" == "$good" ]]
git commit -qm "Corrected snapshot passes"
echo "PASS: pre-commit checks staged content, blocks failures and missing inputs, permits corrected commit"
