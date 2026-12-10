# Contributing to Just Nick 'Em

Read [architecture](docs/ARCHITECTURE.md), [testing](docs/TESTING.md) and [branch protection](docs/BRANCH_PROTECTION.md) before modifying code.

## Non-negotiable quality rule

Code that fails tests must not be accepted into main. Do not commit known failing changes locally. If a regression has already been committed to the accepted branch, roll it back with a tested revert rather than leave a broken main. This applies equally to human and AI-assisted coding. No skipping tests, changing expected results just to match broken output, hiding failures, or claiming tests ran when they did not.

## Normal workflow

1. Start from the latest passing main. Work in a separate branch; review current code and its invariants before editing.
2. Keep changes scoped to the requested feature. Add regression tests or explain why live engine testing is necessary. Document important design decisions and compatibility limitations.
3. Review the diff, run quick checks, stage the intended changes, and use the installed pre-commit hook to test the full staged build. If any check fails, fix or discard the changes before committing. See testing guide for setup.
4. Push the candidate branch; verify both CI jobs succeeded for its exact head. Re-run after any changes or base update. Review the diff and test coverage; green tests alone do not prove correctness.
5. Merge only the verified candidate into main. Prefer protected main with required checks policy and build, up-to-date branch requirement, and no bypass. Do not force-push main. Main CI packages releases only after full validation.
6. Where UI/game behavior changed, run relevant in-game acceptance tests before calling the feature complete. A passing build is not a live game test.

## AI-assisted and API-only changes

GitHub API-created commits do not execute local hooks. If the agent cannot run the staged build locally, it may create a candidate commit on an isolated branch for CI only, provided it has no known failures. This is not permission to update main before validation. Check the actual SHA and result, not a previous passing build. If CI fails, keep the branch out of main and fix it or discard it. If CI is pending or unavailable, leave main untouched and report that limitation. Report changes, test results, unverified assumptions and any outstanding live tests. Do not automatically approve unreviewed changes or alter repository visibility.

## Rollback

If a bad commit reaches main, identify the offending commit and last passing state. Prefer `git revert <sha>` (for a merge use the correct mainline parent after inspecting the history) on a rollback branch. Test the resulting tree with the same gates and merge the revert promptly. Do not rewrite shared history or reset unrelated work. If the regression affects a published release, mark it faulty and direct users to the last known good build; do not advertise a new release until checks pass. Preserve evidence and add a regression test before reintroducing the fix.

The hooks and workflow are technical safeguards, not proof of server-side enforcement: the repository owner must enable branch protection/rulesets where supported. API tools and local configuration can bypass hooks if misused; do not do so. See [branch protection setup and contributor workflow](docs/BRANCH_PROTECTION.md).
