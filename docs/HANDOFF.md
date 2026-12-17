# Handoff — Control

Updated: 2026-12-17 by Freebuff (`0.3.4-alpha` candidate from `0.3.3-alpha`, commit `16293a1`)

## Current checkpoint

- Branch `dev`; candidate is **`0.3.4-alpha`** for owner testing. No public release; do not publish or push unless the owner asks.
- Candidate JAR: `build/libs/control-0.3.4-alpha.jar` (SHA-256 `5c1a7f8954362caa59bce237775b37dfc5fd62ab8f72ee6598cee134d4cfbae2`), only JAR in `build/libs`.
- Preserved local JARs (ignored): `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`), `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`), `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`) and `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`).
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry, AI or new required dependencies were added. Owner's personal OneClient installation was not touched by automated runs.

## Owner manual result (0.3.3-alpha, personal OneClient `1.4.45` + Polydium + Vulkan)

- Passed: **Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export**.
- Mod Health on the real personal install: **145 JARs installed, 405 loaded mods, 0 errors, 0 warnings, 3 informational resource overlaps**.
- The `0.3.4-alpha` candidate keeps all `0.3.3-alpha` fixes and adds the improvements below; owner testing of `0.3.4-alpha` itself is still open.

## Completed work (0.3.4-alpha)

### Performance Lab

- **Time-based live FPS statistics**: new pure-Java `TimedSampleWindow` (10 s window, bounded at 8192 samples) replaces the fixed 600-frame live ring, which covered only ~0.3 s at 2000 FPS. At low/moderate FPS it covers ~10 s; at ~5000 FPS it holds ~1.6 s of samples. `PerformanceLabService` uses `LIVE_WINDOW_SECONDS = 10.0` and `LIVE_MAX_SAMPLES = TimedSampleWindow.MAX_SAMPLES`; `FrameStats.from(TimedSampleWindow)` builds the live cards. Tick timing keeps the 200-tick ring; the graph keeps the 15 s `FrameHistory` (60 × 250 ms worst-frame buckets).
- **Minecraft Now card**: five cards — `AVERAGE FPS` (`Last 10 s average`), `MINECRAFT NOW` (`Minecraft.getFps()`, `Instantaneous`), `1% LOW`, `5% LOW`, `JVM MEMORY` — with responsive 5/3/2-column packing. Average FPS is measured by Control; Minecraft's live 1-second counter is shown separately.
- **Frame-time graph**: millisecond y-axis labels (`0 ms`, mid, top; scale = worst frame or at least 33.333 ms) with reserved label width and exposed top/mid label fields for tests.
- **Responsive comparison table**: four-column table (`Metric`/`A`/`B`/`Delta`) when content width is at least 300 px; stacked two-line rows below 300 px (for example 854×480 at GUI scale 2). Scrollbar metrics (`scrollbarVisible`, `scrollbarThumbY/H`, `scrollbarTrackY/H`) are tracked for verification.
- **Polydium diagnostic support**: pure-Java `OptimizationModCatalog` includes `polydium` → `Polydium`; `EnvironmentInfo.optimizationMods()` uses it. Unit tested.

### Mod Health

- Truncated findings show `Show all N` / `Show less`; expanded findings wrap up to 12 lines each, increase page scroll content, and can be scrolled. Expansion resets when a new report arrives.

### Overhead A/B/A measurements (isolated Polydium lite Vulkan)

- Isolated production client: Polydium `1.4.43` Vulkan lite set (Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, AsyncLogger `2.2.3`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, Fabric API, Control `0.3.4` code) on NVIDIA GTX 1660 SUPER Vulkan, Java 21, 854×480, FPS limit setting 1500 effectively uncapped, fixed copied test world, screen closed. External probe used `WorldRenderEvents.END_MAIN` raw frame intervals (independent of Control), 1.2 s warmup + 4.0 s measure per phase.
- States: `OFF` (all Control modules disabled), `DEFAULT_IDLE` (Inspector/Quick Actions/Pack X-Ray/Change Receipt enabled, Performance Lab off), `PERFLAB` (same + Performance Lab active), plus separate no-Control baseline runs. 3 runs × 7 phases A/B/C/A/B/C/A (9 OFF, 6 DEFAULT_IDLE, 6 PERFLAB phases); 2 runs × 4 no-Control phases (8 phases).
- Medians (phase range in parentheses): no-Control **4755.6 FPS** avg (4493.3–4970.8), 0.2105 ms mean frame (0.2012–0.2226), 0.3147 ms p95, 2275.5 FPS 1% low; all modules off **4648.5 FPS** (4236.1–4918.8), 0.2151 ms (0.2033–0.2361), 0.3222 ms p95, 2209.0 FPS 1% low; default idle **4798.8 FPS** (4236.4–5043.3), 0.2085 ms (0.1983–0.2360), 0.3165 ms p95, 2233.1 FPS 1% low; Performance Lab active **4701.8 FPS** (4625.4–5056.8), 0.2127 ms (0.1978–0.2162), 0.3124 ms p95, 2208.7 FPS 1% low.
- Differences vs no-Control: all-off −2.25% median avg FPS (+0.0046 ms mean), default idle +0.91% (−0.0020 ms), Performance Lab active −1.13% (+0.0023 ms); Performance Lab vs all-off +1.14% (−0.0024 ms). All differences are inside the run-to-run phase spread. **No measurable Control overhead detected in this scenario**; no FPS improvement is claimed.

### Tests and docs

- Unit tests: **94 tests, 0 failures/errors/skipped** (`TimedSampleWindowTest` 4, `OptimizationModCatalogTest` 1; existing suites retained).
- Clean Fabric Client GameTest: **409 checks passed**, exit 0, 56 screenshots in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **421 checks passed**, exit 0, 58 screenshots in local `artifacts/phase4/compat-screenshots/`.
- New GameTest checks: separate average/Minecraft Now cards, ms graph labels, wide four-column and narrow stacked comparison layouts, mouse-wheel scrolling and clamping, visible scrollbar/thumb movement/track bounds, expanded Mod Health findings adding scrollable content and collapsing again.
- Reviewed screenshots: `11-home-performance.png`, `11h-home-performance-graph-axis.png` (`33 ms`/`17 ms`/`0 ms`), `11f-home-performance-comparison-wide.png`, `11g-home-performance-comparison-narrow.png`, `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png`, `12d-home-receipt-health-expanded-lower.png`, `12e-home-receipt-narrow-bottom.png`.
- Docs updated: `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/MOD_HEALTH.md`, `docs/PERFORMANCE_LAB.md`, `docs/COMPATIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/BACKLOG.md`, `docs/ROADMAP.md`, `docs/README.md`, `docs/DEVELOPMENT.md`, local `.agents/memory/MEMORY.md`.

## Decisions

- Replace the live 600-frame ring with `TimedSampleWindow` (10 s, max 8192) so live FPS is time-based without unbounded memory; keep the 15 s worst-frame graph and 200-tick ring.
- Show `Minecraft.getFps()` separately as `MINECRAFT NOW`; label it `Instantaneous` (Minecraft's live 1-second counter) and keep Control's measured average distinct.
- Keep the comparison table four-column at ≥300 px and stack rows below; verify both layouts and scrollbar behavior in GameTest.
- Keep Mod Health findings expandable in place with wrapped lines; no new page/module.
- Keep Control's no-network/no-telemetry model and existing modules; no new mixins, required dependencies or major features.
- Preserve `0.3.3-alpha` and earlier candidate JARs; produce `0.3.4-alpha` separately. Do not push unless asked.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-17, `0.3.4-alpha` candidate)**: `./gradlew build --console=plain` → **94 unit tests, 0 failures/errors/skipped**; only `control-0.3.4-alpha.jar` in `build/libs`; clean GameTest exit 0 (**409 checks, 56 screenshots**); compat GameTest exit 0 (**421 checks, 58 screenshots**); isolated Polydium `1.4.43` lite Vulkan A/B/A overhead probes completed (results above); FPS parity GameTest passed (clean 30 vs 29.99, uncapped 75 vs 76.02; compat 30 vs 29.98, uncapped 75 vs 75.65); hygiene scan of intended files found no local paths or credential patterns; `git diff --check` clean except pre-existing `.gitignore` blank-line warning.
- **Owner manual (2026-12-17, `0.3.3-alpha`)**: personal OneClient `1.4.45` + Polydium + Vulkan passed Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export.
- **Not verified**: owner manual pass with `control-0.3.4-alpha.jar`; interactive VulkanMod UI/gameplay rendering; exact FPS parity at 1500 unlimited; overhead in other scenes/GPUs/modpacks, long sessions or with Control Home open; live Hotwire rebind/voice overlay; manual Input Scope decision; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.3.4-alpha.jar`** (remove old Control JARs, especially any `-sources.jar`): check live cards (`AVERAGE FPS` vs `MINECRAFT NOW`), ms graph axis, Mod Health `Show all N`/`Show less`, narrow comparison layout and scrollbar, Polydium listed in diagnostics, and retained Pack X-Ray/Change Receipt/benchmark/A-B/export behavior.
2. Run human checks in `docs/TESTING.md`; real benchmark sessions and broader overhead checks before any performance claim.
3. Owner decisions: whether to publish a release (explicit approval required), whether to push `dev`, and whether to continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev`; do not push unless the owner asks.
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Local 0.3.3 JAR archived at ignored `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar`; earlier archives remain. `build/libs` holds only `control-0.3.4-alpha.jar`.
- Local parity/health/overhead runners and probes live under ignored `build/tmp/` and `build/run/productionTest/`; they are not tracked.
