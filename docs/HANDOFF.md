# Handoff — Control

Updated: 2026-12-18 by Freebuff (`0.4.0-alpha` candidate from `0.3.6-alpha`, commit `cb53de8`; repository-readiness pass)

## Current checkpoint

- Branch `dev`; candidate is **`0.4.0-alpha`** for owner testing. No public release; do not publish or push unless the owner asks.
- Candidate JAR: `build/libs/control-0.4.0-alpha.jar` (SHA-256 `ef26b5c7e4a32912a480d1482dc28f456076c78f997ce8384f740492b152b387`), only JAR in `build/libs`.
- Archived previous verified candidate: `artifacts/phase5-0.3.6/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`). Earlier preserved JARs under ignored `artifacts/phase5-0.3.5/`, `phase5-0.3.4/`, `phase5-0.3.3/`, `phase5-0.3.2/`, `phase5-0.3.1/` and `phase4-0.3.0/` remain unchanged.
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry, AI or new required dependencies were added. Owner's personal OneClient installation was not touched by automated runs.

## Completed work (0.4.0-alpha)

### Review and stabilization

- **Shared navigation model**: moved `ControlPage` and added `ToolCatalog` under `src/main/java/com/gingewe/control/navigation/` (pure Java, no Minecraft imports). `ToolCatalog` is the single source for the six Tools cards and ids; `ControlConfig.KNOWN_TOOLS = ToolCatalog.ids()`; UI and tests use the same catalog.
- **Complete command keys**: `/control open` now registers every key from `ControlPage.commandKeys()` (the same map as `fromKey`), fixing missing aliases such as `modhealth`, `performance_lab`, `sound_inspector` and `home`; unit and GameTests assert full key coverage.
- **Explicit toggle results**: `ControlClient.toggleToolFavorite`/`toggleSidebarShortcut` return `ToggleResult` (`ADDED`, `REMOVED`, `LIMIT_REACHED`, `IGNORED`). Pin limit rejection gives clear narrow-safe feedback `Shortcut limit: 4 max.`; rejected actions do not save or silently drop.
- **Diagnostics grouping**: Change Receipt renders completely before the Mod Health card; `receiptDetailsBottom`/`modHealthCardTop` expose the separation. Mod Health stays below the disabled Change Receipt card when Change Receipt is off. Health scan/copy/expand controls remain reachable by scrolling at 427x240.
- **Tools keyboard scrolling**: Up/Down scrolls the selected card into the visible body; moving to row 0 resets `pageScroll = 0`; selected/favorite/pin bounds reset when scrolled out of view.
- **Narrow-width UX**: progressive sidebar labels (`Performance Lab` → `Performance` → `Perf`; `Diagnostics` → `Diag`; compact Home/Set only when needed); Tools toolbar hint wraps to a second line (height 34 → 44) instead of disappearing; pin feedback fits the header.
- **Migration persistence**: `ConfigStore.LoadResult` reports `migrated`; `ControlClient.onInitializeClient` saves a migrated, non-recovered config immediately instead of waiting for a later settings save. Recovery behavior unchanged.
- **Allocation cleanup**: sidebar shortcut list, Tools favorites label and tool status labels cached in `refreshCaches()`; `ModuleRegistry.size()` avoids copying the module list per frame.
- Preserved 0.3.6 navigation/page behavior, 0.3.5 Sound Inspector/mixer, 0.3.4 Performance Lab/Health, config version 3, hotkeys, deep links, Quick Actions and module settings. Input Scope experimental/off by default; Performance Lab opt-in; disabled modules do no background work.

### Tests and verification

- Unit tests: **127 total, 0 failures, 0 errors, 0 skipped** (23 classes). Added `ControlPageTest` (3) and `ToolCatalogTest` (2); `ConfigStoreTest` now asserts the `migrated()` flag (15 tests total).
- Clean Fabric Client GameTest: **539 checks passed**, exit 0, **72 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **551 checks passed**, exit 0, **74 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (clean and compat): Tools default/favorited/pinned/favorites-filter/shortcut-limit at 427x240, 640x360/1280x720 layouts, Diagnostics and health views. Fixed after review: sidebar showed `Perf` at 427 px (now `Performance`), pin limit text truncated (now fits), Tools hint disappeared at narrow widths (now second line). Re-verified in both reruns.
- Build: `./gradlew build --console=plain` succeeded; only `build/libs/control-0.4.0-alpha.jar` in `build/libs` (SHA-256 `ef26b5c7e4a32912a480d1482dc28f456076c78f997ce8384f740492b152b387`).
- Overhead check on the final 0.4.0 JAR: isolated Polydium `1.4.43` lite Vulkan target, external `WorldRenderEvents.END_MAIN` probe, 3 × 7 alternating phases + 2 × 4 no-Control phases (details in `docs/PERFORMANCE_LAB.md` / `CHANGELOG.md`). Median avg FPS: no Control 5260.8, all modules off 5169.9 (−1.73%), default idle 5348.1 (+1.66%), Performance Lab active 5402.7 (+2.70%); all differences inside run-to-run spread and low-sample noise. **No measurable overhead detected; no speedup claimed.**
- Docs updated: `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/NAVIGATION.md`, `docs/ARCHITECTURE.md`, `docs/COMPATIBILITY.md`, `docs/ROADMAP.md`, `docs/BACKLOG.md`, `docs/DEVELOPMENT.md`, `docs/README.md`, `docs/MOD_HEALTH.md`, `docs/PERFORMANCE_LAB.md`, local `.agents/memory/MEMORY.md`.

### Repository readiness (2026-12-18)

- Added the concise owner testing checklist for OneClient, Polydium/Vulkan and normal Fabric clients to `docs/TESTING.md`; linked from `README.md` and `docs/README.md`.
- Pinned Gradle 9.8.2 distribution SHA-256 `21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607` in `gradle/wrapper/gradle-wrapper.properties` (official `services.gradle.org` checksum). Actions stay SHA-pinned; dependency versions are fixed.
- Fixed stale docs: `docs/DEVELOPMENT.md` CI test count and CI description, `docs/research/README.md` candidate version, local hostname removed from `docs/TOOLING.md`.
- Verified 63 relative Markdown links in 30 Markdown files; tracked-file path and credential scans clean; archived 0.2.0-0.3.6 JAR hashes match records; `build/libs/control-0.4.0-alpha.jar` unchanged. Inspected the owner's unstaged `.gitignore` change (`!tools/runpod/.env.example`) and untracked `tools/runpod/` files; left untouched and unstaged.
- Re-ran `./gradlew build --console=plain`: 127 unit tests pass; only `build/libs/control-0.4.0-alpha.jar` present.

## Retained from 0.3.6-alpha (commit `cb53de8`)

- Six-entry primary sidebar (Overview, Tools, Diagnostics, Performance Lab, Settings, About); central Tools page with six searchable cards (Inspector, Quick Actions, Pack X-Ray, Sound Inspector, Input Scope, Modules), `All`/`Favorites N` chips, star favorites (max 8) and optional pinned sidebar shortcuts (max 4) under **SHORTCUTS**; Diagnostics groups Change Receipt and Mod Health; preserved pages, aliases, Quick Action ids, hotkeys and module settings; config version 3 (`favoriteTools`, `sidebarShortcuts`) with v1/v2 migration.
- 0.3.5 Sound Inspector and vanilla channel mixer: `sound_inspector` module (default enabled), page `SOUND`, pure `SoundResolver`/`SoundMixer`, `SoundInspectorService`, event detail, preview via UI + Master, 11-channel 5% mixer saved to `options.txt`, override-pack GameTest.
- 0.3.4 Performance Lab/Health retained: `TimedSampleWindow` (10 s/8192), separate `MINECRAFT NOW` card, honest `last X s` labels, `FrameHistory` 15 s, ms axis, responsive comparison, expandable Mod Health findings with scanner notes and atomic `ReportSnapshot`; prior audit fixes (Pack X-Ray PNG precheck/no error-preview caching, config/baseline 1 MB backup caps, Input Scope live keybind, ModelResolver namespace/depth-cycle, newest-12 sessions, `SessionGuard`).
- 0.3.1/0.3.0 retained: Core Cube branding and mod icon, graphite redesign, Pack X-Ray `blit` UV fix with rendered four-color pixel test, `GameRendererMixin`, `SampleAccumulator`, search-focus fixes.
- Owner manual pass (2026-12-17, `control-0.3.3-alpha.jar`, personal OneClient `1.4.45` + Polydium + Vulkan): Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export passed. Personal install untouched.

## Decisions

- Keep the six-entry primary sidebar and central Tools model; share page/tool metadata in pure Java under `navigation/`.
- Keep Diagnostics as one scrollable page with the complete Change Receipt section before Mod Health; rely on scrolling at narrow heights and test reachability.
- Keep feedback messages short enough for the narrow header instead of adding extra popups.
- Persist migrated configs immediately when migration succeeds without recovery.
- Archive the verified 0.3.6 candidate JAR before replacing `build/libs`; keep the final 0.4.0 JAR as the only JAR there. Do not push unless asked.
- No new mixins, dependencies, networking or framebuffers; Input Scope stays experimental/off; Performance Lab stays opt-in.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-17, final `0.4.0-alpha` candidate)**: `./gradlew build --console=plain` → **127 unit tests, 0 failures/errors/skipped**; only `control-0.4.0-alpha.jar` in `build/libs` (SHA-256 `ef26b5c7e4a32912a480d1482dc28f456076c78f997ce8384f740492b152b387`); clean GameTest exit 0 (**539 checks, 72 screenshots**); compat GameTest exit 0 (**551 checks, 74 screenshots**); screenshots reviewed in clean and compat; 0.4.0 JAR overhead check completed with no measurable difference beyond noise.
- **Owner manual (2026-12-17, `0.3.3-alpha`)**: personal OneClient `1.4.45` + Polydium + Vulkan passed Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export.
- **Not verified**: owner manual pass with `control-0.4.0-alpha.jar` (or archived `0.3.6-alpha`/`0.3.5-alpha`); isolated production startup with the 0.4.0 JAR; human listening check for Sound Inspector; non-English labels; interactive VulkanMod UI/gameplay rendering; exact FPS parity at 1500 unlimited; overhead in other scenes/GPUs/modpacks, long sessions or Control Home open; live Hotwire rebind/voice overlay; manual Input Scope decision; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.4.0-alpha.jar`** (remove old Control JARs, especially any `-sources.jar`): follow the concise owner testing checklist in `docs/TESTING.md` (OneClient, Polydium/Vulkan, normal Fabric).
2. If needed, run the isolated production startup check with the 0.4.0 JAR in clean Fabric, OneClient mod set and VulkanMod (never the owner's personal install).
3. Owner manual pass for Sound Inspector preview/channel listening and prior 0.3.6/0.3.5 checks; complete items in `docs/TESTING.md`.
4. Owner decisions: whether to publish a release (explicit approval required), whether to push `dev`, and whether to continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev`; do not push unless the owner asks.
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Verified 0.3.6 archive at ignored `artifacts/phase5-0.3.6/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`); `build/libs` holds only `control-0.4.0-alpha.jar`.
