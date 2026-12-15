# Backlog

## Current status (0.2.0-alpha)

Automated verification is in place: 52 unit tests, 285 clean Fabric Client GameTest checks and 288 compatibility checks (Sodium, Iris, ImmediatelyFast, Mod Menu) pass; 38 screenshots per run are in local `artifacts/phase4/` (reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto). Isolated production startup verified `control-0.2.0-alpha.jar` clean (49 mods) and with the full OneClient 1.21.11 mod set (408 loaded mods, including Hotwire and OneConfig). Input Scope stays experimental and disabled by default; Performance Lab is opt-in and disabled by default.

## Manual follow-ups remaining

- Human visual/interactive pass in a normal client with the built JAR; check external voice overlay/sidebar overlap and real mouse wheel/hover interactions.
- Open Mod Menu's Mods screen and an actual mod config screen (Iris) from Control's Quick Actions; closing must return cleanly.
- Test real OneClient interactive gameplay (keybinds alongside Hotwire, `/control` opening, all pages) in the owner's own instance; isolated startup is verified.
- Pack X-Ray with a custom resource pack that overrides models/textures, plus complex/multipart block visual checks.
- Performance Lab real benchmark runs in representative gameplay; no performance claims without measurement.
- Change Receipt with real added/removed/updated mods across a restart.
- Vulkan environment checks (not available; no claim made).
- Check malformed `control.json` recovery message in a live client (unit-tested; game test covers normal on-disk config).
- Decide whether Input Scope stays disabled by default after human confirmation.

## Known limitations / follow-ups

- Inspector inspects only the screen open before Control Home, not arbitrary HUD elements. Universal HUD inspection remains a research task.
- Inspector widget list is bounded to 64 widgets and depth 4; deeply nested custom containers may show fewer entries.
- Mod source resolution reports "Not matched to an installed mod" when a class file is not inside a mod origin path (for example some dev/classpath setups or generated classes).
- Keybind origin resolution uses reliable metadata (`key.<modid>.` prefix or category namespace); unmatched custom entries display Unknown rather than guessing.
- Vanilla debug/spectator keys sharing normal keys are reported as potential (context) overlaps, so a clean vanilla instance shows 14 potential + 1 context-separated and 0 confirmed. This is intentional honesty; the filter cycle lets users view only Confirmed conflicts.
- Input Scope supports only Space (jump) and E (inventory) routes; F/Q are listed as action-only/unobserved. More actions need verified observation points and tests.
- Mod Menu integration relies on public methods discovered by name via reflection; verified against Mod Menu 17.0.1 in the isolated run, but interactive screen opening is still manual.
- Quick Actions palette lists keybind/mod search results capped at 8 each; Overview search caps actions at 8 and keybinds at 5; add pagination only if needed.
- Hotkey rebinding captures keyboard keys only; mouse buttons can still be assigned in vanilla Controls and Control syncs the binding on tick. `/control` is the fallback if a key conflicts.
- Existing `config/control.json` files keep stored hotkeys (including legacy H/O); new/default configs use F10.
- Pack X-Ray resolves blockstate variants, model parent chains and texture variables conservatively; complex/multipart, weighted or incomplete models may show notes instead of full resolution. It does not show atlas stitching, animated `.mcmeta` frames, shader overrides or rendered output. Previews are bounded to 4 MB/2048 px PNGs.
- Performance Lab stats are local observations only; no benchmarks or speedups are claimed. Sampling runs only while the module is enabled; frame samples come from the HUD render callback.
- Change Receipt compares supported client options and installed mod metadata only; it does not diagnose crash causes or modify mods/settings.
- About shows Launcher and Modpack as Unknown because Fabric does not expose reliable metadata; no assumed `oneclient` mod id.
- No localization beyond `en_us.json`.
- Dev auth Realms errors and vanilla `Illegal option value 0 for Anisotropic Filtering` appear in offline dev logs; expected and unrelated to Control.

## Deferred scope (later milestones)

- Pack X-Ray custom pack override test and richer complex model coverage.
- Performance Lab benchmark protocol runs, optional optimizer integration.
- Placement Spotlight, String Lens, Sound Lab, Pin, Profiles, additional Input Scope actions.
- Velocity optimizer research/implementation (separate project; not started).
- Minecraft 26.x port.
