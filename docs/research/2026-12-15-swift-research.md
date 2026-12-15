# Swift — performance optimizer research (separate future project)

Date: 2026-12-15. Swift is the working name for the independent optimizer previously called "Velocity" in Control's roadmap. It is **not implemented in Control**. Facts are from the linked sources; candidate opportunities and thresholds are hypotheses.

## Bottom line

No published primary-source evidence was found of a 1.21.11 client bottleneck that is simultaneously measurable, not already handled by the established optimizer stack, and low-risk to fix. Swift should profile the complete stack first and only add narrow, measurable, opt-out patches for **residual** hotspots. It must no-op when another mod owns the pipeline.

## Established coverage (facts)

| Mod | Published scope | 1.21.11 / Fabric note | Sources |
| --- | --- | --- | --- |
| Sodium | Rendering engine replacement; frame-time/micro-stutter; terrain rendering; entity culling option; p50/p98/p99.5 FPS reporting | Release 0.8.15 for 1.21.11; 0.8.12 added percentile reporting | [repo](https://github.com/CaffeineMC/sodium), [0.8.15](https://github.com/CaffeineMC/sodium/releases/tag/mc1.21.11-0.8.15), [0.8.12](https://github.com/CaffeineMC/sodium/releases/tag/mc1.21.11-0.8.12) |
| Lithium | Game logic: AI, physics, block ticking, chunk access, client tick, biome particle spawning | 0.21.4 for 1.21.11 | [repo](https://github.com/CaffeineMC/lithium), [0.21.4](https://github.com/CaffeineMC/lithium/releases/tag/mc1.21.11-0.21.4) |
| ImmediatelyFast | Batches immediate-mode rendering: entities, block entities, particles, text, GUI/HUD, other mods | 1.21.11 branch exists; verify JAR | [README](https://github.com/RaphiMC/ImmediatelyFast) |
| EntityCulling | Async line-of-sight/occlusion culling of entities/block entities, optional tick culling | Releases cover Fabric through modern versions | [README](https://github.com/tr7zw/EntityCulling), [releases](https://github.com/tr7zw/EntityCulling/releases) |
| FerriteCore | Memory: BlockState neighbour tables, property storage, model resources, caches | Mostly neutral CPU impact stated | [summary](https://github.com/malte0811/FerriteCore/blob/main/summary.md) |
| ModernFix | Launch/world-load time, memory, bug fixes | Official metadata up to 1.21.4/1.21.1; ModernFix-mVUS has a 1.21.11 Fabric build | [Modrinth](https://modrinth.com/mod/modernfix), [mVUS 1.21.11](https://modrinth.com/mod/modernfix-mvus/version/8To4hj0G) |
| C2ME | Parallel chunk generation, I/O and loading | 1.21.11 Fabric listed | [README](https://github.com/RelativityMC/C2ME-fabric) |
| Iris | Shader packs on Sodium; official FAQ says Vulkan mods incompatible/crash | 1.21.11 builds exist; pair with matching Sodium | [FAQ](https://www.irisshaders.dev/), [versions](https://modrinth.com/mod/iris/versions) |
| BadOptimizations | Lightmap caching, particle/toast fast paths, debug renderer disabling, renderer/flag caches, FOV/tutorial checks | 1.21.11+: lightmap cache no longer uses time, sky-color cache removed due data-driven sky | [README](https://github.com/imthosea/BadOptimizations), [config template](https://raw.githubusercontent.com/imthosea/BadOptimizations/main/versionCommon/resources/bo-config-template.txt) |
| ThreadTweak | Thread priority/scheduling tuning | Maintained fork | [Modrinth](https://modrinth.com/mod/threadtweak) |
| AsyncParticles | Async particle tick, particle culling, light cache | — | [README](https://github.com/Harveykang/AsyncParticles) |
| ModernUI | Text layout/rendering, glyph packing, batching, fewer text allocations | — | [README](https://github.com/BloCamLimb/ModernUI-MC) |
| Dynamic FPS | Reduces background/idle FPS | — | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/dynamic-fps) |
| SkipSign | Distant sign/font rendering reduction | — | [repo](https://github.com/fubira/SkipSign) |

## Candidate residual spaces (hypotheses only)

1. **Screen/sign/text hotspots after Sodium + ImmediatelyFast + ModernUI.** Unverified user reports claim sign lag worsened from 1.21.8 to 1.21.11 and Sodium's previous sign benefit seemed ineffective ([Sodium #3828](https://github.com/CaffeineMC/sodium/issues/3828)); SkipSign/ModernUI/ImmediatelyFast already cover this. Only pursue if profiles show a residual site.
2. **Transient allocations in hot client tick/UI paths.** Lower allocation churn may reduce GC/tail frame time, but Sodium, BadOptimizations, EntityCulling and particle mods already remove/reuse allocations (e.g. Sodium 0.8.12 quad-split allocation note). Swift must find a site still top-ranked in an allocation profile.
3. **Startup/resource-reload time or native/off-heap memory.** ModernFix/mVUS and FerriteCore cover launch/memory; C2ME reports growing off-heap memory while Java heap stayed stable on 26.2, not evidence for 1.21.11 ([C2ME #583](https://github.com/RelativityMC/C2ME-fabric/issues/583)). Measure RSS/native memory anyway.
4. **GC pause/frame-pacing correlation.** p99 spikes may correlate with GC or reloads; globally changing GC/JVM flags is user tuning, not a low-risk mod feature. JFR heap statistics themselves can trigger old GCs ([Oracle JFR troubleshooting](https://docs.oracle.com/en/java/javase/21/troubleshoot/troubleshoot-performance-issues-using-jfr.html)).
5. **Control roadmap lead (hypothesis):** repeated dropped-item model preparation in `ItemEntityRenderer.extractRenderState` / `ItemModelResolver.updateForNonLiving`. This is not confirmed as significant on 1.21.11 and must be profiled before any patch.

Do not claim these as new categories without profile evidence.

## Reproducible experiments (protocol proposal)

### Pin the environment

Record: Minecraft 1.21.11, Fabric Loader, Java vendor/version/build, JVM flags, every JAR with SHA-256, all mod configs, GPU model/driver, resolution/window size, GUI scale, FPS cap, render/simulation distance, resource packs, world seed/pregeneration, position/facing, time, weather, gamerules, entity/block-entity counts, particle sources. Fresh JVM per measured run; warm-up separately. Control background processes, power mode, thermals.

### Four conditions

- **V:** Fabric + required dependencies only (vanilla baseline).
- **B:** established stack, e.g. Sodium + Lithium + ImmediatelyFast + EntityCulling + FerriteCore + ModernFix-mVUS; add C2ME only in a separate stratum; Iris separate.
- **S:** B + Swift.
- **S-off:** same JAR as S with each Swift feature disabled (detect JAR-level/config overhead).

Counterbalance order (ABBA or randomized blocks); repeat at least 3–5 independent runs and report median/spread. Never mix VulkanMod with Sodium/Iris; keep VulkanMod and Iris on/off in separate matrices.

### Scenarios

1. Title screen/menu idle.
2. Fixed-camera low-load world.
3. Entity-/block-entity-dense farm or plaza.
4. Particle-heavy fixed scene.
5. UI stress: open inventory, chat spam, tooltips, advancements, dense signs.
6. Chunk exploration/teleport or fresh terrain (separate because C2ME overlaps).
7. Startup (JVM launch → title → world ready) and resource reload.
8. Iris shaders off/on as separate comparisons.

### Metrics and tools

- **Frame time:** median, p95, p99, 1% low, longest frame; report FPS alongside frame time. Sodium exposes p50/p98/p99.5.
- **Profiling:** Spark CPU/allocation profiles (`/spark profiler --timeout 60`; allocation flags per [Spark docs](https://spark.lucko.me/docs/Command-Usage)); keep profiling runs separate from timing runs. JVM JFR low-overhead template for timing, `profile.jfc` only for diagnosis. async-profiler CPU/alloc/native modes ([modes](https://github.com/async-profiler/async-profiler/blob/master/docs/ProfilingModes.md)); Spark's async-profiler engine is documented for Linux/macOS x86_64/aarch64, otherwise Java sampler — record engine.
- **GC:** `-Xlog:gc*` ([JEP 158](https://openjdk.org/jeps/158)) or Spark GC/heap summary; count, total/max pause, heap change.
- **Startup:** wall-clock to title/world ready, process CPU time, peak RSS, class-loading time, GC pauses.
- **Native memory:** process RSS/working set, plus native profiling where supported.
- **Allocations:** Spark/async-profiler/JFR allocation samples; measure bytes/op and GC frequency, not just CPU.

### Pre-registered decision rule (example)

Proceed only if Swift improves the target scenario's median frame time **or** p99 beyond run-to-run confidence intervals (e.g. ≥2× pooled run spread and ≥2% median gain) **and** causes no regression in other scenarios, allocations, GC pauses or startup. Use the `S-off` control to separate JAR overhead. Treat small visual-scene gains with high variance as inconclusive; report "within noise" when true.

## Compatibility risks

- **Sodium:** owns rendering/entity culling; avoid overlapping hooks or duplicate culling; verify against 0.8.15; keep feature off/no-op when Sodium owns the path.
- **Iris:** pin a compatible Iris/Sodium pair; test shaders off/on; FAQ says Vulkan mods incompatible.
- **VulkanMod:** separate renderer rewrite; official wiki warns OpenGL-calling mods break and lists Sodium/Iris as incompatible; disable rendering hooks when detected. The wiki list is dated 2024 — re-test specifically for 1.21.11.
- **C2ME/ModernFix/Lithium:** overlapping tick/chunk mixins; use ModernFix-mVUS not just official ModernFix on 1.21.11; measure off-heap RSS in long runs.
- **Other mods:** test with ImmediatelyFast, EntityCulling, BadOptimizations, AsyncParticles and ModernUI loaded; Swift must degrade safely if classes/targets differ.

## Next steps

1. Build the profiling harness and collect baseline B vs S-off profiles on a fixed 1.21.11 instance before choosing any patch.
2. Only after a residual hotspot is confirmed: implement one narrow Swift feature at a time, measure, and keep it toggleable/off by default until proven.
3. Keep Swift a separate repository/installable mod; Control only exposes optional environment/data handoff later.
