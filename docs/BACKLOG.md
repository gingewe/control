# Backlog

## Current status (0.3.0-alpha)

Automated verification is in place: **75 unit tests**, **368 clean Fabric Client GameTest checks** and **380 compatibility checks** (Sodium, Iris, ImmediatelyFast, Mod Menu) pass; 49/51 screenshots are in local `artifacts/phase4/` (reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto, plus scrolled pages). Isolated production startup verified `control-0.3.0-alpha.jar` in the isolated clean and full OneClient 1.21.11 mod sets (see `TESTING.md`). Input Scope stays experimental and disabled by default; Performance Lab is opt-in and disabled by default. Owner OneClient Vulkan/Polydium visual check with the new JAR remains open.

## Manual follow-ups remaining

- Human visual/interactive pass in a normal client with the built JAR; check external voice overlay/sidebar overlap and real mouse wheel/hover/click interactions.
- Test real OneClient interactive gameplay (F10 and `/control` alongside Hotwire's H, Inspector, all pages) in the owner's own instance; isolated startup is verified.
- Performance Lab real benchmark runs in representative gameplay and noise-floor documentation; no performance claims without measurement.
- Change Receipt with real added/removed/updated mods across a real restart (synthetic diff and setting change verified).
- VulkanMod/Polydium runtime environment checks (not available; research notes only, no claim).
- Real Hotwire keybind rebind interaction in a live client (synthetic conflict and production H-default log verified).
- Decide whether Input Scope stays disabled by default after human confirmation.

## Known limitations / follow-ups

- Inspector inspects only the screen open before Control Home, not arbitrary HUD elements. Universal HUD inspection remains a research task.
- Inspector widget list is bounded to 64 widgets and depth 4; deeply nested custom containers may show fewer entries.
- Mod source resolution reports "Not matched to an installed mod" when a class file is not inside a mod origin path (for example some dev/classpath setups or generated classes).
- Keybind origin resolution uses reliable metadata (`key.<modid>.` prefix or category namespace); unmatched custom entries display Unknown rather than guessing.
- Vanilla debug/spectator keys sharing normal keys are reported as potential (context) overlaps, so a clean vanilla instance shows 14 potential + 1 context-separated and 0 confirmed. This is intentional honesty; the filter cycle lets users view only Confirmed conflicts.
- Input Scope supports only Space (jump) and E (inventory) routes; F/Q are listed as action-only/unobserved. More actions need verified observation points and tests.
- Mod Menu integration relies on public methods discovered by name via reflection; verified against Mod Menu 17.0.1 including real Mods/Iris config screen navigation in the compat GameTest.
- Quick Actions palette lists keybind/mod search results capped at 8 each; Overview search caps actions at 8 and keybinds at 5; add pagination only if needed.
- Hotkey rebinding now captures mouse buttons in Settings and Inspector; `/control` remains the fallback if a key conflicts.
- Existing `config/control.json` files keep stored hotkeys (including legacy H/O); new/default configs use F10; a custom binding in vanilla `options.txt` wins at startup.
- Pack X-Ray resolves blockstate variants, model parent chains and texture variables conservatively; multipart/weighted selection shows one representative part/model with notes. It does not show atlas stitching, animated `.mcmeta` frames, shader overrides or rendered output. Previews are bounded to 4 MB / 512 px with a PNG header check.
- Performance Lab stats are local observations only; no benchmarks or speedups are claimed. Sampling runs only while the module is enabled; frame samples come from `GameRendererMixin` at `GameRenderer.render` HEAD and paused/menu time is skipped (wall-clock elapsed time is reported separately). Live cards/graph intentionally show only the bounded 600-frame/200-tick window; benchmark sessions hold whole-recording stats via a bounded accumulator. No GPU/server-tick/per-mod timing.
- Change Receipt compares supported client options and installed mod metadata only; it does not diagnose crash causes or modify mods/settings.
- About shows Launcher and Modpack as Unknown because Fabric does not expose reliable metadata; no assumed `oneclient` mod id.
- Compatibility caution notes are research-based and version-dependent; VulkanMod/Polydium were not runtime-tested.
- No localization beyond `en_us.json`.
- Dev auth Realms errors and vanilla `Illegal option value 0 for Anisotropic Filtering` appear in offline dev logs; expected and unrelated to Control.
- Hotwire's nested `hotwire-core.jar` language adapter is unavailable on the Loom dev classpath, so Hotwire is verified only in the isolated production OneClient startup; full live interaction remains manual.

## Deferred scope (later milestones)

- Pack X-Ray variant enumeration, transparent-layer fixtures, hidden mod pack descriptions.
- Performance Lab benchmark protocol runs, optional optimizer integration.
- Placement Spotlight, String Lens, Sound Lab, Pin, Profiles (only if differentiated), additional Input Scope actions.
- Swift optimizer research/implementation (separate project; not started; no confirmed bottleneck yet).
- Lens smart-glasses project (separate project; clean-room design only).
- Minecraft 26.x port.
