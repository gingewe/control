# Competitive utilities and VulkanMod research (2026-12-16)

This is a focused follow-up to the 2026-12-15 research. Facts come from the linked public sources; recommendations are proposals. The local mod-folder health audit was implemented in Control `0.3.2-alpha` as a bounded read-only card inside Change Receipt; other items remain proposals unless stated.

## Competing Minecraft utilities — genuinely useful gaps

| Capability | Comparable projects | Value for Control | Recommendation |
| --- | --- | --- | --- |
| **Local mod-folder health / conflict audit** (read JARs only, no execution): missing dependencies, duplicate mod IDs, declared incompatibilities, resource overrides, access wideners, mixin files | [ModLint](https://github.com/Basinity/ModLint) (MIT local CLI); Mod Scanner reports JARs that failed to load | Strongest complement to Change Receipt: Change Receipt explains what changed; a static audit explains whether the folder is structurally broken before launch. Fits Control's local-only, read-only model | **Implemented in 0.3.2** as a bounded, on-demand "Mod folder health" card inside Change Receipt: duplicate IDs, missing required dependencies (built-ins ignored, `provides` satisfies), declared `breaks`/`conflicts`, malformed metadata, missing mixin/access-widener files, server-only mods and resource-path overlaps; no downloads, no auto-fixes, no version-range evaluation or nested-jar scanning; findings labeled structural hints |
| **Local crash / launch-failure triage** (`hs_err`, MixinApply, OOM, duplicate mods, wrong Java, driver crash) without upload | [Crash Assistant](https://modrinth.com/mod/crash-assistant?loader=fabric&version=1.21) | High user value, but crowded/mature and log parsing can expose local paths; must exclude upload and modlist tracking (Change Receipt overlaps) | Keep on backlog as a careful read-only report, no upload; do not replace Crash Assistant |
| **Per-mod frame/tick attribution** | [FPS Inspector](https://modrinth.com/mod/fps-inspector) for Fabric 1.21.11 | Would extend Performance Lab beyond whole-client measurements, but sampled attribution is approximate and optimization mods appear as large contributors because they do the rendering work | Research only; do not add without a measured need and clear non-misleading labels. Performance Lab already avoids overclaiming |
| **Resource-pack validation** (`pack.mcmeta`, JSON/model/texture errors, effective precedence) | Packscope (NeoForge 1.21.1 only); ResourcePackValidator (older local CLI) | Pack X-Ray already shows effective precedence for a targeted block; validation is a small adjacent delta | Optional Pack X-Ray follow-up: validate the inspected block chain and report missing/malformed files (already partly shown as notes); avoid a full pack linter |
| **Config snapshots / rollback / generic FPS HUD / recipe auditing / packet profiling** | ConfigGuard, LagLens/Inspection/FPS Inspector, Pack Doctor, PacketProfiler | Duplicates established mods or expands scope/networking | Do not add |

Bottom line: Control already differentiates on honest resource-pack explanation (Pack X-Ray), read-only keybind/conflict inspection, scoped Change Receipt and opt-in local Performance Lab. The best missing capability was a **local pre-launch mod health audit** sharing Change Receipt's metadata layer; it is now implemented in 0.3.2 as a lightweight read-only card, with version-range evaluation and nested-jar scanning deliberately left out.

## VulkanMod status (1.21.11)

- VulkanMod is available and maintained for Fabric 1.21.9–1.21.11, client-only, requiring Vulkan 1.2+. The current 1.21.11 release at research time is **`0.6.8+1.21.11`**, published 2026-06-14 ([Modrinth project](https://modrinth.com/mod/vulkanmod), [version page](https://modrinth.com/mod/vulkanmod/version/0.6.8%2B1.21.11)).
- Recent 1.21.11 work includes `0.6.0` fixes for alpha-cutout sampling and memory leaks, and `0.6.8` notes for FRAPI, translucent ordering and GUI-scale preservation.
- VulkanMod replaces the renderer. Official compatibility guidance lists Sodium as unsupported together and Iris/Indium as crashing; mods making direct OpenGL calls may crash ([incompatible list](https://github.com/xCollateral/VulkanMod/wiki/Incompatible-mods)). Shaders through Iris are not a VulkanMod combination; [Beryl](https://modrinth.com/mod/beryl) is a separate Vulkan shader project.
- Rendering/mixin risks for GUI mods: standard `Screen`, `GuiGraphics` fills/scissors/text and vanilla widgets are the lowest-risk category; raw GL, custom framebuffers, custom blend states and renderer mixins are riskier (e.g., [issue #881](https://github.com/xCollateral/VulkanMod/issues/881) for pipelines registered with shaders inside a mod JAR; [issue #763](https://github.com/xCollateral/VulkanMod/issues/763) for an unsupported blend factor). An older report noted Minimap/Meteor rendering mixins breaking under VulkanMod.
- `0.6.0` added an update checker; Control does not call or control it. Control itself adds no networking.
- Earlier Mod Menu startup issue on VulkanMod `0.5.8` ([issue #714](https://github.com/xCollateral/VulkanMod/issues/714)) was not independently verified for `0.6.8` in this environment; Mod Menu was not part of the VulkanMod startup set.
- **Polydium `1.4.43` declares a conflict with any version of VulkanMod** (Fabric Loader warning observed in the isolated run). Treat VulkanMod + Polydium as unsupported.

## VulkanMod isolated runtime check (Control 0.3.1-alpha)

Run on 2026-12-16 in the isolated production harness (`build/tmp/prodtest/run-client.mjs`, never the owner's personal instance):

- Downloaded `VulkanMod-0.6.8+1.21.11.jar` from Modrinth Maven/CDN and verified SHA-512 against the Modrinth API.
- **VulkanMod + Fabric API + Control `0.3.1-alpha`**: 63 loaded mods including `control 0.3.1-alpha` and `vulkanmod 0.6.8+1.21.11`; reached `Sound engine started`; no Control mixin errors; `STARTUP_OK`. This verifies startup and mixin application only — not interactive gameplay, screen rendering or Pack X-Ray/Performance Lab interaction inside a VulkanMod window.
- **VulkanMod + Polydium `1.4.43`** (with OneConfig `1.12.0`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, AsyncLogger `2.2.3`): 173 loaded mods; Fabric Loader warned that Polydium conflicts with any version of VulkanMod; startup then crashed inside VulkanMod `Device.getUnsupportedExtensions` with `OutOfMemoryError: Out of stack space`. This is a third-party incompatibility, not a Control mixin failure. OneConfig also downloaded sound assets from GitHub during the run (third-party behavior; Control adds no networking).
- Sodium/Iris were deliberately excluded from the VulkanMod set because official guidance lists them as incompatible.
- `EnvironmentCompatibility` now reports verified isolated VulkanMod startup while keeping interactive UI rendering explicitly unverified, and reports the Polydium conflict/failure.

## Recommended next steps

1. Owner manual pass of the `0.3.2-alpha` candidate in OneClient with VulkanMod alone or Polydium without VulkanMod; report visual/interactive results. Do not combine VulkanMod + Polydium.
2. If interactive VulkanMod testing is needed, run the isolated client with VulkanMod using a scripted in-game screenshot path or let the owner test on a Vulkan-capable machine; avoid claiming interactive Vulkan UI from startup logs alone.
3. Owner feedback on the 0.3.2 Mod folder health card; keep it read-only, local, bounded and free of downloads. Add version-range evaluation or nested-jar scanning only if feedback shows a real need.
4. Do not add per-mod attribution to Performance Lab unless a clear, honest design is possible.
