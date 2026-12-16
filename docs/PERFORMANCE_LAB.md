# Performance Lab — implementation and measurement notes

Status: implemented and functionally verified in `0.3.2-alpha` (0.3.0 fixes and 0.3.1 guard retained). Opt-in module, disabled by default. It records local observations only; it does not optimize the game, lower graphics settings, or claim FPS improvements without measurements.

`0.3.0-alpha` fixes: frame sampling moved from the throttled Fabric HUD callback to a narrow non-canceling `GameRendererMixin` at `GameRenderer.render(DeltaTracker, boolean)` HEAD; full benchmark session statistics now use a bounded histogram accumulator instead of only the last 600 live samples; benchmark duration, sample count, pause state and measurement limits are shown in the UI.

`0.3.1-alpha` changes: `startSession` returns false while a recording is already active instead of clearing it; Control Home performance-page label/nav arrays and tick-line formatting are cached/static (open-screen allocation reduction only, not gameplay sampling).

## Goal

Give the player bounded, honest local measurements (FPS, frame-time history, lows, spikes, JVM memory, client tick timing), safe environment/mod info, manual benchmark sessions, before/after comparison and a local-only, privacy-reviewed export. Performance data can help discover opportunities for the separate Swift optimizer project without starting an optimizer inside Control.

## Implemented architecture

Pure Java (`src/main/java/com/gingewe/control/perf`):

- `SampleBuffer`: preallocated bounded ring buffer (`long[]`), no per-sample allocation/boxing.
- `SampleAccumulator`: bounded fixed-histogram accumulator used only during a recording session (1 µs buckets below 100 ms, 100 µs buckets up to 1 s; count/sum/max plus bucket counts, about 872 KB for the frame and tick accumulators together while recording). It keeps total sample count, elapsed active time, mean, percentiles and spikes over the entire recording with fixed memory; released on stop/disable. `BenchmarkSession.elapsedSeconds` records wall-clock session duration separately from active sampled time, and legacy session files default it to `windowSeconds`.
- `FrameStats`: sample count, window seconds, average FPS, median frame ms, low1 FPS = p99 frame time, low5 FPS = p95 frame time (nearest-rank), spike threshold = max(2 × median, 33.34 ms).
- `TickStats`: sample count, average and p95 tick ms.
- `BenchmarkSession`: label, creation time, frame/tick stats, window duration/sample fields; `BenchmarkComparison` produces observed before/after rows with metric, before/after/delta text and improved/worse/unchanged coloring, without causal claims. Spike comparison uses **spike rate per minute** (`spikes / (windowSeconds / 60)`) so sessions of different durations are comparable.
- `SessionStore`: atomic local JSON at `config/control-benchmarks.json`, max 12 sessions.
- `PerformanceExport`: sanitized local JSON (environment labels including compatibility notes when present, aggregate timings, memory, optimization mod names, sessions, privacy note). Explicitly excludes player names, server addresses, world names, chat, tokens and filesystem paths. No upload/network code.
- `EnvironmentCompatibility`: pure rules producing local caution notes for known risky stacks (VulkanMod with Sodium/Iris, VulkanMod + Polydium conflict/failed isolated startup, mismatched Sodium+Iris versions, ImmediatelyFast on VulkanMod, verified VulkanMod isolated startup with unverified interactive UI) from loaded mod IDs/versions; no claim that interactive rendering is verified.

Client (`PerformanceLabService`):

- Active only when module enabled; `setActive(false)` clears live buffers and stops any recording. No sampling while disabled.
- Frame hook: `GameRendererMixin` injects at HEAD of `GameRenderer.render(Lnet/minecraft/client/DeltaTracker;Z)V` and calls `ControlClient.onRenderFrame()` once per rendered game frame. Fabric HUD callbacks can be throttled or cached by client mods/overlays (owner saw Minecraft at ~1,405 FPS while the HUD sampler reported ~58.8 FPS); the GameRenderer call is a per-frame path independent of HUD throttling. The mixin never cancels and checks the active flag in `ControlClient` before doing anything.
- Live window: frame intervals feed a fixed 600-frame ring buffer (`SampleBuffer`) and tick duration feeds a 200-tick ring; no per-sample collections or boxing. While a manual session is recording, the same samples also feed the `SampleAccumulator`; the live ring stays bounded regardless of recording length. `PerformanceLabService.usedMemoryMb()/maxMemoryMb()` read JVM runtime memory; client FPS from `Minecraft.getFps()`.
- While a screen is open or not in gameplay, `onFrameSkipped()` / `onTickSkipped()` drop stale timestamps instead of synthesizing long frame/tick samples or counted ignored gaps, and mark the recording paused. Paused time does not add samples; `recordingElapsedSeconds()` still reflects wall-clock duration while `recordingActiveSeconds()` reflects sampled frames. (The residual >1 s gap guard remains for genuine in-gameplay hangs.)
- Snapshots computed only when the UI requests them, throttled to 500 ms while the page is visible, but refreshed immediately when recording or pause state changes; `EnvironmentInfo.rendererSummary(rendererInfo)` reuses the cached renderer info per screen instead of querying GPU state every frame.
- Manual sessions can be started/stopped from the Performance Lab page (one live recording session at a time; `startSession` returns false while recording; needs at least two frames to save). Saved sessions use the full-session accumulator statistics and `elapsedSeconds` (wall clock) plus `windowSeconds` (active sampled time), persist locally, and selecting A/B rows updates the comparison.
- Page sections (graphite redesign in 0.3.0): summary cards (AVERAGE FPS, 1% LOW with p99 label, 5% LOW with p95 label, JVM MEMORY used/max), Frame-time history graph (bounded live window, spikes highlighted, "Lower is better", live-window label), Tick and memory (client tick avg/p95, memory bar, live window capacities), Benchmark session controls (Start session/Stop & save, Reset live, Clear sessions; live recording label, active/elapsed time, whole-recording frame sample count, paused note, full-recording vs live-window explanation), Measurement notes (render-thread frame intervals include vsync/FPS-limit waits; client tick and whole-JVM memory; no GPU timing, server tick or per-mod breakdown; paused screens excluded), Before/after comparison (A to B, dynamic column widths, observed differences only, non-causal note), Saved sessions (labels, avg/low1 fps + duration + frame count, UTC time, A/B buttons), Environment and optimization mods (safe renderer/backend/vendor/version, detected optimization mods, compatibility notes in warning color, no inferred shader state, no automatic graphics changes), Local diagnostic export (Copy diagnostics button + privacy explanation; dynamic card height).
- Disabled page shows a direct `Enable Performance Lab` button instead of only referring to the Modules page.
- Overview card shows live average FPS only when Performance Lab is active and has samples; otherwise shows Off / opt-in module.

## Verified behavior (isolated test world)

- Default module disabled: no active sampling; the disabled Performance page shows a direct enable control; clicking it activates sampling and saves config; disabling stops sampling and persists.
- After enabling and waiting ticks, frame and tick samples are > 0 in the isolated client using the `GameRendererMixin` frame hook.
- **Paused-time handling**: opening Control Home for 1200 ms while active adds no ignored frame gap, and the maximum frame sample stays below 700 ms (no multi-second pause frame).
- **Recording pause state and full-session stats (0.3.0)**: starting "GameTest B" and opening Performance marks the recording paused, keeps `recordingSampleCount()` fixed while paused, shows live recording/pause state, active/elapsed duration and frame count on the page, and continues elapsed time while active time pauses (`recordingElapsedSeconds() > recordingActiveSeconds()`). After closing Control, sampling resumes and runs until the recording exceeds the 600-frame live-window capacity; the live ring stays `<= 600` while the saved session `samples` covers the full recording (`> 600`) with `elapsedSeconds > windowSeconds`. Manual sessions "GameTest A" and "GameTest B" saved to memory and `config/control-benchmarks.json`; page lists 2 sessions with duration, frame count and a non-empty before/after comparison (spike rate rows normalized per minute); screenshots `11-home-performance`, `11a-home-performance-comparison`, `11b-home-performance-sessions`, `11c-home-performance-recording-paused`, `11d-home-performance-disabled`, `11e-home-performance-environment`.
- `control.copy_perf_diagnostics` action runs; clipboard contains privacy note and both session labels and does not contain player/server/token fields; compatibility notes key appears exactly when Sodium+Iris notes are active.
- About/Performance environment notes match installed renderer mods (Sodium+Iris in compat, none in clean). `EnvironmentCompatibilityTest` covers the VulkanMod verified-startup note and the Polydium conflict/failure note.
- Duplicate `startSession` rejection is code-reviewed; the UI hides Start while recording, and a dedicated unit test is a follow-up.
- Unit tests cover ring buffer bounds, percentile calculations, spike threshold, duration-normalized spike rate, comparison text, session store and export sanitization; `SampleAccumulatorTest` also verifies a 2,200-sample synthetic session (1,200 fast frames then 1,000 slow frames) keeps average FPS, duration, percentiles and spikes over the whole recording, bucket-resolution accuracy, tick stats and bounds, and legacy session `elapsedSeconds` loading.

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
- Measurements cover client render-thread frame intervals (including vsync/FPS-limit waits), client tick duration and whole-JVM memory. No GPU timing, server tick, shader-pack detection or per-mod profiling inside Control. Paused screens/menus are excluded from samples; wall-clock elapsed time is reported separately.
- Live cards and graph intentionally show only the bounded 600-frame / 200-tick window; use benchmark sessions for whole-recording statistics.
- The owner's reported HUD-throttled FPS mismatch was addressed by moving the hook to `GameRenderer.render`; independent verification in the isolated GameTest and with the four-color Pack X-Ray pixel test was performed, but interactive OneClient/Vulkan runtime measurements remain manual. VulkanMod `0.6.8+1.21.11` startup is verified in isolation; interactive VulkanMod UI/Performance Lab rendering is unverified. Do not combine VulkanMod + Polydium (Polydium declares conflict; isolated startup failed).
- Optional Swift optimizer integration API is not implemented; Swift remains a separate project.
