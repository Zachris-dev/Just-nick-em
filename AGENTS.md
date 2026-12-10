# Instructions for coding agents

Follow [CONTRIBUTING.md](CONTRIBUTING.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/TESTING.md](docs/TESTING.md).

- Never commit known failing code. Run the full staged pre-commit gate for local commits.
- For API-only work without local build access, use an isolated candidate branch. Never update main until both CI jobs pass on the exact candidate SHA and the diff is reviewed. Pending is not passing. Fix or discard failing candidates; revert a regression already accepted into main using the documented rollback workflow.
- Preserve the authoritative permanent payload marker, transaction verification and other architecture invariants. No second cargo ledger.
- Add meaningful regression tests; never weaken or bypass tests to make a build pass. Report live-game limitations honestly.
- Keep scope narrow and maintain comments explaining non-obvious engine integration decisions. Do not change versions for documentation-only changes unless requested.
