# Backlog

## Current status (0.3.4-alpha candidate)

Automated verification is in place: **104 unit tests**, **429 clean Fabric Client GameTest checks** and **441 compatibility checks** (Sodium, Iris, ImmediatelyFast, Mod Menu) pass; 56/58 screenshots are in local `artifacts/phase4/` (reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto, plus scrolled pages, responsive comparison at wide/narrow, expandable health findings with notes, complete narrow Receipt footer and graph axis). 0.3.4 adds the 10 s bounded live FPS window with honest measurement-window labels (`last X s`, `1 s counter`, `p99`/`p95 in window`), separate `MINECRAFT NOW` card, Polydium diagnostics entry, ms graph labels, responsive stacked comparison, expandable health findings with scanner notes, and module-audit fixes (comparison display rounding, explicit no-baseline report, Input Scope live keybind, atomic Mod Health snapshot, `ModelResolver` declaring-namespace/depth-boundary cycle, newest-12 session load, Overview refresh, dynamic heights), plus test follow-ups (Pack X-Ray non-PNG fixture GameTest; pure-Java `SessionGuard` duplicate-start unit tests). Owner manual pass on `0.3.3-alpha` (personal OneClient `1.4.45` + Polydium + Vulkan) passed Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export. Isolated production startup verified `control-0.3.3-alpha.jar` in the full OneClient 1.21.11 mod set (408 mods; health probe 149 JARs / 407 mods / 0 errors / 0 warnings); isolated `0.3.4` Polydium `1.4.43` lite Vulkan target reached world/sampling with no Control mixin errors and completed A/B/A overhead probes (no measurable overhead beyond noise). Earlier 0.3.2 startup verified clean Fabric API (49 mods) and VulkanMod `0.6.8+1.21.11` (63 mods); VulkanMod + Polydium failed because Polydium declares a conflict with VulkanMod (see `TESTING.md`). Input Scope stays experimental and disabled by default; Performance Lab is opt-in and disabled by default. Preserved JARs: `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar`, `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar`, `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar`, `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar`. Owner OneClient `1.4.45`/Vulkan visual check with `control-0.3.4-alpha.jar` remains open.

## Manual follow-ups remaining

- Owner visual/interactive pass with `control-0.3.4-alpha.jar` in OneClient `1.4.45`/Vulkan and a normal client; check time-based live FPS vs `MINECRAFT NOW`, ms graph axis, `Show all N`/`Show less` on real Mod Health findings, narrow stacked comparison and scrollbar, Polydium in diagnostics, external voice overlay/sidebar overlap and real mouse wheel/hover/click interactions.
- Test real OneClient interactive gameplay (F10 and `/control` alongside Hotwire's H, Inspector, all pages) in the owner's own instance; isolated startup is verified.
- Performance Lab real benchmark runs in representative gameplay, broader overhead checks (other scenes/GPUs/modpacks, long sessions, Control Home open) and noise-floor documentation; isolated Polydium `1.4.43` lite Vulkan A/B/A measured no overhead beyond noise, but no general performance claim is made.
- Change Receipt with real added/removed/updated mods across a real restart (synthetic diff and setting change verified).
- Interactive VulkanMod UI/gameplay rendering (Control Home, Pack X-Ray previews, Performance Lab) — startup verified in isolation only. Test VulkanMod alone or Polydium without VulkanMod; do not combine VulkanMod + Polydium.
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
- Hotkey rebinding captures mouse buttons in Settings and Inspector; `/control` remains the fallback if a key conflicts.
- Existing `config/control.json` files keep stored hotkeys (including legacy H/O); new/default configs use F10; a custom binding in vanilla `options.txt` wins at startup.
- Pack X-Ray resolves blockstate variants, model parent chains and texture variables conservatively; multipart/weighted selection shows one representative part/model with notes. It does not show atlas stitching, animated `.mcmeta` frames, shader overrides or rendered output. Previews are bounded to 4 MB / 512 px with a PNG IHDR precheck; only successful previews are cached, and a non-PNG fixture GameTest verifies the rejection message and that failures do not enter the cache.
- Performance Lab stats are local observations only; no benchmarks or speedups are claimed. Sampling runs only while the module is enabled; frame samples come from `GameRendererMixin` at `GameRenderer.render` HEAD and paused/menu time is skipped (wall-clock elapsed time is reported separately). Live cards use the bounded 10 s `TimedSampleWindow` (max 8192 samples; at very high FPS it covers less than 10 s and the `AVERAGE FPS` subtext states the actual `last X s` duration) and 200-tick ring; the graph uses bounded 15 s `FrameHistory`; benchmark sessions hold whole-recording stats via a bounded accumulator. `MINECRAFT NOW` is Minecraft's live 1-second FPS counter labeled `1 s counter`, not a per-frame reading; it keeps counting UI frames while Control's sampler pauses on screens. No GPU/server-tick/per-mod timing. Duplicate `startSession` is rejected by pure-Java `SessionGuard` and covered by `SessionGuardTest`. Isolated A/B/A overhead results cover only one high-FPS Polydium Vulkan scenario.
- Change Receipt compares supported client options and installed mod metadata only; it does not diagnose crash causes or modify mods/settings. The Mod folder health scan uses Fabric Loader's resolved metadata for active mods and version predicates; installed JARs that are not loaded are not dependency-verified, nested jar contents are not read directly, resource overlaps may be intentional, and findings do not prove a crash cause.
- About shows Launcher and Modpack as Unknown because Fabric does not expose reliable metadata; no assumed `oneclient` mod id.
- Compatibility caution notes are version-dependent. VulkanMod startup is verified in isolation with `0.6.8+1.21.11`; interactive UI rendering is unverified. Polydium declares a conflict with VulkanMod and the pair failed isolated startup. OneConfig downloads sound assets at startup (third-party behavior; Control adds no networking).
- No localization beyond `en_us.json`.
- Dev auth Realms errors and vanilla `Illegal option value 0 for Anisotropic Filtering` appear in offline dev logs; expected and unrelated to Control.
- Hotwire's nested `hotwire-core.jar` language adapter is unavailable on the Loom dev classpath, so Hotwire is verified only in the isolated production OneClient startup; full live interaction remains manual.
- Control Home render-path allocation reductions were code-reviewed only; no benchmark was run for the open-screen changes.

## Deferred scope (later milestones)

- Mod folder health follow-ups (implemented in 0.3.2 as a bounded read-only scan): optional version-range evaluation and nested-jar scanning only if owner feedback shows a need; no downloads or auto-fixes.
- Pack X-Ray variant enumeration, transparent-layer fixtures, hidden mod pack descriptions.
- Performance Lab benchmark protocol runs, optional optimizer integration.
- Placement Spotlight, String Lens, Sound Lab, Pin, Profiles (only if differentiated), additional Input Scope actions.
- Swift optimizer research/implementation (separate project; not started; no confirmed bottleneck yet).
- Lens smart-glasses project (separate project; clean-room design only).
- Minecraft 26.x port.
