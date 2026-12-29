# Testing and release gates

The project rule is **failed tests block commits and releases.** Never conceal failures, delete assertions, weaken safeguards or bypass hooks merely to get a green build. See [CONTRIBUTING](../CONTRIBUTING.md) for recovery and AI-assisted workflow.

## Requirements

Java 17+ (compile target Java 8), Python 3, Git and Bash (Git Bash on Windows), official Starsector 0.98.5a-RC10 game core and vanilla data, LunaLib 2.1.0 jar for compilation only. The runtime has no mandatory LunaLib dependency. Use absolute paths for hook inputs. Neither game nor library jars are redistributed.

## Commands

Quick checks (no game or LunaLib jars required):

```sh
bash tools/test.sh
```

Full validation and build (use actual installed paths):

```sh
python3 tools/build.py --game-core /path/to/starsector-core --lunalib-jar /path/to/LunaLib.jar
```

If vanilla market_conditions.csv is not in the default data locations, add `--market-conditions /absolute/path/to/data/campaign/market_conditions.csv`. The build also needs vanilla custom_entities.json and artwork (or its CI asset manifest).

The full command runs the quick checks, compiles all production Java against RC10 and the optional compile-only Luna API, runs API-double tests, builds the main and companion separately, creates ZIPs under dist and validates the real extracted archives.

## Automated coverage

| Test / check | What it exercises | What it cannot prove |
| --- | --- | --- |
| PolicyTest | Pure production rules, eligibility, subtype benefits, loss probabilities, transactions and scopes | Engine integration |
| tools/validate.py | JSON/CSV schema and IDs, metadata alignment, hullmod flags, rule triggers, settings and version registration, Python syntax | Engine CSV parsing or UI presentation |
| SolarLifecycleTest | Production API methods with stateful doubles, vanilla raid objective and D-mod removal, recovery/deployment/rollback, solar conditions, casualty deduplication, selection and ownership | Live rendering, real campaign persistence, complete engine callbacks |
| SettingsFallbackTest | Runtime settings access on classpath without LunaLib | Game mod loader details |
| LunaSettingsTest | Test-only Luna API double, overrides, validation, live reads, old values, fallback | Real LunaLib GUI and persistence |
| tools/test_packages.py | Negative fixtures for nested/versioned roots, missing metadata, extra roots, unsafe paths and bad filenames | Actual release ZIP contents (covered separately) |
| tools/check_packages.py | Extract both real archives into temporary mods dirs, exact roots, versioned filename, metadata/jar layout | User's archive utility and install choices |
| tools/test_hook.sh | Real Git hook in a temporary repo: staged snapshot, failure blocks commit, missing inputs block commit, successful correction | Actual RC10 build inputs (full build exercises those) |

## Pre-commit hook (local clone)

Install once per clone:

```sh
bash tools/install-hooks.sh
export JNE_GAME_CORE="/absolute/path/to/starsector-core"
export JNE_LUNALIB_JAR="/absolute/path/to/LunaLib.jar"
# Optional if required:
# export JNE_MARKET_CONDITIONS="/absolute/path/to/market_conditions.csv"
```

The versioned hook at .githooks/pre-commit exports the Git index into a fresh temporary directory and runs the full build against that exact staged snapshot. Unstaged edits cannot make a broken staged commit pass. The hook fails if inputs are missing, compilation fails or any test fails. It cleans the temporary directory and leaves the working tree unchanged. It applies to every local commit, even documentation commits, when installed. Git hooks are clone-local; installation is required. Do not use --no-verify.

If GitHub API/web commits cannot invoke the hook, create an isolated candidate branch and run full CI on its exact SHA before merging. Such candidate commits are not accepted into main. Do not pretend the remote commit ran a local pre-commit hook.

## Continuous integration

.github/workflows/test.yml runs quick policy checks first, then downloads official RC10 and LunaLib 2.1.0 for compilation, runs full tests and packages artifacts. Only successful main-branch pushes create private prereleases. Candidate branches and pull requests run the same validation but do not publish development releases. Require both policy and build checks on main if repository settings support protection. CI is after commit, not a substitute for the local hook. See [GitHub branch protection](BRANCH_PROTECTION.md) for administrator setup, required checks and contributor troubleshooting.

## In-game acceptance checklist

Use backed-up saves and the separate companion test systems. Set deployment scope to neutral_or_player or all for neutral test planets. Record version, game version, settings, steps and results; do not mark unchecked behavior verified.

- Recover each infrastructure and solar subtype; check source removal, marker persistence, hull and cargo effects, actual eligible ship pool, selection and cancellation.
- Save/reload, visit fleet/refit/cargo/shop, store/retrieve, mothball/reactivate loaded transport; verify no marker loss or duplicate cargo.
- Deploy all kinds; check ship sacrifice, equipment return, stable location, faction and orbit; verify solar subtype effects, completion, raid/destruction, wreckage feedback, replacement, moon clearance.
- Exercise all deployment scopes for colonies and installations. Ineligible choices hidden; no stale picker can bypass revalidation.
- Run combat with destroyed, disabled and surviving transports; inspect native recovery preview and penalties. Test restoration through the actual refit interface, including eligibility afterwards. Verify probability extremes via configuration.
- Inspect the picker at different UI scales and with scrolling, long fleets and modded hulls; verify tooltips/Codex and S/D bars. Test direct mirror and shade interactions, including the disabled wandering-array text for unattached pieces and the distinct destroyed-array option for planetary wreckage.
- Launch with and without LunaLib; change each setting, including invalid cargo text and 0/100 percent loss. Check persistence on restart and fallback. Test extraction and launcher visibility.

User testing has confirmed the basic recovery/deployment flow, casualty replacement/penalties, ship selection (adequate), destroyed-array feedback and LunaLib settings access. Full live restoration and persistence edge cases remain acceptance tasks; do not treat API-double passes as proof of those behaviors.

## Diagnosing failures

Read the failing test name and full exception, reproduce before modifying tests, add a regression test for the cause, and run the complete suite again. For engine failures inspect starsector.log, including JNE variant source, active/permanent/suppressed mods, cargo capacity and casualty outcomes. Redact personal paths before sharing logs. If a failure was already merged, revert the offending change and verify the revert. Never publish an unvalidated build.
