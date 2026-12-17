# Handoff — Control

Updated: 2026-12-17 by Freebuff (`0.3.6-alpha` candidate from `0.3.5-alpha`, commit `b1dc1f2`)

## Current checkpoint

- Branch `dev`; candidate is **`0.3.6-alpha`** for owner testing. No public release; do not publish or push unless the owner asks.
- Candidate JAR: `build/libs/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`), only JAR in `build/libs`.
- Preserved local JARs (ignored): `artifacts/phase5-0.3.5/control-0.3.5-alpha.jar` (rebuilt from commit `b1dc1f2` after the original build directory was reused; SHA-256 `4849681c69dcf5c0dffb5de2f1bd308beabb8fe9bb643438aa3ec1ad3135774b`), `artifacts/phase5-0.3.4/control-0.3.4-alpha.jar` (rebuilt from commit `9b65da3`; SHA-256 `71cf71ca1a56a225344b933a9b9ee34e45659abd0f2b001fb3879be37ff1b99f`), `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`), `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`), `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`) and `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`).
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry, AI or new required dependencies were added. Owner's personal OneClient installation was not touched by automated runs.

## Completed work (0.3.6-alpha)

### Navigation reorganization

- **Primary sidebar**: six entries (Overview, Tools, Diagnostics, Performance Lab, Settings, About). Tool pages (`Modules`, `Inspector`, `Quick Actions`, `Pack X-Ray`, `Sound`) are reached from Tools, Quick Actions, deep links or optional pinned shortcuts; Tools stays highlighted while a tool page is open.
- **Tools page** (`ControlPage.TOOLS`): six searchable cards (Inspector, Quick Actions, Pack X-Ray, Sound Inspector, Input Scope, Modules) with category/status, wrapped description, icon, star favorite and pin shortcut buttons; `All`/`Favorites N` chips; click/Enter opens; Up/Down selects; Input Scope opens Modules filtered to Input Scope.
- **Favorites and shortcuts**: `favoriteTools` (max 8) and `sidebarShortcuts` (max 4) in config version 3, empty by default; pinned tools appear under **SHORTCUTS** in the sidebar. Invalid/duplicate/over-limit ids are sanitized.
- **Diagnostics**: `RECEIPT` retitled **Diagnostics** with subtitle **Change Receipt and Mod Health**; Change Receipt and Mod Health stay on one page, and Mod Health remains available when Change Receipt is disabled.
- **Preserved routes**: all enum names, `/control open <page>`, existing aliases (`actions`, `xray`, `packxray`, `perf`, `sounds`, `mixer`), Quick Action ids, hotkeys and module flags remain. Added aliases `diagnostics`, `health`, `mod_health`, `modhealth`, `change_receipt`, `home`, `performance_lab`, `sound_inspector`; added `control.open_tools` and `control.open_diagnostics`.
- **Config version 3**: `CURRENT_VERSION = 3`; v1 still enables Sound Inspector without recovery message; v2 preserves explicit module flags including `soundInspectorEnabled = false`; both migrate with empty navigation lists.
- **UI**: code-drawn `TOOLS`, `DIAGNOSTICS`, `STAR`, `PIN` icons; no new mixins, dependencies, networking, framebuffers or per-frame allocations. Docs: `docs/NAVIGATION.md`.

### Tests and verification

- Unit tests: **122 total, 0 failures, 0 errors, 0 skipped** (2 new `ConfigStoreTest` cases for navigation sanitization/null lists; version-2→3 migration covered).
- Clean Fabric Client GameTest: **524 checks passed**, exit 0, **70 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **536 checks passed**, exit 0, **72 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review: Tools default/favorited/pinned/favorites-filter at 427x240, Tools at 640x360/854x480/1280x720, Diagnostics, and compat pinned-shortcut view; shortened Tools subtitle and status labels after narrow-width review.
- Candidate JAR: `build/libs/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`), only JAR in `build/libs`.

## Previous completed work (0.3.5-alpha)

### Next-capability research and selection

- Added `docs/research/2026-12-17-next-capabilities.md`: compares Sound Inspector/Mixer, deeper Inspector, resource diagnostics and configuration tools against community mods and Control's existing tools. Per-sound volume/mute/frequency/profiles are saturated (Enhanced Sound Control, Sound Sculptor, Sound Control, BetterSoundMixer, SoundTweaks, Controllable Sounds); the genuine gap is explaining a sound event's `sounds.json` layers, replaces/appends, winning/missing files and subtitles across the active pack stack, plus a safe vanilla-channel mixer and preview.
- Added `docs/SOUND_INSPECTOR.md` with verified 1.21.11 APIs, bounds, semantics, verification and limitations; updated `docs/research/README.md` and indexes.

### Sound Inspector and mixer

- **Pure resolver** `com.gingewe.control.sound.SoundResolver`: merges all `assets/<namespace>/sounds.json` layers low-to-high priority, appends variants, honors `replace: true` (resets subtitle/variants, sets `replacedEarlier` + note), resolves unqualified names in the `minecraft` namespace to `<ns>:sounds/<path>.ogg`, labels `type: "event"` references, records subtitles and notes for malformed/invalid/truncated data. Bounds: 16 layers, 24 variants, 32 notes. Case-insensitive AND-token `filter`, `qualify` validation.
- **Pure mixer** `com.gingewe.control.sound.SoundMixer`: 5% steps (`STEP = 0.05`), 0–1 clamping, percentage text, vanilla effective volume (`MASTER` = own value; other channels = channel × master).
- **Client service** `SoundInspectorService`: event list = sorted union of `SoundManager.getAvailableSounds()` and `BuiltInRegistries.SOUND_EVENT`; report cache max 64 cleared on resource reload (`clearCache()`/`cacheGeneration()`); uses shared `PackXrayService.packLabels(client)`; reads up to 1 MB per JSON layer; collects winning/shadowed candidates for `sounds.json` and `.ogg` files with missing-file notes; preview via `SoundEvent.createVariableRangeEvent` + `SimpleSoundInstance.forUI(event, 1.0F, 1.0F)` + `SoundManager.play` result; channel volumes via vanilla `OptionInstance.set`, `options.save()`, `SoundManager.refreshCategoryVolume`; translated channel labels with English fallback and short labels for narrow cells; subtitle translation lookup.
- **Module/page wiring**: 7th module `sound_inspector` — **Sound Inspector** (default enabled, not experimental), 10th page `SOUND` (“Sound”, subtitle “Events, packs and mixer”) after Pack X-Ray, `sounds`/`mixer` `fromKey` aliases, `UiDraw.Icon.SOUND`, Quick Action `control.open_sound` (“Open Sound Inspector”).
- **Sound page**: mixer card for all 11 vanilla `SoundSource` channels (two columns at content width ≥250 px, one column below; full translated labels when they fit, short English labels in narrow cells; 17×13 `-`/`+` buttons in 5% steps; percentage text; effective-level bars; `Sound settings` button opens vanilla `SoundOptionsScreen`; note explains channel vs effective volume), searchable event list (6 visible rows, wheel and scrollbar, Up/Down/Enter, default `minecraft:ui.button.click` scrolled into view), selected-event detail card (Event, Registry state, Subtitle translated plus raw key, winning `sounds.json` pack and layers/shadowed packs, preview status, notes, up to 8 variants with resource path or event reference, source pack, vol/pitch/weight/attenuation/stream/preload, winner/shadowed/missing-file state), honest note that playback category is chosen by game code or `/playsound` and preview uses UI + Master, disabled state with direct enable button, and resource-reload reset. All inspection on demand; no new mixins, dependencies, framebuffers or gameplay render work.
- **Config version 2**: `CURRENT_VERSION = 2`, `soundInspectorEnabled = true`; version-1 configs migrate to version 2 with Sound Inspector enabled and no recovery message; explicit `false` in version-2 configs is preserved. Two new `ConfigStoreTest` cases cover both.

### Tests and verification

- Unit tests: **120 total, 0 failures, 0 errors, 0 skipped**. Added `SoundResolverTest` (10 tests), `SoundMixerTest` (4 tests) and 2 `ConfigStoreTest` migration tests.
- Clean Fabric Client GameTest: **479 checks passed**, exit 0, **61 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **491 checks passed**, exit 0, **63 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- GameTest fixture extension: `control-test-override` writes `assets/control_test/sounds.json` (`test.sound` with declared sample fields, unqualified `dig/stone1`, event reference `minecraft:block.stone.break`), declaration-only `assets/control_test/sounds/test/sample.ogg`, and `assets/minecraft/sounds.json` replacing `block.stone.break` with one sample variant. Checks cover the event list, real `SoundManager`, 3 resolved variants, pack labels/winners, replace layer/note, shadowed vanilla candidates, override UI search, cache invalidation on reload, and vanilla restoration/removal after disabling the pack.
- Other new checks: default `soundInspectorEnabled`; module list count 7 and search `insp` matching Inspector and Sound Inspector; SOUND event list/default selection and 11 mixer rows; stone break resolution (registered, subtitle key, 4 variants, vanilla winners); preview via keyboard Enter; Master minus/plus updates value, saves `options.txt` and restores; unknown-event preview rejection; on-disk config includes `soundInspectorEnabled`; SOUND layout captures.
- Reviewed screenshots: `17-home-sound.png`, `17b-home-sound-detail.png`, `17c-home-sound-override.png`, `layout-1280x720-auto-sound.png`, `layout-640x360-auto-sound.png` in clean and compat. Narrow-cell `...` buttons and truncated channel labels were fixed before final verification (17×13 buttons; short labels; 19 px rows so the mixer card fits 427×240).
- Build: `./gradlew build --console=plain` succeeded; only `build/libs/control-0.3.5-alpha.jar` in `build/libs` (SHA-256 `47d821498908abdd952d0e6b74ed9c0ab9fa4b756e1941dc46f3836811abbd49`).
- Docs updated: `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/ARCHITECTURE.md`, `docs/COMPATIBILITY.md`, `docs/ROADMAP.md`, `docs/BACKLOG.md`, `docs/README.md`, `docs/DEVELOPMENT.md`, `docs/SOUND_INSPECTOR.md`, `docs/research/README.md`, `docs/research/2026-12-17-next-capabilities.md`, local `.agents/memory/MEMORY.md`.

### Retained from 0.3.4-alpha (commit `9b65da3`)

- Performance Lab: 10 s / 8192-sample `TimedSampleWindow` live stats with honest `last X s` labels, five cards incl. separate `MINECRAFT NOW` (`1 s counter`), ms graph axis, responsive four-column/stacked comparison, Polydium diagnostics entry, duplicate-start `SessionGuard`, isolated Polydium `1.4.43` lite Vulkan A/B/A overhead measurements (no measurable difference beyond noise).
- Mod Health: expandable `Show all N`/`Show less` findings with wrapped lines and scanner/truncation notes, atomic `ReportSnapshot`, Loader-resolved metadata, installed vs active counts, breaks vs conflicts, async scan.
- Audit/follow-up fixes: comparison display rounding, explicit no-baseline Receipt report, Input Scope live keybind inside open screens, `ModelResolver` declaring-namespace relative textures and depth-boundary cycles, newest-12 session load, Pack X-Ray PNG precheck/no error-preview caching, config/baseline 1 MB backup caps, dynamic heights.
- Owner manual pass (2026-12-17, personal OneClient `1.4.45` + Polydium + Vulkan, `control-0.3.3-alpha.jar`): passed Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export. Personal install untouched by automated runs.

## Decisions

- Do not duplicate per-sound volume/mute/frequency/profiles; keep Sound Inspector read-only plus vanilla channel volume writes only, matching Control's diagnostic identity and requiring no new dependencies or mixins.
- Resolve `sounds.json` layers in the exact stack order returned by `ResourceManager.getResourceStack` (low to high priority) and test against a real override pack to keep the pure resolver aligned with `SoundManager`.
- Show playback-category and preview-channel caveats in the UI; do not guess a category from `sounds.json`.
- Migrate config version 1 → 2 by enabling Sound Inspector without marking the config as recovered; preserve explicit version-2 `false`.
- Keep `0.3.3-alpha` and earlier candidate JARs; archive a 0.3.4 copy rebuilt from commit `9b65da3` because the original `build/libs` JAR was overwritten before archiving. Do not push unless asked.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-17, `0.3.6-alpha` candidate)**: `./gradlew build --console=plain` → **122 unit tests, 0 failures/errors/skipped**; only `control-0.3.6-alpha.jar` in `build/libs` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`); clean GameTest exit 0 (**524 checks, 70 screenshots**); compat GameTest exit 0 (**536 checks, 72 screenshots**); screenshots reviewed in clean and compat; hygiene scan of intended files found no local paths or credential patterns; `git diff --check` clean except the pre-existing `.gitignore` blank-line warning.
- **Owner manual (2026-12-17, `0.3.3-alpha`)**: personal OneClient `1.4.45` + Polydium + Vulkan passed Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export.
- **Not verified**: owner manual pass with `control-0.3.6-alpha.jar` (navigation/Tools/Diagnostics) or `control-0.3.5-alpha.jar` (Sound Inspector); human listening check for preview/channel steps; non-English channel/subtitle labels; interactive VulkanMod UI/gameplay rendering; exact FPS parity at 1500 unlimited; overhead in other scenes/GPUs/modpacks, long sessions or with Control Home open; live Hotwire rebind/voice overlay; manual Input Scope decision; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.3.6-alpha.jar`** (remove old Control JARs, especially any `-sources.jar`): check the six-entry sidebar, Tools search/cards/favorites/pinned shortcuts, Diagnostics grouping, preserved deep links and module toggles, and retained pages from 0.3.5.
2. Owner manual pass with `control-0.3.5-alpha.jar` (or the archived rebuilt copy) for Sound Inspector mixer labels/buttons/note, preview/detail, override pack explanation and mixer persistence; human listening check.
3. Run human checks in `docs/TESTING.md`; real benchmark sessions and broader overhead checks before any performance claim.
4. Owner decisions: whether to publish a release (explicit approval required), whether to push `dev`, and whether to continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev`; do not push unless the owner asks.
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Local `0.3.5-alpha` archive rebuilt from commit `b1dc1f2` at ignored `artifacts/phase5-0.3.5/control-0.3.5-alpha.jar`; `0.3.4-alpha` archive rebuilt from commit `9b65da3` at `artifacts/phase5-0.3.4/control-0.3.4-alpha.jar`; earlier archives remain. `build/libs` holds only `control-0.3.6-alpha.jar`.
