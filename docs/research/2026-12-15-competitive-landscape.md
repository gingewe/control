# Control 0.2.1-alpha — Competitive landscape and integration research

Date: 2026-12-15. Scope: Minecraft Java 1.21.11 Fabric client utilities. Facts are from the linked pages (accessed 2026-12-15); hypotheses are marked.

## Purpose

Control should be a **standalone, read-only-first diagnostic suite** that connects evidence across keybinds, resource packs, configuration changes and opt-in performance tests. It should not become a keybind remapper, mod-config platform, config backup/restore tool, GUI widget inspector or FPS optimizer. The clearest differentiator is **Pack X-Ray** (resource-pack provenance and override explanation); no comparable focused tool was found in the limited search.

## Competitors and overlap

| Project | What it does (fact) | Overlap with Control | Boundary for Control |
| --- | --- | --- | --- |
| [OneConfig](https://github.com/Polyfrost/OneConfig) | Config library with one settings card per supporting mod, search, keybinds page, HUD editor and profiles. 1.21.11 Fabric support; depends on PolyCompose and Fabric Language Kotlin. | Settings UI, profiles, keybind navigation. | Do not aggregate other mods' settings or add a HUD editor. Control's own pages remain a diagnostic center. |
| [Hotwire](https://github.com/dearIrene/hotwire-public) | Enables/disables Fabric mods and adds/updates JARs without restarting; has a mod API. 1.21.1–1.21.11 support. License is modified PolyForm Strict 1.0.0 restricting some clients. | Isolating a slow/problematic mod during support. | No live mod switching or Modrinth browser in Control. No bundling/copying Hotwire. Optional detection only; default `F10` + `/control` avoids the reported `H` conflict. |
| [Control Freak](https://modrinth.com/mod/control-freak) | Replaces Controls screen with search/filter views, pins, conflict view, visual keyboard map, profiles, undo, radial/wheel and hold binds. Listed versions include 1.21.1 and 26.x, not 1.21.11. | Very high keybind overlap. | Inspector stays an explanation/audit layer with one-at-a-time rebind and free-key suggestions. No profiles, wheels or bulk remapping. |
| [Input Tweaks](https://www.curseforge.com/minecraft/mc-mods/input-tweaks) | Conflict management, priorities, radial menus, cross-modpack profiles; listed 1.21.11 support. | High overlap on 1.21.11 keybind management. | Do not build another editable conflict UI or radial menu. Inspector labels uncertainty (confirmed vs potential vs context-separated). |
| [GUI Inspector](https://modrinth.com/mod/gui-inspector) | Developer widget-tree/property inspector, highlights, click-to-select, temporary edits/removal, draw-call/texture capture; 1.21.11 Fabric. | Overlaps only if Control inspects arbitrary screen widgets deeply. | Control inspects the previously open screen and reports keybind/input findings. Leave deep widget-tree/draw-call debugging to GUI Inspector. |
| [ConfigGuard](https://modrinth.com/mod/configguard) | Startup/shutdown config snapshots, change detection, visual diff, labeled snapshots, restore, `/configguard history|find|compare`; 1.4 records installed mod IDs/versions. 1.21.x listed. | High overlap with Change Receipt if it becomes config backup/restore. | Change Receipt stays a local baseline + mod/settings diff + sanitized non-causal report. No folder snapshots, generic config line diff or rollback. |
| [Scope Launcher](https://github.com/lonestill/scope-launcher) | Electron/React launcher with isolated instances, catalogs, crash bisect, JAR inspection, migration and JVM tuning. | Minimal; close to support/benchmark workflow. | No launcher duties, JVM auto-tuning, crash auto-fix or modpack management. A future report exchange is only a hypothesis (no API found). |

## Fabric API 1.21.11 facts relevant to Control

- [Key mappings](https://docs.fabricmc.net/develop/key-mappings): `KeyBindingHelper.registerKeyMapping(...)` and `getBoundKeyOf(...)`; registration after `GameOptions` init and duplicate IDs are rejected. **No public contextual-conflict API comparable to the 26.4+ `KeyMappingContext` was found on the 1.21.11 branch.** Inspector labels are heuristic, not authoritative. Source: [KeyBindingHelper 0.141.1](https://maven.fabricmc.net/docs/fabric-api-0.141.1%2B1.21.11/net/fabricmc/fabric/api/client/keybinding/v1/KeyBindingHelper.html), [26.4 KeyMappingContext](https://github.com/FabricMC/fabric-api/blob/26.4.1/fabric-key-mapping-api-v1/src/client/java/net/fabricmc/fabric/api/client/keymapping/v1/KeyMappingContext.java).
- [Screen events](https://maven.fabricmc.net/docs/fabric-api-0.140.0%2B1.21.11/net/fabricmc/fabric/api/client/screen/v1/ScreenEvents.html): `AFTER_INIT` plus `ScreenKeyboardEvents` supports non-destructive inspection and input observation.
- [Client commands](https://docs.fabricmc.net/develop/commands/basics): `ClientCommandRegistrationCallback` gives a client-side `/control` fallback.
- [Resource reloading](https://maven.fabricmc.net/docs/fabric-api-0.141.4%2B1.21.11/net/fabricmc/fabric/api/resource/v1/ResourceLoader.html): `ResourceLoader.registerReloader(...)` is the current API; it is the right hook to invalidate Pack X-Ray caches.
- [Vanilla resource APIs](https://maven.fabricmc.net/docs/yarn-1.21.11+build.1/net/minecraft/resource/ResourceManager.html): `streamResourcePacks()` lists packs in priority order; `getAllResources` lists all providers. Vanilla hides individual mod-bundled packs behind "Fabric Mods": [hidden mod packs](https://maven.fabricmc.net/docs/fabric-api-0.137.0%2B1.21.11/net/fabricmc/fabric/api/resource/package-summary.html). This is why Pack X-Ray can explain hidden providers.
- [Mod Menu API](https://docs.fabricmc.net/develop/): `ModMenuApi`/`modmenu` entrypoint is the documented way to expose a config screen. No Fabric API 1.21.11 callback adds arbitrary entries to vanilla Options.

## UI libraries

- [Cloth Config](https://cloth-config.com/) has a 1.21.11 Fabric build and supplies settings screens. [owo-lib](https://modrinth.com/mod/owo-lib) has a 1.21.11 release and a broader declarative UI/config framework. OneConfig now needs PolyCompose/Kotlin; PolyCompose also has F9 frame profiling. [NVGRenderer](https://github.com/Noamm9/NVGRenderer) is Kotlin-oriented for Fabric 1.21.11 HUD/overlay drawing.
- **Decision:** Control keeps vanilla `Screen`/`GuiGraphics` primitives. Adding Kotlin, a UI framework or NVGRenderer would weaken the standalone, lightweight identity and add compatibility surface. Revisit Cloth Config only if settings maintenance outweighs the dependency cost **(hypothesis)**.

## Renderer and optimizer compatibility

- **VulkanMod:** [incompatible mods wiki](https://github.com/xCollateral/VulkanMod/wiki/Incompatible-mods) lists Sodium as never supported and Iris as Sodium-dependent/incompatible; mods using OpenGL calls are "guaranteed to be broken". The list is dated 2024; treat 1.21.11 details as version-dependent. [Modrinth](https://modrinth.com/mod/vulkanmod) lists 1.21.9–1.21.11.
- **Iris:** [official FAQ](https://www.irisshaders.dev/) says Vulkan mods are incompatible and will crash. Iris 1.21.11 builds exist; pairings matter — issue reports show Sodium 0.8.13/0.8.14-beta with Iris 1.10.7 failing at load ([Sodium #3845](https://github.com/CaffeineMC/sodium/issues/3845), [Iris #3270](https://github.com/IrisShaders/Iris/issues/3270)). Control should flag mixed stacks, not offer "enable optimizations".
- **Sodium:** 0.8.15 for 1.21.11 exists ([release](https://github.com/CaffeineMC/sodium/releases/tag/mc1.21.11-0.8.15)); scope is rendering engine replacement. It declares VulkanMod incompatible ([fabric.mod.json](https://github.com/CaffeineMC/sodium/blob/dev/fabric/src/main/resources/fabric.mod.json)).
- **Polydium:** [repository](https://github.com/Polyfrost/Polydium) backports Mojang's Vulkan implementation to 1.21.11–26.1.2. Whether Polydium and VulkanMod coexist is **unverified**; treat as unsupported until tested. No Polydium + Iris claim.
- **ImmediatelyFast:** [README](https://github.com/RaphiMC/ImmediatelyFast) targets immediate-mode rendering (entities, block entities, particles, text, GUI/HUD). Current VulkanMod coexistence is ambiguous/version-specific ([issue comment](https://github.com/xCollateral/VulkanMod/issues/46)); older wiki entries list an old build. It also lists LunarClient/LabyMod as known incompatibilities ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/immediatelyfast)).
- **Popular clients:** [Lunar Client](https://www.lunarclient.com/news/how-to-add-your-own-mods-to-lunar-client) supports some third-party Fabric mods and warns others break; specific 1.21.11 Control support is unverified. Feather is now [Dawn](https://feathermc.com/); no authoritative arbitrary-mod compatibility list was found. Avoid loader-internal assumptions **[secondary evidence]**.

## Recommended boundaries (for 0.2.1+)

1. Keep Inspector read-only-first: exact duplicate vs possible contextual conflict, one-at-a-time rebind, free-key suggestions. No remapper duplication.
2. Make Pack X-Ray the strongest differentiator: winning provider, shadowed candidates, pack order, hidden mod packs, honest complex-model notes, bounded previews. Use reload hooks, not polling.
3. Keep Change Receipt scoped to observed mod/settings differences and sanitized non-causal reports; do not add filesystem backup/restore or line-by-line config diffs.
4. Keep Performance Lab opt-in and reproducible: environment fingerprint, known-stack cautions (VulkanMod + Sodium/Iris, mismatched pairs), duration-aware comparisons, no automatic graphics changes or optimizer.
5. Offer optional discovery/integrations only through public APIs or mod-ID checks: Mod Menu screen entry, component detection, safe config notes. Do not reflect into renderer internals or use Hotwire's API without license review.
