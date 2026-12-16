# Performance Lab — implementation and measurement notes

Status: implemented and functionally verified in `0.2.1-alpha`. Opt-in module, disabled by default. It records local observations only; it does not optimize the game, lower graphics settings, or claim FPS improvements without measurements.

## Goal

Give the player bounded, honest local measurements (FPS, frame-time history, lows, spikes, JVM memory, client tick timing), safe environment/mod info, manual benchmark sessions, before/after comparison and a local-only, privacy-reviewed export. Performance data can help discover opportunities for the separate Swift optimizer project without starting an optimizer inside Control.

## Implemented architecture

Pure Java (`src/main/java/com/gingewe/control/perf`):

- `SampleBuffer`: preallocated bounded ring buffer (`long[]`), no per-sample allocation/boxing.
- `FrameStats`: sample count, window seconds, average FPS, median frame ms, low1 FPS = p99 frame time, low5 FPS = p95 frame time (nearest-rank), spike threshold = max(2 × median, 33.34 ms).
- `TickStats`: sample count, average and p95 tick ms.
- `BenchmarkSession`: label, creation time, frame/tick stats, window duration/sample fields; `BenchmarkComparison` produces observed before/after rows with metric, before/after/delta text and improved/worse/unchanged coloring, without causal claims. Spike comparison uses **spike rate per minute** (`spikes / (windowSeconds / 60)`) so sessions of different durations are comparable.
- `SessionStore`: atomic local JSON at `config/control-benchmarks.json`, max 12 sessions.
- `PerformanceExport`: sanitized local JSON (environment labels including compatibility notes when present, aggregate timings, memory, optimization mod names, sessions, privacy note). Explicitly excludes player names, server addresses, world names, chat, tokens and filesystem paths. No upload/network code.
- `EnvironmentCompatibility`: pure rules producing local caution notes for known risky stacks (VulkanMod with Sodium/Iris, mismatched Sodium+Iris versions, old ImmediatelyFast on VulkanMod, etc.) from loaded mod IDs/versions; no runtime claim that a stack is broken.

Client (`PerformanceLabService`):

- Active only when module enabled; `setActive(false)` clears live buffers. No sampling while disabled.
- Fabric HUD element samples frame intervals into a bounded ring (fixed capacity: 600 frames per live window; no per-sample collections); Fabric client tick events sample tick duration; `PerformanceLabService.usedMemoryMb()/maxMemoryMb()` read JVM runtime memory; client FPS from `Minecraft.getFps()`.
- While a screen is open or not in gameplay, `onFrameSkipped()` / `onTickSkipped()` drop stale timestamps instead of synthesizing long frame/tick samples or counted ignored gaps. (The residual >1 s gap guard remains for genuine in-gameplay hangs.)
- Snapshots computed only when the UI requests them, throttled to 500 ms while the page is visible; `EnvironmentInfo.rendererSummary(rendererInfo)` reuses the cached renderer info per screen instead of querying GPU state every frame.
- Manual sessions can be started/stopped from the Performance Lab page (one live recording session at a time; needs at least two frames to save). Saved sessions persist locally; selecting A/B rows updates the comparison.
- Page sections: summary cards (AVERAGE FPS, 1% LOW with p99 label, 5% LOW with p95 label, JVM MEMORY used/max), Frame-time history graph (bounded samples, spikes highlighted, "Lower is better"), Tick and memory (client tick avg/p95, memory bar, bounded-window note), Manual benchmark controls (Start session/Stop & save, Reset live, Clear sessions), Before/after comparison (A to B, dynamic column widths, observed differences only, non-causal note), Saved sessions (labels, avg/low1 fps + window seconds, UTC time, A/B buttons), Environment and optimization mods (safe renderer/backend/vendor/version, detected optimization mods, compatibility notes in warning color, no inferred shader state, no automatic graphics changes), Local diagnostic export (Copy diagnostics button + privacy explanation; dynamic card height).
- Overview card shows live average FPS only when Performance Lab is active and has samples; otherwise shows Off / opt-in module.

## Verified behavior (isolated test world)

- Default module disabled: no active sampling; enabling activates sampling and persists config; disabling stops sampling and persists.
- After enabling and waiting ticks, frame and tick samples are > 0 in the isolated client.
- **Paused-time handling**: opening Control Home for 1200 ms while active adds no ignored frame gap, and the maximum frame sample stays below 700 ms (no multi-second pause frame).
- Manual sessions "GameTest A" and "GameTest B" saved to memory and `config/control-benchmarks.json`; page lists 2 sessions with window seconds and a non-empty before/after comparison (spike rate rows normalized per minute); screenshots `11-home-performance`, `11a-home-performance-comparison`, `11b-home-performance-sessions`.
- `control.copy_perf_diagnostics` action runs; clipboard contains privacy note and both session labels and does not contain player/server/token fields; compatibility notes key appears exactly when Sodium+Iris notes are active.
- About/Performance environment notes match installed renderer mods (Sodium+Iris in compat, none in clean).
- Unit tests cover ring buffer bounds, percentile calculations, spike threshold, duration-normalized spike rate, comparison text, session store and export sanitization.

## How to benchmark Control's own overhead (manual protocol, not yet run)

- **A/B/A protocol in the same session**: baseline (Control disabled or modules off) → Control enabled/active → baseline again, to detect drift (thermal, background load). Use a fixed world seed, flat world, fixed position/view, fixed window size, GUI scale, FPS limit and mod list. Record environment and repeat at least 3 times; compare medians and p95 against the run-to-run noise floor.
- **Control states to compare**: modules disabled; all modules enabled but idle (Control Home closed, Input Scope not armed, Performance Lab disabled); Performance Lab enabled; Control Home open; Input Scope armed. Disabled modules should be indistinguishable from baseline within noise.
- **External profilers for attribution**: Spark (`/spark profiler`) or JFR (`-XX:StartFlightRecording`) and async-profiler for CPU samples; use them to confirm Control callbacks are negligible and inspect GC/allocation effects.
- **Do not use GameTest wall-clock timings as a performance result.** The Fabric Client GameTest environment is for functional verification (ticks are driven by the test harness, screenshots and loading add noise). Keep benchmarks as a documented manual protocol with the local export helper.
- **Report honestly**: state sample count, environment, whether the result is inside noise, and never claim a speedup without before/after measurements.

## Risks and mitigations

- JIT warmup, GC pauses, vsync and FPS limits dominate small differences → warmup discard/manual warmup, FPS cap documented, A/B/A repeats.
- Measuring render callbacks from inside rendering can distort results → keep sampler minimal (fixed arrays, no allocations in hot path), provide bounded windows, validate overhead separately if needed.
- CPU/memory numbers reflect the whole JVM/world, not isolated Control code; compare with external profilers for attribution.
- Session file is local and bounded; clearing sessions is explicit in the UI.

## Not implemented / limitations

- No automated real-world benchmark or FPS improvement claims.
- No GPU timing extension, shader-pack detection or per-mod profiling inside Control.
- Tick sampling uses client tick event timing; server tick timing is not measured (client-side mod).
- Optional Swift optimizer integration API is not implemented; Swift remains a separate project.
