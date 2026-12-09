# Just Nick 'Em

*The Domain isn't coming back to collect its property.*

Private experimental development for Starsector 0.98.5a-RC10. Relocate existing Domain-era comm relays, sensor arrays and nav buoys, not replicate them. Solar arrays are out of scope for 0.1.0.

## Gameplay
Recover installations from systems without active markets. Story-critical and mission-marked entities are excluded; remove your comm sniffer before relocating a relay. Select a non-flagship ship with no assigned officer and at least 800 effective cargo capacity. Its permanent payload hullmod removes cargo capacity. The original installation becomes a Stable Location. Take the loaded ship to a matching makeshift installation, regardless of faction. Confirm sacrifice using the native fleet member picker; the new Domain installation retains the destination faction and orbit. Fitted weapons and non-built-in wings are returned. Do not sell or scuttle loaded freighters: their payload is lost if the original fleet member cannot be recovered. Check remaining cargo, fuel and personnel capacity before committing. No additional resource charges in this initial balancing build.

## Build and tests
Run `bash tools/test.sh` (Java 17+ and Python 3). The tests exercise the production policy and compensating transaction helper, not the actual game engine. Build with `python tools/build.py --game-core /path/to/starsector-core` using the RC10 installation. The proprietary API jars are not included. The install archive will contain a top-level just_nick_em directory, with mod_info.json and compiled jar. Extract into mods and enable. The Odyssey test start is deliberately separate.

## In-game acceptance checklist
- Verify all three source and destination types, original orbit, destination faction, and the empty Stable Location left behind.
- Verify 799/800 capacity boundaries, capacity-altering hullmods, multiple transports, and no transport.
- Verify inhabited/mission-marked sources are rejected, wrong makeshift types cannot deploy, cancellation changes nothing.
- Save/reload while loaded; test storage and combat recovery; verify no duplication and correct ship sacrifice.
- Check cargo capacity, equipment returns, crew and officers; inspect starsector.log.
- Test third-party faction destinations and existing objective interactions.
- Do not publish until actual RC10 compilation and in-game acceptance are complete.

## Known limitations
The available public API source is not confirmed to be identical to RC10. Game-side integration is untested. No automatic protection from sale, scuttling or overflow in this initial version. The sector memory ledger is keyed by fleet-member ID; if a transfer changes that ID, the payload will not be deployable. Compensation is best effort if the engine itself throws while undoing an operation. Existing saves should be backed up before testing.
