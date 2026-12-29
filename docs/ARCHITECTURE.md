# Developer architecture

## Scope and design

Just Nick 'Em moves existing Domain comm relays, sensor arrays, nav buoys and orbital solar arrays in Starsector 0.98.5a-RC10. It does not manufacture installations. It is a standalone Java 8 bytecode mod; LunaLib is optional. The separate test-systems companion is for development only.

### Components

| Component | Responsibility |
| --- | --- |
| `Policy` | Pure payload types, eligibility, environmental effects, probabilities and compensation stack. No engine dependency. |
| `JneCommand` | Rule dispatch, menu state, fleet filtering, confirmation revalidation and relocation transactions. |
| `JneTransport` | Authoritative payload marker validation, variant cloning, loading and casualty replacement. |
| `JneSolar` | Resolve actual planet/orbital parts, eligibility, physical installation and removal. |
| `JneSolarCondition` | Native solar condition override with subtype-aware effects and tooltips. |
| `JnePayloadHullmod`, `JneDestroyedPayloadHullmod` | Persistent variant markers, stat effects and explanations. |
| `JneEngagementListener`, `JneModPlugin` | Transient campaign listener registered on load; apply losses before recovery. |
| `JneShipPicker` | Single-selection icon grid, mod bars and hover information; no persistent state. |
| `JneSettings`, `JneLunaSettings` | Shared configuration accessor and guarded optional adapter. |
| `mod/just_nick_em/data` | Rule triggers, hullmod registrations, settings and version checker registration. |
| `src/testsystems`, `mod/just_nick_em_test_systems` | Independent companion mod with source/destination fixtures; depends on main, not vice versa. |
| `tools` | Policy and packaging checks, RC10 compilation, API-double tests and release ZIP creation. |

## Ownership and invariants

The game owns ship identities, variants, fleets, ownership, cargo, storage and serialization. A transport's intact payload is encoded by exactly one active, unsuppressed permanent hullmod on its variant, not by a separate fleet-ID ledger or cargo item. Six types exist: relay, sensor, nav, mirror, shade and mixed. A destroyed-payload D-mod is a damage marker, not cargo. A ship with any marker is excluded from new recovery; a malformed or suppressed marker cannot authorize deployment. A ship's capacity alone cannot establish payload ownership.

The following must remain true under normal game operations:

- Recovery creates one usable payload and removes the corresponding source. Ordinary infrastructure leaves one stable location; solar recovery removes the planet condition and all its associated pieces.
- Each transport carries at most one payload. Loading occupies its entire cargo capacity and reduces max hull to 80 percent for regular infrastructure or 50 percent for solar. Armor is unchanged.
- Deployment consumes the carrier and installs the recovered equipment only at a valid destination. Player-fitted weapons and non-built-in wings are returned after successful mutation; ordinary cargo overflow is not protected.
- Destroyed payloads cannot deploy. Disabled ships roll once per engagement; destroyed ships always lose their payload, intact ships never roll. Default disabled loss is 65 percent. The corresponding D-mod retains hull penalty and reduces otherwise effective cargo capacity by 10 percent. A damaged ship must be restored before it can recover equipment again.
- No persistent global payload inventory, duplicate-prevention registry, custom save format or automatic recreation of missing equipment.
- A menu or picker is only a preview; validate eligibility again immediately before mutation. Configuration limits deployment, not recovery.

### Lifecycle

```mermaid
flowchart TD
  A[Unloaded ship + recoverable installation] -->|load and verify; remove source| B[Loaded ship with permanent payload hullmod]
  B -->|eligible destination; sacrifice carrier| C[Installed infrastructure]
  B -->|destroyed or disabled with payload loss| D[Destroyed-payload D-mod]
  B -->|survives / disabled without loss| B
  D -->|native restoration if ship retained| E[Unloaded ship]
```

This diagram describes logical states; destroyed ships that cannot be recovered are simply gone. Sale, scuttling and storage use the game's ordinary systems. They are not intercepted.

## Transactions and engine boundaries

Clone the variant, set its source to REFIT, apply the marker and update/synchronize through the engine. A stock/shared variant may otherwise be rebuilt by vanilla synchronization. Verify the actual installed variant, marker and zero effective cargo capacity before source removal and again before committing recovery. Do not silently restore a vanished marker: that could duplicate a payload.

`Policy.Transaction` registers a compensating action before executing each mutation and rolls back in reverse order on runtime failures. It continues attempting remaining undo actions if one fails. This is best-effort compensation, not atomic database isolation: the engine can fail during rollback, and returning fitted equipment after commit is outside the transaction. Preserve diagnostics and advise reloading a pre-operation save on failure.

Combat processing uses `reportPlayerEngagement` before vanilla casualties/recovery. The listener is transient, deduplicates result objects and processes both sides; a ship present in both casualty lists is treated as destroyed once. Do not synchronize fleet lists in the middle of engagement handling. Replacement clones the variant and uses the native damage hull path; logs identify casualties and actual marker state. A failed replacement is logged instead of crashing the recovery dialog, so incompatible mods can still bypass intended loss. D-mod CSV tags deliberately exclude ordinary random-damage selection tags and do not mark the D-mod unrestorable.

## Target selection and solar arrays

Recovery requires an uninhabited system, a live eligible installation and a suitable non-flagship, unassigned freighter without a marker. Story/mission protection and sniffer restrictions apply. Default effective cargo thresholds are 780 and 2000. Regular deployment upgrades a matching makeshift object, retaining its faction and orbit. Solar deployment targets the planet, not an orbital component; direct mirror/shade interaction supports recovery via the native triggers.

Solar arrays use the native `solar_array` condition ID so vanilla raids still destroy the effects. Orbital pieces are discovered from their actual orbit focus. A condition without pieces is not recoverable, and physical pieces without the condition are destroyed wreckage. Suppressed conditions are distinct from destroyed ones. The disabled recovery option explains wreckage; it does not prevent an otherwise valid replacement. Mirrors and shades without a valid planetary parent have a separate disabled wandering-array option. Neither option authorizes recovery.

Planet memory `$jne_solar_type` identifies player-installed subtype; it is not transport inventory. Original arrays without subtype metadata delegate to vanilla effects (+2 food, both environmental suppressions). Player mirrors suppress Poor Light, shades suppress Hot, and singles grant +1 food; mixed arrays grant +2 and both suppressions. The condition tracks suppressions it introduced, to avoid clearing preexisting ones. Completion preserves existing pieces and condition, adds the missing subtype only when it has benefit, and consumes the entire incoming transport. Redundant parts in a mixed payload are expended. Fresh deployment removes inert wreckage. Moon and clearance checks prevent unsupported orbits.

## UI and configuration

Rule CSV entries control when options are offered, and command code owns all real checks. Deployment scope defaults to player-owned colonies and player-faction makeshift installations; alternatives include neutral targets or all valid factions. Options outside scope are hidden. The ship picker uses native area checkbox tiles for input and draws sprite/mod bars separately. Restore shared sprite/GL state after drawing. The selection callback revalidates the target and carrier; selection itself does not mutate them.

All consumers read `JneSettings` on demand. With LunaLib enabled, valid Luna values override JSON; otherwise read `settings.json`. The two cargo settings use text fields to avoid LunaLib's mandatory numerical slider, with positive integer validation. The loss setting uses a 0–100 percent control converted to probability. The optional adapter is the only class directly linked to LunaLib. Do not add a runtime dependency or bundle library/game code.

## Compatibility and operational limitations

- Other mods can replace/duplicate variants, remove permanent hullmods, change combat processing or override solar_array. Do not attempt to secure arbitrary third-party mutation with a second payload ledger.
- The build preserves the vanilla solar condition registration except the plugin class; conflicts with other condition overrides remain possible.
- Suppression ownership and compensation are best effort; unrelated effects or engine rollback failures may still cause conflicts.
- Automated tests are not the live campaign, renderer, or persistence engine. See [testing](TESTING.md) for what has and has not been verified.
- Release ZIPs contain one stable mod folder each and versioned filenames. Only the main mod registers version checking; the private repository cannot serve public update checks yet.
