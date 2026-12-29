# Changelog

## 0.3.8 — wandering solar array feedback
- Show the disabled option "This array has wandered off and is too damaged to use" when interacting with a stellar mirror or shade without a valid planetary parent.
- Keep operational, suppressed and destroyed planetary arrays distinct; no recovery or deployment changes.

## 0.3.7 — version metadata and installation packaging
- Register main mod version metadata for compatible version checkers; link to repository. Remote checks require public access.
- Validate actual ZIP filenames and extraction to exactly one unversioned mod folder per archive before publishing. Regression tests reject malformed archive layouts.

## 0.3.6 — slider-free cargo settings
- Use plain text fields for both cargo thresholds because LunaLib numeric controls always include a slider.
- Validate positive whole numbers and preserve legacy numeric settings; invalid entries fall back to settings.json. Keep the payload loss probability slider.

## 0.3.5 — optional LunaLib integration
- Expose deployment scope, cargo thresholds and disabled payload loss percentage in Mod Settings.
- Read Luna values only when enabled; otherwise use standalone settings.json. Invalid or absent values fall back per field. No runtime dependency or bundled library.

## 0.3.4 — deployment scope
- Configurable player-only (default), neutral-or-player, or all-target deployment and upgrade scope.
- Hide out-of-scope options and explanatory text; revalidate before confirming sacrifice. Recovery unaffected.

## 0.3.3 — destroyed solar array feedback
- Show disabled "Destroyed array won't be loaded" option when interacting with a planet or orbital component of a destroyed array.
- Explain that only functioning arrays can be recovered. Keep deployment eligibility unchanged; do not mislabel suppressed arrays or empty orbits.

## 0.3.2 — center transport picker artwork
- Set the scaled ship sprite pivot to its geometric center before rendering at the native selection button center; restore the original sprite state afterwards.
- Align mod bars to a consistent inset at the tile's upper-right corner. No selection or gameplay changes.

## 0.3.1 — icon-only transport picker
- Replace the icon plus text rows with a compact grid of native selectable ship-sized buttons.
- Draw ship artwork with green S-mod and orange D-mod bars; move name, cargo, payload and counts into hover tooltips.
- No custom click interception or secondary text selector. Fall back to the vanilla icon picker if artwork is unavailable. Live UI verification required.

## 0.3.0 — combat loss of carried infrastructure
- Transient engagement listener replaces lost payload before recovery: destroyed always, disabled 65 percent, survivors never.
- Two genuine, non-random D-mods: 10 percent cargo penalty and existing 20/50 percent hull penalty, removed by restoration.
- Reject destroyed-payload transports until restoration. Separate Codex and refit prose. Live recovery verification required.

## 0.2.6 — cargo threshold, Codex and artwork
- Lower comm relay, nav buoy and sensor array cargo requirement to 780; solar remains 2,000.
- Preserve refit narrative; add separate Codex descriptions.
- Replace placeholder shields icon with native equipment map icons and solar condition artwork.

## 0.2.5 — tooltip and interaction fixes
- Narrative descriptions and explicit tooltip effects for all six payloads; avoid raw percent formatting, handle Codex without a ship.
- Attach direct array recovery to native RC10 StellarMirrorOptions and StellarShadeOptions triggers.
- Route icon clicks through child panels and scrollable list; retain text selection.

## 0.2.4 — transport integrity and selection
- Payload hullmods reduce maximum hull by 20% for objectives, 50% for solar arrays.
- Click a ship icon or its text control to select the transport.

## 0.2.3 — staged arrays and interaction improvements
- Restore descriptive planetary and Domain menus; keep dialog controls concise.
- Recover entire arrays via direct component or planet interaction; deploy only on planet.
- Player-deployed single arrays +1 food, mixed +2; upgrade when missing part adds benefit; preserve Domain effects.
- Native ship-list renderer with explicit S/D counts and capacity/payload in custom single-selection dialog.

## 0.2.2 — payload persistence investigation
- Mark loaded variants REFIT; make hidden permanent payload mods applicable but non-manually installable/removable.
- Verify actual permanent marker and cargo penalty before removing source and at commit, rollback on failure; log transport state.
- Test second-recovery exclusion and simulated synchronization failures. Original live-game loss cause remains unconfirmed.

## 0.2.1 — interaction and tooltip corrections
- Use one-word Recover and Deploy buttons with explanations in the interaction text panel.
- Override the complete relocated solar array tooltip and name by subtype; keep vanilla condition ID.
- Test the actual campaign command's 800/2,000 cargo filter against RC10 API doubles, including Colossus-sized cargo.
- Distinguish the updated installation archives from older 0.2.0 builds; refuse sacrifice of the last fleet member.

## 0.2.0 — orbital solar arrays
- Enforce separate configurable 800/2,000 effective cargo thresholds for stable-location and solar payloads; report the exact requirement when recovery is disabled.
- Separate optional near-Core Test Systems companion mod; independent mod ID and install archive.
- Test logistics: three original Domain objectives, three empty destination stable locations, four recoverable Atlas wrecks (one Compromised Storage); one-time upgrade for existing test campaigns.
- Recover intact mirror, shade and mixed arrays; restore underlying conditions and remove visuals.
- Permanent subtype payload markers; no fleet-member ID dependency.
- Benefit-gated deployment, selective suppression and native solar_array raid compatibility.
- Policy matrix and engine acceptance checklist. RC10 integration pending.
- Destroyed payload D-mod deferred to 0.3.0.

## 0.1.0 — initial development

- Stable-location infrastructure recovery, dedicated transport and matching makeshift upgrade.
- Effective capacity threshold of 800, configurable in settings.json.
- Policy and transaction tests; RC10 build script.
