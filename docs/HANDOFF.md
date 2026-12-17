# Handoff — Control

Updated: 2026-12-17 by Freebuff (`0.3.3-alpha` candidate from `0.3.2-alpha`, commit `805b912`)

## Current checkpoint

- Branch `dev`; candidate is **`0.3.3-alpha`** for owner testing. No public release.
- Preserved JARs (local, ignored): `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`), `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`) and `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`). Candidate JAR: `build/libs/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`), only JAR in `build/libs`.
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry or AI was added. Owner's personal OneClient installation was not touched.

## Completed work (0.3.3-alpha)

### Mod Health false-positive fixes

- Rewrote the scan around Fabric Loader's resolved metadata: `ModHealthService` builds a sanitized `ModHealthSnapshot` from `FabricLoader.getAllMods()` (nested jar mods, `provides` aliases, built-in modules, and Loader-evaluated `ModDependency.matches` version predicates). The pure-Java `ModHealthScanner` still reads top-level `mods/*.jar` metadata and ZIP entries for file checks.
- Installed files and actively loaded mods are counted separately (`jarsScanned` vs `activeMods`, plus `nestedMods` and `builtinMods`). Installed JARs that are not loaded in this session get an INFO "not loaded in this session" note and are not dependency-verified; they are not reported as confirmed failures.
- `BREAKS` with a matching installed version is an ERROR; reciprocal declarations are deduplicated as "Mutual declared break". `CONFLICTS` is an INFO soft note ("Fabric Loader does not block loading"); reciprocal declarations are deduplicated as "Mutual declared conflict". Non-matching version ranges produce no issue.
- Resource overlaps are INFO ("usually harmless", resolved by mod order). Malformed archives (including `ZipError`) are handled as bounded errors. Scan limits: 512 JARs, 256 KB metadata, 20,000 entries/JAR, 50,000 resource paths, 200 issues, 40 resource overlaps, 4096 resolved mods, 128 dependencies/mod, 20,000 dependency checks, 64 provides/mod, 32 mixin checks.
- Scan runs asynchronously on a single daemon worker (`Control-ModHealth`); the latest result survives page switches and screen reopen until the client stops.
- Real isolated OneClient health verification (temporary probe mod, local isolated copy; personal install untouched): full OneClient set with Control `0.3.3-alpha` + probe reported **149 JARs installed, 407 mods loaded, 0 errors, 0 warnings**, 2 INFO resource overlaps (`respackopts`/`modmenu`, `shieldstatus`/`shieldfixes`); full OneClient startup `STARTUP_OK`; Vulkan confirmed on NVIDIA GTX 1660 SUPER.

### Performance Lab graph, FPS parity and UI

- Added bounded time-based `FrameHistory`: 60 buckets × 250 ms = 15 s, keeping the worst frame per bucket so spikes stay visible at very high FPS. Graph label is `Last 15 s`; live cards remain the 600-frame / 200-tick rings.
- FPS parity GameTest compares `PerformanceLabService.frameStats().avgFps()` with `Minecraft.getFps()` after `resetWindow()` at FPS limit 30 and 260; both pass in clean and compat runs.
- Isolated Polydium `1.4.43` Vulkan (lite mod set, local isolated run; owner OneClient `1.4.45` untouched): capped 30 → Minecraft 30, Control 30.07; uncapped 260 → Minecraft 260, Control 260.0004; uncapped 1500 → Minecraft 5346, Control 5058.57 after settling (mid-run 4047 vs 4785). At 1500 unlimited both report thousands of FPS; the remaining difference is the 600-frame live window versus Minecraft's 1-second counter. Full OneClient set run2: capped 30 → 30 vs 30.31; uncapped 260 → 260 vs 258.07; uncapped 1500 → 1941 vs 2804.95 (not settled).
- Comparison card now shows `A: <label> B: <label>`, `Metric`/`A`/`B`/`Delta` headers, compact metric names (`Avg FPS`, `1% low FPS`, `5% low FPS`, `Mean frame`, `95th pct`, `Spike rate`, `Avg tick`), dynamic widths that subtract `maxBefore`, shorter non-causal footnote and fixed height padding. Mod Health summary wraps up to 2 lines. A/B buttons are 18×16 with a 6 px gap. Removed duplicate JVM text and the old graph window label.

### Tests and docs

- Unit tests: **89 tests, 0 failures/errors/skipped** (`ModHealthScannerTest` 9, `FrameHistoryTest` 3, `PerformanceStatsTest` 6, plus existing suites).
- Clean Fabric Client GameTest: **384 checks passed**, exit 0, 50 screenshots in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **396 checks passed**, exit 0, 52 screenshots in local `artifacts/phase4/compat-screenshots/`.
- Reviewed updated screenshots `11a-home-performance-comparison.png`, `12d-home-receipt-health.png`, `11-home-performance.png`, `11b-home-performance-sessions.png`: comparison columns/labels align without overlap, Mod Health summary wraps cleanly, A/B buttons are separated, graph shows `Last 15 s`.
- Updated `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/MOD_HEALTH.md`, `docs/PERFORMANCE_LAB.md`, `docs/COMPATIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/BACKLOG.md`, `docs/ROADMAP.md`, `docs/README.md`, `docs/DEVELOPMENT.md`, local `.agents/memory/MEMORY.md`.

## Decisions

- Keep Mod Health inside Change Receipt (no new page/module); use Loader-resolved metadata for dependency truth and keep the pure-Java scanner for file/metadata checks.
- Keep live Performance Lab cards on the 600-frame / 200-tick rings; use time-based `FrameHistory` only for the graph. Do not claim exact parity at 1500 unlimited beyond the measured short-window variance.
- Keep Control's no-network/no-telemetry model; no new mixins, no new required dependencies, no new major features before owner feedback.
- Preserve 0.3.2-alpha, 0.3.1-alpha and 0.3.0-alpha JARs for owner testing; produce 0.3.3-alpha as a separate candidate.
- Do not push unless the owner asks; commit verified changes to `dev`.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-17, final candidate)**: `./gradlew build --console=plain` → **89 unit tests, 0 failures/errors/skipped**; only `control-0.3.3-alpha.jar` in `build/libs`; clean GameTest exit 0 (**384 checks, 50 screenshots**); compat GameTest exit 0 (**396 checks, 52 screenshots**); isolated full OneClient health scan 149 JARs / 407 mods / 0 errors / 0 warnings; full OneClient startup `STARTUP_OK`; isolated Polydium `1.4.43` Vulkan parity at 30 and 260 FPS; hygiene scan of intended files found no local paths or credential patterns; `git diff --check` clean except pre-existing `.gitignore` blank-line warning.
- **Not verified**: owner manual pass with `control-0.3.3-alpha.jar` in personal OneClient `1.4.45`/Vulkan; exact FPS parity at 1500 unlimited (short-window variance measured); interactive VulkanMod UI/gameplay rendering; real gameplay benchmark noise floor/FPS gains; live Hotwire rebind/voice overlay; manual Input Scope decision; Figma workflow; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.3.3-alpha.jar`** (remove old Control JARs, especially `-sources.jar`): check Mod Health on the real OneClient `1.4.45`/Vulkan install (expect 0 errors/0 warnings and only informational notes), Performance Lab graph at high FPS, capped/uncapped FPS parity, comparison layout, Pack X-Ray previews, Change Receipt, diagnostic export and full-session benchmark recording.
2. Run human checks in `docs/TESTING.md`; real benchmark sessions before any performance claim.
3. Owner decisions: whether to publish a release (requires explicit approval), whether to push `dev`, and whether to continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev`; do not push unless the owner asks.
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Local 0.3.2 JAR archived at ignored `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar`; 0.3.1 at `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar`; 0.3.0 at `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar`; `build/libs` holds only `control-0.3.3-alpha.jar`.
- Local parity/health runners and probe live under ignored `build/tmp/` and `build/run/productionTest/`; they are not tracked.
