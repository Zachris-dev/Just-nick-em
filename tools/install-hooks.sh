#!/usr/bin/env bash
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
current="$(git config --local --get core.hooksPath || true)"
if [[ -n "$current" && "$current" != ".githooks" ]]; then
    echo "Existing core.hooksPath=$current; integrate .githooks/pre-commit manually rather than overwrite." >&2
    exit 1
fi
if [[ -z "$current" ]]; then
    old="$(git rev-parse --git-path hooks/pre-commit)"
    if [[ -f "$old" ]]; then
        echo "Existing pre-commit hook at $old; integrate manually rather than overwrite." >&2
        exit 1
    fi
fi
git config --local core.hooksPath .githooks
echo "Installed repository hooks. Set JNE_GAME_CORE and JNE_LUNALIB_JAR before committing."
