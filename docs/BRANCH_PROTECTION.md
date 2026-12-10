# GitHub branch protection

Branch protection is a repository administrator's server-side policy. It is not a file in a clone, a Git hook, or an instruction to an AI agent. Its purpose here is to prevent updates to main until an independently executed validation has passed. Contributors use feature branches and pull requests; the administrator configures the policy once and maintains it as the workflow changes.

## Administrator setup

GitHub supports protected branches on public Free repositories and on private repositories with eligible paid plans (e.g. GitHub Pro for personal repositories). If unavailable while the repository is private, retain the contributor/agent merge gate; do not make the repository public or change its subscription just to enable protection.

1. Open repository Settings -> Branches -> Add branch protection rule (or Add classic branch protection rule). Use the exact branch name pattern `main`. Alternatively, an active branch ruleset targeting main can implement equivalent requirements.
2. Enable Require a pull request before merging. For the current single-maintainer project, leave mandatory independent approvals off; enabling them later makes sense when a separate reviewer is available.
3. Enable Require status checks to pass before merging. Select the existing `policy` and `build` checks from our Automated tests and RC10 development build workflow. Choose GitHub Actions as their expected source if offered. Require branches to be up to date before merging.
4. Enable Do not allow bypassing the above settings (or equivalent ruleset setting with no bypass actors), including for administrators. Leave force pushes and deletion disallowed.
5. Save. Confirm the rule targets main and is active. Check on a normal candidate PR that a pending/failed check prevents merging and a successful, up-to-date candidate can merge. Do not test by attempting to push broken code to main.

Required checks can accept skipped or neutral results under GitHub's rules, so contributors must still confirm both actual jobs ran and succeeded. Keep job names stable and unique; if workflow changes rename or conditionally skip them, review protection and coverage before accepting the change. Review changes to CI, hooks and tests particularly carefully. Protection is not a guarantee of correct tests or game behavior.

## Contributor workflow (human or AI)

- Start from the latest passing main, create a feature branch, make the requested change and add tests. Local developers run the full staged pre-commit hook before committing. API-only agents unable to run local hooks use the isolated candidate process in CONTRIBUTING.md.
- Push the candidate branch and open a PR against main. Verify both jobs completed successfully on the exact candidate and its current base; review the diff. If main advanced, update the branch and rerun checks.
- If GitHub blocks a push or merge, inspect the PR checks and requirements. Correct failures on the candidate branch; never disable a protection, fake a status, force-push, or request a bypass to finish a task.
- Merge only after validation and review. For a regression already on main, use a tested revert PR under the same rules.

Branch protection does not run before local commits, and local hooks cannot enforce server-side permissions. Both are useful. If protection is unavailable, the same procedural requirements still apply, but they are not technically enforced by GitHub. Agents must report that distinction and never claim protection has been enabled without verification. Only an authorized repository administrator may change these settings.

References: [GitHub: About protected branches](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches), [Managing a branch protection rule](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/managing-a-branch-protection-rule), [Troubleshooting required status checks](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/troubleshooting-required-status-checks).
