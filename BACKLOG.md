# Backlog

## Phase 2 status

Automated verification is in place: 30 unit tests, 218 clean Fabric Client GameTest checks and 221 compatibility checks (Sodium, Iris, ImmediatelyFast, Mod Menu) pass; 56 reviewed screenshots are in `artifacts/phase2/`. Input Scope stays experimental and disabled by default.

## Manual follow-ups remaining

- Human visual/interactive pass in a normal client with the built JAR; review `artifacts/phase2/screenshots/` and `artifacts/phase2/compat-screenshots/`.
- Open Mod Menu's Mods screen and an actual mod config screen (Iris) from Control's Quick Actions; closing must return cleanly.
- Test OneClient compatibility once its real mod id and API are confirmed (not installed; id `oneclient` still unverified).
- Check malformed `control.json` recovery message in a live client (unit-tested; game test covers normal on-disk config).
- Mouse-only Control Home interactions (row clicks, wheel scrolling, sidebar clicks/hover) beyond keyboard-driven game tests.
- Decide whether Input Scope stays disabled by default after human confirmation.

## Known limitations / follow-ups

- Inspector inspects only the screen open before Control Home, not arbitrary HUD elements. Universal HUD inspection remains a research task.
- Inspector widget list is bounded to 64 widgets and depth 4; deeply nested custom containers may show fewer entries.
- Mod source resolution reports "Not matched to an installed mod" when a class file is not inside a mod origin path (for example some dev/classpath setups or generated classes).
- Input Scope supports only Space (jump) and E (inventory). More actions need verified observation points and tests.
- Mod Menu integration relies on public methods discovered by name via reflection; verified against Mod Menu 17.0.1 in the isolated run, but interactive screen opening is still manual.
- Quick Actions palette lists keybind/mod search results capped at 8 each; add pagination only if needed.
- Hotkey rebinding captures keyboard keys only; rebinding to mouse buttons from Control Home is not supported (vanilla Controls can still assign them and Control will sync the binding on tick).
- Existing `config/control.json` files that store the old default `key.keyboard.o` keep it; rebind in Settings or delete the file for the new `H` default.
- Pack X-Ray prototype handles only simple block path convention and direct model textures; no model-parent/blockstate resolution, caching, overlay labelling or UI (`PACK_XRAY.md`).
- Performance Lab is design-only; no instrumentation or UI yet (`PERFORMANCE_LAB.md`).
- No localization beyond `en_us.json`.
- Dev auth Realms errors and vanilla `Illegal option value 0 for Anisotropic Filtering` appear in offline dev logs; expected and unrelated to Control.

## Deferred scope (later milestones)

- Pack X-Ray UI and model-loader integration; resource-pack override test.
- Performance Lab implementation (opt-in sampler, stats, page, benchmark protocol).
- Placement Spotlight, String Lens, Sound Lab, Pin, Profiles, additional Input Scope actions.
- Velocity optimizer research/implementation (separate project; not started).
- Minecraft 26.x port.
