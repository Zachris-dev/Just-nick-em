# Just Nick 'Em

*The Domain isn't coming back to collect its property.*

Private experimental development for Starsector 0.98.5a-RC10. Relocate existing Domain-era comm relays, sensor arrays and nav buoys, not replicate them. Version 0.2 adds orbital solar arrays. Version 0.2.1 clarifies the interaction UI and subtype-specific descriptions.

## Gameplay
Recover installations from systems without active markets. Story-critical and mission-marked entities are excluded; remove your comm sniffer before relocating a relay. Select a non-flagship ship with no assigned officer and at least 780 effective cargo capacity for comm relays, sensor arrays and nav buoys, or 2,000 for any solar array. Both thresholds are independently configurable. Its permanent payload hullmod removes cargo capacity. The original installation becomes a Stable Location. Take the loaded ship to a matching makeshift installation allowed by the deployment scope. Confirm sacrifice using the icon-only transport picker; the new Domain installation retains the destination faction and orbit. Fitted weapons and non-built-in wings are returned. The permanent payload hullmod is authoritative; normal sale, scuttling and combat losses are not intercepted. Check remaining cargo, fuel and personnel capacity before committing. No additional resource charges in this initial balancing build.

## Developer documentation

- [Architecture and design invariants](docs/ARCHITECTURE.md)
- [Automated testing and pre-commit setup](docs/TESTING.md)
- [Contribution and rollback rules](CONTRIBUTING.md)
- [Coding agent instructions](AGENTS.md)

## Build and tests
Run `bash tools/test.sh` (Java 17+ and Python 3). The standalone tests exercise production policy and compensating transactions. The RC10 build also runs a stateful API-double lifecycle test calling the real solar relocation/condition code and native raid class; the live game engine is still not exercised. Build with `python tools/build.py --game-core /path/to/starsector-core --lunalib-jar /path/to/LunaLib.jar` using the RC10 installation (pass `--market-conditions /path/to/data/campaign/market_conditions.csv` if needed). The build copies the vanilla solar_array condition registration and replaces only its script class. The proprietary API jars are not included. The install archive will contain a top-level just_nick_em directory, with mod_info.json and compiled jar. Extract into mods and enable. The Odyssey test start is deliberately separate.

## In-game acceptance checklist
- Verify all three source and destination types, original orbit, destination faction, and the empty Stable Location left behind.
- Verify 779/780 capacity boundaries, capacity-altering hullmods, multiple transports, and no transport.
- Verify inhabited/mission-marked sources are rejected, wrong makeshift types cannot deploy, cancellation changes nothing.
- Save/reload while loaded; test storage and combat recovery; verify no duplication and correct ship sacrifice.
- Check cargo capacity, equipment returns, crew and officers; inspect starsector.log.
- Test third-party faction destinations and existing objective interactions.
- Do not publish until actual RC10 compilation and in-game acceptance are complete.

## Known limitations
The available public API source is not confirmed to be identical to RC10. Game-side integration is untested. No automatic protection from sale, scuttling or overflow in this initial version. Compensation is best effort if the engine itself throws while undoing an operation. Existing saves should be backed up before testing.

## Solar arrays (0.2 series)

Interact with the planet (or its array component if selectable). An operational vanilla Solar Array condition and orbiting mirror/shade components are both required; destroyed arrays cannot be recovered. The same uninhabited-system restriction applies. Three permanent hullmods distinguish mirrors, shades and mixed equipment without fleet IDs or a transport ledger. Deployment sacrifices the ship. Mirrors counter Poor Light, shades counter Hot, and mixed arrays counter both. Player-deployed single-type arrays give +1 Farming/Aquaculture food; mixed arrays give +2 total. Untouched Domain arrays retain their original +2 and both environmental effects. Complete an existing player-deployed single-type array if the missing component provides an additional environmental or agricultural benefit. Mixed payloads used for completion expend redundant components; the whole ship is sacrificed. Existing components and native condition are retained. A destroyed destination array's inert pieces are replaced, not salvaged. Moon destinations, non-stellar orbital focuses and planets without sufficient moon clearance are excluded pending orbital integration testing. Standard deployment configuration is three mirrors and/or one shade. Native solar_array condition ID is retained so vanilla destruction raids remove the effects. Untouched original arrays retain vanilla effects. The registration override can conflict with other mods changing solar_array; deployment checks the plugin before consuming a ship.

### Solar acceptance checklist (engine required)
- Recover all three source configurations, checking underlying conditions, food bonus and every associated visual; unrelated objects/conditions unchanged.
- Destroy an array with a vanilla ground raid; remaining pieces must not be recoverable.
- Reject mirror-only on Hot-only, shade-only on Poor-Light-only, all types on irrelevant conditions, and all types on a planet with an operational array. Verify agricultural-only targets including water worlds.
- Deploy each subtype onto Hot + Poor Light + farmland + high gravity; check only its intended suppression, +2 food, native condition ID, ship sacrifice and orbital focus/period.
- Verify condition recalculation, colonization, save/load, storage/retrieval, re-recovery, raid destruction and no repeated bonus accumulation.
- Verify no-benefit, cancellation and transaction rollback leave the loaded ship and destination unchanged; test normal loss/sale without intervention.
- Verify options appear on surveyed uncolonized planets and colony interactions; inspect logs for errors.
- Test pre-existing third-party suppressions; vanilla suppression flags are not source-counted and concurrent changes by other mods may conflict.

## 0.3.0 — combat payload loss
An onGameLoad transient campaign listener receives engagement casualties before vanilla recovery processing. Destroyed ships always lose their payload; disabled ships have a configurable 65 percent chance (`jneDisabledPayloadLossProbability`, range 0–1). Intact survivors do not roll. Both sides are inspected, including a transport sold to another fleet. The original permanent carrying mod is replaced on a cloned REFIT variant with the matching D-mod; cargo capacity becomes 90 percent of otherwise effective capacity and hull remains at 80 or 50 percent. Destroyed-payload D-mods are tagged dmod, not damage or destroyedDamageAlways, so ordinary random selection does not assign them. Restoring the D-mod removes the penalties and makes the ship eligible again. No persistent fleet-ID ledger or changes to vanilla recovery plugins. Vanilla may count the new D-mod toward its ordinary damage cap. The callback and modified variant must be checked in real battles and recovery screens; logs record casualty outcomes and replacements. In-game testing has confirmed casualty replacement before recovery, visible damage modifiers and their penalties; live hull restoration has not yet been tested.

When a solar payload is carried, unsuitable planet deployment options remain visible but disabled, with a reason tooltip (including the name of a moon blocking orbital clearance). Verify the tooltip and enabled/disabled states in-game.

## Development test systems (new campaign only)

Install the ordinary Just Nick 'Em ZIP and the separate `just_nick_em_test_systems-0.3.7_for_0.98.5a-RC10.zip` into the mods directory. Enable both **Just Nick 'Em** and **Just Nick 'Em - Test Systems** in the launcher before creating a fresh campaign. The companion has its own ID (`just_nick_em_test_systems`), jar, and mod plugin, and declares a dependency on Just Nick 'Em. The normal mod contains no test-system generator or generation setting; its campaign plugin registers only the transient casualty listener. Do not use the older alternative TEST_SYSTEMS ZIP. The generator never creates systems in existing saves. A one-time migration adds the logistics fixtures when loading an existing campaign that already has both JNE ranges; ordinary saves are untouched. To play normally, leave the companion disabled when creating a new campaign; disabling it in an existing test campaign does not remove already generated systems.

Two uninhabited systems are generated after procedural generation, in the nearest available non-overlapping positions around Corvus (fallback: sector centre). They have hyperspace entry/exit points, cleared immediate hyperspace approaches, fully surveyed planets, and no active economy markets. Find **JNE Recovery Range** and **JNE Deployment Range** on the sector map. Four recoverable Atlases are provided in the Recovery Range; bring sufficient crew, supplies and fuel, and keep another ship as flagship. Reload a pre-recovery save for more than four independent transport tests. Use a pre-recovery save for repeated or alternative tests.

Recovery Range:
- Source - Mirror: intact three-mirror array, Poor Light.
- Source - Shade: intact shade array, Hot.
- Source - Mixed: intact mirror/shade array, Hot, Poor Light, Rich Farmland and High Gravity.
- Source - Destroyed Array: visible mirror/shade wreckage, Hot and Poor Light, no Solar Array condition; cannot recover.
- One neutral Domain comm relay, nav buoy and sensor array orbit the star.
- One recoverable Atlas orbits each source planet: three undamaged hulls and one with only Compromised Storage (at Source - Destroyed Array). The recovery data disables random additional D-mods and story-point recovery. The fourth Atlas meets the 780 cargo threshold for comm/nav/sensor recovery but not the 2,000 solar array threshold in its unmodified state. Capacity-increasing hullmods can change eligibility; tests use the ship's effective cargo capacity.

Deployment Range (M/S/X = mirror/shade/mixed payload):
- Target - Hot Only: S/X only.
- Target - Poor Light Only: M/X only.
- Target - Hot and Poor Light: all, with selective suppression; High Gravity must remain.
- Target - No Benefit: Cold and High Gravity; none.
- Target - Poor/Adequate/Rich/Bountiful Farmland: all; +2 food once farmed.
- Target - Aquaculture: Water-covered Surface; all, +2 food with aquaculture.
- Target - Insufficient Clearance: Hot and Poor Light but Clearance Test Moon orbits too close; all rejected with tooltip naming the moon.
- Target - Extreme Heat: Very Hot; none.
- Clearance Test Moon itself: moon deployment unsupported.
- Three empty stable locations orbit the star. Build the matching makeshift installation using vanilla mechanics before upgrading it with a recovered Domain payload; direct deployment onto an empty stable location is not implemented.

Test systems grant no starting fleet ships, credits, resources, colonies or special starts; the four Atlases must be recovered in the range. Test system map placement and campaign generation must still be verified in the live game.

### 0.2.1 UI and capacity verification
The main-mod ZIP is versioned 0.2.1 to distinguish it from the earlier 800-capacity-only builds. Picker controls use Recover/Deploy/Cancel; interaction menu actions use descriptive phrases. Descriptions, requirements and consequences appear in the text panel. Relocated arrays replace the entire condition tooltip and display their actual subtype. The native condition ID remains solar_array for raids. RC10 API-double tests exercise the production transport filter at 900, 1,500, 1,999 and 2,000 cargo capacity, and capture tooltip text to verify that a mirror-only or shade-only array never claims the other subtype's benefits. Actual UI placement still needs in-game confirmation.

### 0.2.2 transport-loss investigation
Recovered payloads now mark their cloned variants REFIT, are valid for their carrier, and cannot be manually added/removed in refit. Both recovery paths verify the actual permanent marker, subtype, and zero cargo capacity after synchronization, before removing source infrastructure and again before commit. Failures roll back the source and variant. The hullmod remains the authoritative state; no ledger or automatic replacement of lost payloads. `starsector.log` records ship name, ID, variant source, hullmods, permanent/suppressed mods and cargo before selection and after verification/commit. To reproduce a loss, inspect each recovery immediately, then after opening fleet/cargo, after the next recovery, shopping, and save/reload. API-double tests simulate stock-variant rebuild, a stripped marker and missing cargo penalty; they do not prove the real engine caused the original report.

### 0.2.3
Direct component interaction and planetary recovery share the same parent-planet transaction. Deployment remains planet-only. The selection dialog uses native ship-list icons and explicitly identifies S-mod/D-mod counts, cargo or payload type; confirm/cancel remain single words. Whether the native renderer draws its usual overlaid bars must be checked in-game. Tests cover partial upgrades in both directions, mixed inputs, food-only benefit, redundant component denial, unchanged Domain arrays, direct orbit focus, raid and rollback. Live engine UI and save/reload verification remain required.

### 0.2.4
Payload hullmods reduce maximum hull points by 20% for Domain comm/nav/sensor and 50% for solar arrays, in addition to zero cargo capacity. Hull is cut open and re-armoured during loading; the underlying structure is compromised. The penalty is a hull stat modifier, not damage or armour reduction. In 0.3.1 the transport picker contains only selectable ship tiles, with green S-mod and orange D-mod bars and hover tooltips. Native area checkboxes handle the selection without custom mouse interception; the ship artwork and bars are drawn on the buttons. In-game selection was confirmed in 0.3.1. In 0.3.2 the scaled sprite pivot is explicitly centered on the button and the mod bars are inset from the tile's upper-right corner. Live render and scroll verification is still required. Direct component interaction routing is under investigation based on live feedback.

### 0.2.5
Payload descriptions use the user's narrative and explicit null-ship-safe tooltip effects. The direct mirror/shade menu uses the actual RC10 StellarMirrorOptions/StellarShadeOptions triggers, rather than COB or planet triggers. Component selection retains planet-side recovery and restrictions. The earlier icon/text picker has been superseded by the icon-only 0.3.1 picker. Live tooltip/refit, codex and UI tests required. The reported crash's stack trace was not available.

Crash log verification: `starsector.log` (current RC10 filename) showed `java.util.UnknownFormatConversionException: Conversion = '.'` from `String.format` in `StandardTooltipV2Expandable.addPara`, during Codex/refit tooltip generation. This matches the former raw `20%.` / `50%.` description strings. All payload description and effect paragraphs now avoid raw percent signs. The native hostile-fleet rule is invoked through the rule engine after adding the component recovery option, rather than as an unavailable Java class.

### 0.2.6
Infrastructure transport threshold lowered to 780 effective cargo (Venture with Expanded Cargo Holds qualifies); all solar types remain 2,000. Separate Codex and refit narratives use the native Codex mode and a safe description parameter. Payload icons use vanilla entity artwork and the solar condition icon for mixed arrays, resolved and checked against the actual game installation during packaging. No vanilla graphics are redistributed. In-game verification of image scale and Codex/refit context remains required.

In 0.3.3, interacting with a planet or its orbital mirror/shade wreckage when the solar array condition has been destroyed displays a disabled recovery option. Existing deployment eligibility is unchanged; suppressed but intact arrays and planets without orbital pieces are not labelled destroyed.

## Deployment scope (0.3.4)
Edit `data/config/settings.json` in the installed mod, then restart Starsector. `jneDeploymentScope` accepts:
- `player_only` (default): player-faction makeshift installations and player-owned colonies only.
- `neutral_or_player`: also neutral makeshift installations and neutral uncolonized planets.
- `all`: any otherwise eligible target, including NPC factions.
Disallowed deployment options and explanatory text are hidden, and the same scope is checked when selecting and confirming deployment. Recovery, destroyed-array feedback, and existing eligibility constraints are unaffected. Unknown scope values fall back to player only. For neutral test-range destinations set the scope to `neutral_or_player` or `all`.

## Optional LunaLib settings (0.3.5)
If LunaLib is installed and enabled, Just Nick 'Em appears in its Mod Settings interface with deployment scope, both cargo requirements and disabled-ship payload loss chance (0–100 percent). LunaLib values take precedence over settings.json, including the graphical defaults on first use; changes are read when needed, without a restart. Missing or invalid Luna values fall back to settings.json. Without LunaLib, continue editing settings.json and restarting Starsector. Existing manual customizations are not automatically imported into LunaLib. Neither LunaLib nor LazyLib is required or bundled; compilation uses the official LunaLib 2.1.0 jar only. Local builds require `--lunalib-jar /path/to/LunaLib.jar` in addition to the RC10 game core. LunaLib integration was confirmed in-game in 0.3.5. In 0.3.6 both cargo requirements use plain text entry without sliders. Enter positive whole numbers; invalid entries fall back to settings.json. Existing numeric settings retain their values in gameplay; if an older LunaLib/JSON implementation displays a blank or null field, re-enter the value. The payload loss probability retains its 0–100 slider. Live verification of the new controls is required.

## Version checking and archive layout (0.3.7)
The main mod includes `JustNickEm.version` and `data/config/version/version_files.csv` for compatible version checkers, including LunaLib. The version metadata points to its copy in this repository and identifies the GitHub project. The repository is private during development, so remote update checks cannot succeed for unauthenticated clients until it is public. No forum thread or direct download URL is advertised yet. The test-system companion is development-only and does not register its own update checker.
Both ZIP filenames include the mod and Starsector versions. Extract each directly into the game's mods directory (choose Extract Here, not Extract to archive-name folder). The only top-level folders are `just_nick_em` and `just_nick_em_test_systems` respectively, each with mod_info.json immediately inside. The build validates the names, archive entries, metadata, and actual extracted folder tree before release; regression tests exercise malformed archive layouts.
