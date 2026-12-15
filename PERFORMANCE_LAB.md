# Performance Lab — architecture design (not implemented)

Status: design and benchmarking research only. No Performance Lab module or production instrumentation is added in Phase 2.

## Goal

Measure Control's own overhead truthfully and separately from Minecraft's baseline, without heavy dependencies, background work while disabled, or unverifiable claims.

## Measurement architecture

1. **Opt-in module (disabled by default)** — `Performance Lab` would be a Control module with no work while disabled: event listeners check the module flag first and return immediately (same pattern as Input Scope).
2. **Bounded sampler in pure Java (`src/main/java`)** — preallocated `long[]` ring buffers (frame intervals, tick durations, Control callback durations), fixed capacity (for example 600 samples ≈ 10 s at 60 FPS), no per-sample allocation, no boxing in the hot path.
   - Frame time: `System.nanoTime()` at frame start/end from a Fabric client tick or render callback (verify the 1.21.11 Fabric event that brackets a frame; avoid a render mixin if an event suffices).
   - Control cost: around Control's own callbacks only (`onEndTick`, HUD overlay render, active screen render helpers), using `try/finally` so exceptions do not corrupt samples.
   - Timer cost itself is measurable (two `System.nanoTime()` calls per sample); measure an empty timed block to report measurement overhead.
3. **Statistics** — pure-Java `PerformanceStats` (unit-tested): sample count, mean, median, p95, p99, max. Compute outside the sampler hot path only when the UI or export requests a snapshot, then reset the window.
4. **Warmup and windowing** — discard the first N samples after enabling or after a world/resource reload; report sample count and window duration so a result can be judged. Keep a separate counter for dropped samples if the buffer is full.
5. **Local-only export** — optional JSON export with environment facts (Control version, Minecraft/Fabric API versions, GPU/OpenGL string, configured FPS limit, GUI scale, active optional mods) and aggregate metrics. No world names, player names, chat, clipboard or network upload.

## How to benchmark Control's own overhead

- **A/B/A protocol in the same session**: baseline (Control disabled or modules off) → Control enabled/active → baseline again, to detect drift (thermal, background load). Use a fixed world seed, flat world, fixed position/view, fixed window size, GUI scale, FPS limit and mod list. Record environment and repeat at least 3 times; compare medians and p95 against the run-to-run noise floor.
- **Control states to compare**: modules disabled; all modules enabled but idle (Control Home closed, Input Scope not armed); Control Home open; Input Scope armed. Disabled modules should be indistinguishable from baseline within noise.
- **External profilers for attribution**: Spark (`/spark profiler`) or JFR (`-XX:StartFlightRecording`) and async-profiler for CPU samples; use them to confirm that Control callbacks are negligible and to inspect GC/allocation effects. External profilers show method attribution; use them together with, not instead of, the A/B/A protocol.
- **Do not use GameTest wall-clock timings as a performance result.** The Fabric Client GameTest environment is for functional verification (ticks are driven by the test harness, screenshots and loading add noise). It can later be extended with a dedicated fixed-workload benchmark task only if the harness is proven stable; otherwise keep benchmarks as a documented manual protocol with a helper export.
- **Report honestly**: state sample count, environment, whether the result is inside noise, and never claim a speedup without before/after measurements.

## Planned implementation phases

1. Pure-Java stats + ring buffer with unit tests; export model.
2. Performance Lab Control Home page: start/stop, live stats snapshot, reset, copy/export local JSON.
3. Controlled benchmark protocol + documentation; optional automated comparison report.
4. Optional integration API for the separate Velocity optimizer (not started; neither mod requires the other).

## Risks and mitigations

- JIT warmup, GC pauses, vsync and FPS limits dominate small differences → warmup discard, FPS cap documented, A/B/A repeats.
- Measuring render callbacks from inside rendering can distort results → keep sampler minimal, measure Control's hooked work only, validate sampler overhead separately.
- Don't add production instrumentation to every hook by default; only the opt-in Performance Lab sampler records timings.
