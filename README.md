# Just Nick 'Em

*The Domain isn't coming back to collect its property.*

Just Nick 'Em lets you recover abandoned Domain-era comm relays, sensor arrays, navigation buoys and orbital solar arrays (mirrors, shades or both), and transport them somewhere more deserving.

Instead of manufacturing new Domain technology, you dismantle and relocate existing installations. The transport ship is sacrificed when the installation is deployed.

## Download and installation

**Current public build: 0.3.7 for Starsector 0.98.5a-RC10.**

[**Download Just Nick 'Em 0.3.7**](https://github.com/Zachris-dev/Just-nick-em/releases/download/v0.3.7-starsector-0.98.5a-RC10-e526a04/just_nick_em-0.3.7_for_0.98.5a-RC10.zip) · [Release history](https://github.com/Zachris-dev/Just-nick-em/releases)

1. Download the main mod ZIP, not the automatically generated source-code archive.
2. Extract it directly into Starsector's `mods` directory. The result should be `mods/just_nick_em/mod_info.json`.
3. Enable **Just Nick 'Em** in the Starsector launcher.

LunaLib is optional and provides an in-game mod settings interface. Neither LunaLib nor LazyLib is required to play. The main mod can be added to an existing campaign; back up your save first.

## How to nick things

- Find an intact Domain installation in a system without any active markets (including colonies or stations). Story-critical and mission-marked installations cannot be recovered. Remove any installed comm sniffer before recovering a relay.
- Interact with the installation, or with the planet or an orbital component for a solar array, and select a suitable transport from your fleet. It cannot be your flagship or have an assigned officer.
- For a comm relay, sensor array or navigation buoy, construct the corresponding makeshift installation at the destination first.
- Solar arrays can be deployed directly onto suitable planets without constructing anything in advance. By default, deployment is restricted to your own colonies and makeshift installations.
- On deployment, the transport is consumed. Its fitted weapons and non-built-in fighter wings are returned.

### Transport requirements

| Payload | Default effective cargo capacity | Example carrier |
| --- | ---: | --- |
| Comm relay, sensor array or navigation buoy | 780 | Colossus |
| Solar array (any subtype) | 2,000 | Atlas |

Both requirements are configurable. Loading an installation occupies the ship's entire cargo capacity and reduces its maximum hull points by 20% for ordinary installations or 50% for solar arrays.

Destroyed transports lose their payload. By default, a disabled transport has a 65% chance of losing it, leaving a removable damaged-payload D-mod if the ship is recovered. Make sure your remaining fleet has sufficient cargo, fuel and personnel capacity before loading or sacrificing a transport.

### Solar arrays

| Array type | Environmental effect | Farming / Aquaculture bonus |
| --- | --- | ---: |
| Stellar mirrors | Counter Poor Light | +1 food |
| Stellar shades | Counter Hot | +1 food |
| Mixed (mirrors and shades) | Counter Hot and Poor Light | +2 food |

Arrays can be deployed only where they provide a benefit. They do not counter Extreme Heat, Extreme Cold or Darkness. An existing player-deployed single-type array can be completed with its missing component if it provides an additional benefit. Destroyed arrays cannot be salvaged, but they can be replaced. Moons and planets without adequate orbital clearance are unsuitable deployment targets.

Untouched Domain arrays retain their vanilla effects; the table describes relocated installations.

## Configuration

With LunaLib enabled, adjust the settings in its Mod Settings interface. Otherwise edit `mods/just_nick_em/data/config/settings.json` and restart Starsector.

| Setting | Default |
| --- | --- |
| `jneInfrastructureTransportCapacity` | 780 |
| `jneSolarTransportCapacity` | 2000 |
| `jneDisabledPayloadLossProbability` | 0.65 (65%) |
| `jneDeploymentScope` | `player_only` |

Deployment scope options:

- `player_only`: your colonies and makeshift installations only.
- `neutral_or_player`: also neutral uncolonized planets and neutral makeshift installations.
- `all`: all otherwise eligible targets, including NPC factions.

Deployment scope does not relax recovery restrictions. Valid LunaLib settings take precedence over JSON settings; enter positive whole numbers for the cargo requirements.

## Compatibility and status

The release was compiled against Starsector 0.98.5a-RC10 and passed automated tests and archive validation. Basic recovery, deployment, transport-loss handling, ship selection and LunaLib integration have been tested in-game. Some persistence, restoration, and UI edge cases still need live-game testing.

Mods that replace the vanilla `solar_array` market condition may conflict. Please back up your saves and report issues with the mod and game versions, steps to reproduce, and relevant excerpts from `starsector.log`.

The main mod supports compatible version checkers via its public version metadata.

## Development and testing

The [optional test-system companion](https://github.com/Zachris-dev/Just-nick-em/releases/download/v0.3.7-starsector-0.98.5a-RC10-e526a04/just_nick_em_test_systems-0.3.7_for_0.98.5a-RC10.zip) is for development and testing only. It is not needed for normal gameplay.

Install it alongside the main mod and enable both before starting a **new campaign**. It adds JNE Recovery Range and JNE Deployment Range near Corvus, with test installations, surveyed planets and four recoverable Atlases. Set deployment scope to `neutral_or_player` or `all` for the neutral targets. Disabling the companion will not remove systems already generated in a save.

- [Architecture and design invariants](docs/ARCHITECTURE.md)
- [Build instructions, automated tests and live-game acceptance checklist](docs/TESTING.md)
- [Contribution and rollback rules](CONTRIBUTING.md)
- [Branch protection](docs/BRANCH_PROTECTION.md)
- [Coding agent instructions](AGENTS.md)
- [Historical development notes and detailed test-system fixtures](https://github.com/Zachris-dev/Just-nick-em/blob/e526a04c46175c2fa19c928944b6d83b936a4054/README.md)
