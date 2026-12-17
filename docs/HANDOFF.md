# Handoff — Control

Updated: 2026-12-17 by Freebuff (`0.3.4-alpha` candidate from `0.3.3-alpha`, commit `16293a1`)

## Current checkpoint

- Branch `dev`; candidate is **`0.3.4-alpha`** for owner testing. No public release; do not publish or push unless the owner asks.
- Candidate JAR: `build/libs/control-0.3.4-alpha.jar` (SHA-256 `0f101f985e41e2bfdadb0255babcf2c2a8b4cddc34d4b794da5cadeb4a7873e9`), only JAR in `build/libs`.
- Preserved local JARs (ignored): `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`), `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`), `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`) and `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`).
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry, AI or new required dependencies were added. Owner's personal OneClient installation was not touched by automated runs.

## Owner manual result (0.3.3-alpha, personal OneClient `1.4.45` + Polydium + Vulkan)

- Passed: **Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export**.
- Mod Health on the real personal install: **145 JARs installed, 405 loaded mods, 0 errors, 0 warnings, 3 informational resource overlaps**.
- The `0.3.4-alpha` candidate keeps all `0.3.3-alpha` fixes and adds the improvements below; owner testing of `0.3.4-alpha` itself is still open.

## Completed work (0.3.4-alpha)

### Performance Lab

- **Time-based live FPS statistics**: new pure-Java `TimedSampleWindow` (10 s window, bounded at 8192 samples) replaces the fixed 600-frame live ring, which covered only ~0.3 s at 2000 FPS. At low/moderate FPS it covers ~10 s; at ~5000 FPS it holds ~1.6 s of samples. `PerformanceLabService` uses `LIVE_WINDOW_SECONDS = 10.0` and `LIVE_MAX_SAMPLES = TimedSampleWindow.MAX_SAMPLES`; `FrameStats.from(TimedSampleWindow)` builds the live cards. Tick timing keeps the 200-tick ring; the graph keeps the 15 s `FrameHistory` (60 × 250 ms worst-frame buckets).
- **Minecraft Now card and honest measurement windows**: five cards — `AVERAGE FPS` (subtext shows the actual measured window from `FrameStats.windowSeconds()`: `last 10 s`, `last 5.9 s`, `last 0.54 s`, or `no samples yet`), `MINECRAFT NOW` (`Minecraft.getFps()`, `1 s counter`), `1% LOW` (`p99 in window`), `5% LOW` (`p95 in window`), `JVM MEMORY` — with responsive 5/3/2-column packing. Measurement notes explain the 10 s / 8192-sample cap and that Minecraft's 1 s counter counts UI frames while Control pauses its sampler on screens. Overview shows `avg, last X s` (or `recording avg`) and refreshes while open. Average FPS is measured by Control; Minecraft's live 1-second counter is shown separately.
- **Frame-time graph**: millisecond y-axis labels (`0 ms`, mid, top; scale = worst frame or at least 33.333 ms) with reserved label width and exposed top/mid label fields for tests.
- **Responsive comparison table**: four-column table (`Metric`/`A`/`B`/`Delta`) when content width is at least 300 px; stacked two-line rows below 300 px (for example 854×480 at GUI scale 2). Scrollbar metrics (`scrollbarVisible`, `scrollbarThumbY/H`, `scrollbarTrackY/H`) are tracked for verification.
- **Polydium diagnostic support**: pure-Java `OptimizationModCatalog` includes `polydium` → `Polydium`; `EnvironmentInfo.optimizationMods()` uses it. Unit tested.

### Mod Health

- Truncated findings show `Show all N` / `Show less`; expanded findings wrap up to 12 lines each, increase page scroll content, and can be scrolled. Expansion resets when a new report arrives or a scan starts. The card shows scanner notes (up to four wrapped lines plus a marker when more notes are in the copied report), including truncation and nested-jar notes.

### Confirmed defect fixes (module audit)

- **Comparison display rounding**: `BenchmarkComparison` uses display-rounded values for delta, sign, color state and `changed()`, so `0.0` rows are never colored as changed; zero renders unsigned.
- **No-baseline Change Receipt**: `ReceiptDiff` emits an explicit report (`Baseline saved: none`, no diff sections); `ChangeReceiptService` returns an empty diff; support report copy says no baseline is saved yet and the copy action gives honest feedback.
- **Input Scope cached key**: removed the stale cached key in `ControlClient`; the screen key handler parses the current saved mapping each press, so rebinding to `K` while an inventory screen is open arms from `K` immediately (verified with config sync and restore to `I`).
- **Mod Health atomic snapshot and limits**: `ModHealthService` exposes an immutable atomic `ReportSnapshot`; pre-caps removed so scanner truncation notes reach the UI; provided-alias truncation reported; scanner notes stored/rendered with dynamic heights; expansion resets on new report/version and scan start.
- **Pack X-Ray model resolution**: relative textures resolve against the declaring model namespace; cycles reaching the depth boundary report a cycle note rather than a depth-limit note.
- **SessionStore load**: keeps the newest 12 sessions instead of the oldest 12.
- **Layout**: dynamic heights/wrapping for Mod Health description/notes, graph note, benchmark controls/status, measurement notes and limits, disabled pages, recovery/no-baseline/non-causal Receipt notes, diagnostics and Pack X-Ray info/empty-texture cards; Overview performance card updates live.

### Overhead A/B/A measurements (isolated Polydium lite Vulkan)

- Isolated production client: Polydium `1.4.43` Vulkan lite set (Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, AsyncLogger `2.2.3`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, Fabric API, Control `0.3.4` code) on NVIDIA GTX 1660 SUPER Vulkan, Java 21, 854×480, FPS limit setting 1500 effectively uncapped, fixed copied test world, screen closed. External probe used `WorldRenderEvents.END_MAIN` raw frame intervals (independent of Control), 1.2 s warmup + 4.0 s measure per phase.
- States: `OFF` (all Control modules disabled), `DEFAULT_IDLE` (Inspector/Quick Actions/Pack X-Ray/Change Receipt enabled, Performance Lab off), `PERFLAB` (same + Performance Lab active), plus separate no-Control baseline runs. 3 runs × 7 phases A/B/C/A/B/C/A (9 OFF, 6 DEFAULT_IDLE, 6 PERFLAB phases); 2 runs × 4 no-Control phases (8 phases).
- Medians (phase range in parentheses): no-Control **4755.6 FPS** avg (4493.3–4970.8), 0.2105 ms mean frame (0.2012–0.2226), 0.3147 ms p95, 2275.5 FPS 1% low; all modules off **4648.5 FPS** (4236.1–4918.8), 0.2151 ms (0.2033–0.2361), 0.3222 ms p95, 2209.0 FPS 1% low; default idle **4798.8 FPS** (4236.4–5043.3), 0.2085 ms (0.1983–0.2360), 0.3165 ms p95, 2233.1 FPS 1% low; Performance Lab active **4701.8 FPS** (4625.4–5056.8), 0.2127 ms (0.1978–0.2162), 0.3124 ms p95, 2208.7 FPS 1% low.
- Differences vs no-Control: all-off −2.25% median avg FPS (+0.0046 ms mean), default idle +0.91% (−0.0020 ms), Performance Lab active −1.13% (+0.0023 ms); Performance Lab vs all-off +1.14% (−0.0024 ms). All differences are inside the run-to-run phase spread. **No measurable Control overhead detected in this scenario**; no FPS improvement is claimed.

### Tests and docs

- Unit tests: **104 tests, 0 failures/errors/skipped** (`SessionGuardTest` 4, `ModHealthScannerTest` 10, `ModelResolverTest` 9, `ReceiptDiffTest` 9, `PerformanceStatsTest` 8, `TimedSampleWindowTest` 4, `OptimizationModCatalogTest` 1; audit/follow-up additions cover comparison display rounding, newest-12 session load, no-baseline report, declaring-namespace relative texture/cycle at depth boundary, snapshot truncation notes and the duplicate-start guard).
- Clean Fabric Client GameTest: **429 checks passed**, exit 0, 56 screenshots in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **441 checks passed**, exit 0, 58 screenshots in local `artifacts/phase4/compat-screenshots/`.
- New GameTest checks: honest card labels from `windowSeconds()`, comparison display-rounding agreement, explicit no-baseline report/copy, nested-jar health scan notes, expanded-health reset on a new report, Input Scope rebind while an inventory screen is open, Pack X-Ray non-PNG fixture rejection with unchanged cache size and repeat error, plus the earlier five-card, ms graph labels, wide four-column/narrow stacked comparison, mouse-wheel scrolling/clamping, scrollbar visibility/thumb movement/track bounds and Mod Health expand/collapse checks.
- Test follow-ups: custom override pack defines `control_test:bad_fixture` with a non-PNG `.png`; GameTest checks the winning candidate resolves, preview returns `Texture preview requires a PNG file.` before decode, the failure is not cached and repeats without eviction. `PerformanceLabService` now uses pure-Java `SessionGuard`; `SessionGuardTest` verifies inactive and duplicate starts are rejected without clearing an active recording, stop permits restart, and deactivation clears recording state.
- Reviewed screenshots: `11-home-performance.png` (`last 5.9 s`, `1 s counter`, `p99 in window`/`p95 in window`), `11h-home-performance-graph-axis.png` (`last 0.54 s`, `33 ms`/`17 ms`/`0 ms`), `11f-home-performance-comparison-wide.png`, `11g-home-performance-comparison-narrow.png`, `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png`, `12d-home-receipt-health-expanded-lower.png` (notes visible), `12e-home-receipt-narrow-bottom.png` (complete footer).
- Docs updated: `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/MOD_HEALTH.md`, `docs/PERFORMANCE_LAB.md`, `docs/COMPATIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/BACKLOG.md`, `docs/ROADMAP.md`, `docs/README.md`, `docs/DEVELOPMENT.md`, local `.agents/memory/MEMORY.md`.

## Decisions

- Replace the live 600-frame ring with `TimedSampleWindow` (10 s, max 8192) so live FPS is time-based without unbounded memory; keep the 15 s worst-frame graph and 200-tick ring.
- Show `Minecraft.getFps()` separately as `MINECRAFT NOW`; label it `1 s counter` and keep Control's measured average distinct. Label average/low cards from the actual measurement window (`last X s`, `p99 in window`, `p95 in window`) instead of claiming a fixed 10 s window or calling Minecraft's 1 s counter instantaneous.
- Keep the comparison table four-column at ≥300 px and stack rows below; compute delta/color from display-rounded values; verify both layouts and scrollbar behavior in GameTest.
- Keep Mod Health findings expandable in place with wrapped lines; reset expansion on new report/scan; surface scanner/truncation notes; expose an atomic snapshot; no new page/module.
- Keep a no-baseline Receipt explicit rather than showing empty diff sections; read Input Scope's current binding live in open screens; resolve Pack X-Ray relative textures in the declaring namespace and report cycles at the depth boundary; load newest 12 sessions; use dynamic heights for wrapped notes.
- Keep Control's no-network/no-telemetry model and existing modules; no new mixins, required dependencies or major features.
- Preserve `0.3.3-alpha` and earlier candidate JARs; produce `0.3.4-alpha` separately. Do not push unless asked.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-17, `0.3.4-alpha` candidate)**: `./gradlew build --console=plain` → **104 unit tests, 0 failures/errors/skipped**; only `control-0.3.4-alpha.jar` in `build/libs` (SHA-256 `0f101f985e41e2bfdadb0255babcf2c2a8b4cddc34d4b794da5cadeb4a7873e9`); clean GameTest exit 0 (**429 checks, 56 screenshots**); compat GameTest exit 0 (**441 checks, 58 screenshots**); isolated Polydium `1.4.43` lite Vulkan A/B/A overhead probes completed (results above); FPS parity GameTest passed (clean 30 vs 29.96, uncapped 2144 vs 1960.93 with 4986 samples; compat 30 vs 29.98, uncapped 1587 vs 1525.07 with 3878 samples); reviewed screenshots confirmed honest labels, health notes and complete narrow Receipt footer; hygiene scan of intended files found no local paths or credential patterns; `git diff --check` clean except pre-existing `.gitignore` blank-line warning.
- **Owner manual (2026-12-17, `0.3.3-alpha`)**: personal OneClient `1.4.45` + Polydium + Vulkan passed Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export.
- **Not verified**: owner manual pass with `control-0.3.4-alpha.jar`; interactive VulkanMod UI/gameplay rendering; exact FPS parity at 1500 unlimited; overhead in other scenes/GPUs/modpacks, long sessions or with Control Home open; live Hotwire rebind/voice overlay; manual Input Scope decision; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.3.4-alpha.jar`** (remove old Control JARs, especially any `-sources.jar`): check live cards (`AVERAGE FPS` with `last X s` vs `MINECRAFT NOW` `1 s counter`, lows `p99`/`p95 in window`), ms graph axis, Mod Health `Show all N`/`Show less` and scan notes, narrow comparison layout and scrollbar, Polydium listed in diagnostics, and retained Pack X-Ray/Change Receipt/benchmark/A-B/export behavior.
2. Run human checks in `docs/TESTING.md`; real benchmark sessions and broader overhead checks before any performance claim.
3. Owner decisions: whether to publish a release (explicit approval required), whether to push `dev`, and whether to continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev`; do not push unless the owner asks.
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Local 0.3.3 JAR archived at ignored `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar`; earlier archives remain. `build/libs` holds only `control-0.3.4-alpha.jar`.
- Local parity/health/overhead runners and probes live under ignored `build/tmp/` and `build/run/productionTest/`; they are not tracked.
