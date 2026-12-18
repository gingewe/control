# Research overview and recommendations

Date: 2026-12-15 (updated 2026-12-17). This summary covers the research documents in this folder. Facts come from their linked sources; opportunities, architecture choices and milestones are proposals unless marked as already verified in Control `0.4.0-alpha`. Lens and Swift are **separate future projects** and are not implemented in Control.

- [Competitive landscape and integration research](2026-12-15-competitive-landscape.md)
- [Lens smart-glasses research](2026-12-15-lens-research.md)
- [Swift performance optimizer research](2026-12-15-swift-research.md)
- [Competitive utilities and VulkanMod follow-up (2026-12-16)](2026-12-16-competitive-and-vulkan.md)
- [Next capabilities research (2026-12-17)](2026-12-17-next-capabilities.md)

## Bottom line

1. **Control should stay a small, independent diagnostic suite.** Its strongest differentiator is Pack X-Ray: explaining which resource pack wins for a block and which candidates are shadowed. Inspector, Change Receipt and Performance Lab are honest supporting tools, not replacements for full remappers, config backup suites or optimizers.
2. **Lens can proceed only as an original clean-room smart-glasses HUD.** No NoxPhone+ code, assets, fonts, audio or native libraries have a verified sufficient license for reuse today. Use Fabric HUD and Screen APIs, local-only state and original code/assets.
3. **Swift should not start with code patches.** No primary-source evidence shows a 1.21.11 client bottleneck that is unaddressed by Sodium, Lithium, ImmediatelyFast, EntityCulling, FerriteCore, ModernFix-mVUS, C2ME and others. Build the measurement harness first and patch only a residual, measured hotspot.

## Competitor research summary

| Project | Overlap with Control | Recommended boundary |
| --- | --- | --- |
| OneConfig | Settings UI, profiles, keybind navigation, HUD editor | Do not aggregate other mods' settings or add a HUD editor. Keep Control's own pages. |
| Hotwire | Enabling or updating mods without a restart | No live mod switching or download browser. Optional detection only; do not copy or bundle it. |
| Control Freak / Input Tweaks | Keybind search, conflicts, profiles, radial menus | Inspector stays read-only-first with one-at-a-time rebind and free-key suggestions. No profiles, wheels or bulk remapping. |
| GUI Inspector | Deep widget trees, property editing, draw-call capture | Control inspects the previous screen and input findings only. Leave developer widget debugging to GUI Inspector. |
| ConfigGuard | Config snapshots, visual diff and restore | Change Receipt stays a local mod/setting baseline and non-causal support report. No folder snapshots or rollback. |
| Scope Launcher | Launcher instances, crash bisect, JAR inspection, JVM tuning | No launcher duties or auto-fixes. Optional report exchange is only a hypothesis. |

**Fabric API findings:** Fabric API 0.141.7 on 1.21.11 provides key binding registration, screen/keyboard events, client commands, resource reload hooks, HUD registry and Mod Menu entry points, but no public contextual-conflict API like newer Minecraft versions. Keybind conflict labels in Control therefore stay heuristic and clearly marked. Vanilla hides mod-bundled resource packs behind "Fabric Mods", which makes Pack X-Ray's provider explanation useful.

**UI library decision:** Keep vanilla `Screen`, `GuiGraphics` and Fabric HUD APIs. Cloth Config, owo-lib, OneConfig's Kotlin stack and NVGRenderer add dependencies and compatibility surface without solving a current problem.

**Strongest opportunities**

1. **Pack X-Ray depth** — winning provider, pack order, shadowed candidates, hidden mod-pack explanation, honest complex-model notes and bounded previews. Already differentiated in `0.2.1-alpha`; next steps are optional variant enumeration and more complex fixtures.
2. **Read-only-first Inspector** — explain duplicate versus possible contextual conflicts, origin and one-at-a-time rebind without becoming another full remapper.
3. **Scoped Change Receipt** — local baseline, exact mod/setting differences and sanitized non-causal support reports.
4. **Opt-in Performance Lab** — reproducible local observations, duration-aware comparisons, environment caution notes and no automatic graphics changes.
5. **Safe optional integrations** — Mod Menu config entry and mod-ID detection through public APIs only; never reflect into renderer internals or use Hotwire's API without license review.
6. **Sound Inspector** — implemented in `0.3.5-alpha` as the strongest next capability after the 2026-12-17 research: read-only `sounds.json` layer/pack explanation, missing-file notes, selected-event preview and a compact mixer for the 11 vanilla channels. Per-sound volume/mute/frequency/presets remain intentionally out of scope because established sound mods already cover them; deeper Inspector, generic resource diagnostics and configuration tooling were deferred as duplicative or higher-risk.

**Compatibility cautions:** Sodium, Iris and VulkanMod have documented conflicts upstream; Iris says Vulkan mods are incompatible. Sodium + Iris versions should be paired. ImmediatelyFast/VulkanMod coexistence is version-dependent. Polydium `1.4.43` declares a conflict with any VulkanMod version, and isolated startup with both failed in VulkanMod device enumeration; treat the pair as unsupported. VulkanMod `0.6.8+1.21.11` isolated startup with Control is verified (startup only; interactive UI unverified). Popular custom clients do not publish authoritative arbitrary-mod compatibility lists, so Control makes no claim. Runtime-verified: Sodium + Iris + ImmediatelyFast + Mod Menu, isolated OneClient startup, and isolated VulkanMod startup.

## Lens summary (separate project)

**Reusable licensed components:** none from NoxPhone+. The public NoxPhone+ repository declares MIT metadata, but the complete upstream copyright and permission notice is missing, and upstream has no repository-level license shown. Bundled fonts, audio jars and native noise-suppression binaries/models have separate unverified terms. Treat all NoxPhone+ code, rendering helpers, world mixins, networking, native libraries and assets as inspiration only. Ideas such as a compact screen-space HUD are not copyrightable, but Lens must implement them independently.

**Recommended architecture**

- Fabric 1.21.11 client-only mod, Java 21, Fabric API as the only additional required dependency.
- Screen-space HUD using `HudElementRegistry` and vanilla `GuiGraphics` fills, scissors and text. No custom shaders, framebuffers, direct OpenGL or world projection.
- Vanilla `Screen` subclass as the HUD editor; atomic local JSON config; runtime HUD reads cached config only.
- Local player/level facts only while in gameplay; hide in menus, text entry and full-screen screens. No accounts, relay, voice, chat capture or networking in the first version.
- No per-frame allocations; hidden HUD does one boolean check; persist only on user edits.

**Practical milestones**

1. Confirm whether the owner's "NoxPhone+" is the public repository or a private project, and obtain explicit written reuse permission plus complete notices only if reuse is still wanted. Otherwise keep clean-room.
2. Write a Lens-specific design document and prototype pure-Java card layout, anchors and visibility rules with unit tests.
3. Build an isolated Fabric 1.21.11 prototype with an editor screen and one or two cards (time/coordinates, notification pill).
4. Test clean, Sodium + Iris and narrow window sizes; add VulkanMod/Polydium checks only when a test environment exists.
5. Publish as a separate repository/mod only after a human visual pass. Control may later detect Lens as an optional component.

## Swift summary (separate project)

**Reusable licensed components:** no existing optimizer code should be copied. Sodium, Lithium, Iris and similar mods have their own licenses and may be LGPL-3.0 or other terms; reuse would add attribution and compatibility obligations and duplicate their ownership of rendering, ticking and culling paths. Swift should use Fabric APIs and independent code only. If a specific licensed library is later considered, review its exact license first.

**Established coverage:** Sodium covers the renderer, frame pacing and entity culling; Lithium covers game logic; ImmediatelyFast batches immediate-mode rendering; EntityCulling culls entities and block entities; FerriteCore reduces memory; ModernFix-mVUS covers newer-version launch/world-load fixes; C2ME parallelizes chunk work; BadOptimizations, AsyncParticles, ModernUI and Dynamic FPS cover narrower paths. Iris adds shader packs on Sodium.

**Candidate residual areas (hypotheses only):** text/sign rendering after existing batching mods, transient allocations in hot tick/UI paths, startup/resource-reload time or off-heap memory, GC pause correlation and dropped-item model preparation. None is confirmed as a 1.21.11 bottleneck.

**Recommended architecture**

- Separate mod with narrow, independently toggleable patches; each patch off until measured and proven.
- No-op when another mod owns the target path; never hook rendering when VulkanMod is present; preserve Sodium/Iris pairings.
- Keep profiling and measurement outside the optimizer: Spark, JFR and async-profiler for attribution; a fixed environment and A/B/A runs for timing.
- Keep Swift separate from Control. Control may later provide an optional local environment or diagnostics handoff, not an optimizer core.

**Practical milestones**

1. Build a reproducible profiling and timing harness: pinned instance, JAR hashes, configs, hardware/driver, fixed scenes and warm-up.
2. Collect baseline profiles for vanilla, the established optimizer stack and the stack with features off. Confirm whether any top-ranked residual hotspot exists beyond run-to-run noise.
3. Choose one candidate and write a pre-registered decision rule, for example at least 2% median frame-time improvement or a p99 gain outside the noise floor with no regressions.
4. Implement one narrow toggleable patch and measure with counterbalanced runs, including allocations, GC, startup and other scenarios.
5. Run a compatibility matrix with Sodium, Iris (shaders off/on), ImmediatelyFast, EntityCulling, ModernFix-mVUS, C2ME, Lithium and VulkanMod if available. Keep only measured wins; otherwise stop and publish the negative result.

## Shared next steps for Control

- `0.4.0-alpha` is the current candidate for owner testing; complete the concise owner testing checklist in [TESTING.md](../TESTING.md).
- Sound Inspector (0.3.5) and the read-only mod-folder health card (0.3.2) were the two non-overlap candidates selected from this research. Deeper Inspector, generic resource diagnostics and configuration tools stay deferred unless new evidence shows a gap not covered by existing mods.
- Revisit these proposals only with new evidence: a real benchmark profile for Swift, explicit license/permission for any NoxPhone+ reuse, owner feedback on Sound Inspector depth (for example recursive event references or missing-file filters), or a concrete user need for Pack X-Ray variant enumeration.
