# Control

[![Build](https://github.com/gingewe/control/actions/workflows/build.yml/badge.svg?branch=dev)](https://github.com/gingewe/control/actions/workflows/build.yml)

Control is an independent, client-side utility suite for **Minecraft Java Edition 1.21.11** on **Fabric**. It gives players one native dashboard for small diagnostic tools: inspecting keybinds and screens, finding out which resource pack supplies a block, recording local performance observations and comparing mod or setting changes without touching the server or the player's account.

Control is inspired by Microsoft PowerToys, OneConfig, OneClient and Hotwire. Those projects are **inspiration and compatibility targets only**. Control is original code, has no mandatory dependency on them and does not bundle or copy their code or assets.

> **Status:** `0.4.0-alpha` is a local candidate for owner testing. No public binary release is published. Build the mod from source with the instructions below.

## Highlights

| Feature | What it does |
| --- | --- |
| **Control Home** | Graphite/charcoal dashboard with a minimal six-entry sidebar: Overview, Tools, Diagnostics, Performance Lab, Settings and About. **Tools** is a searchable card hub for Inspector, Quick Actions, Pack X-Ray, Sound Inspector, Input Scope and Modules, with favorites and optional pinned sidebar shortcuts. **Diagnostics** groups Change Receipt and Mod Health. Original **Core Cube** brand mark and mod icon, global search without automatic focus stealing, original icons, customizable accents, reduced motion and direct enable controls on disabled pages. |
| **Input Scope** *(experimental, off by default)* | Shows where an armed `Space` or `E` press is observed to travel in Minecraft. Bounded trace, text-entry guard, never records characters or cancels input. |
| **Inspector** | Shows the previous screen and its widgets, resolves keybind origins, separates confirmed, potential and context-separated conflicts, and rebinds one selected key or mouse button. Includes free-key suggestions. |
| **Quick Actions** | Searchable palette for Control pages, local copy actions, vanilla settings screens, keybinds and mod config screens through Mod Menu when installed. |
| **Pack X-Ray** | Inspects the block under the crosshair through blockstate, model and texture resource stacks. Shows the winning pack and shadowed candidates, with bounded multi-color texture previews (fixed 1.21.11 `blit` UV range in 0.3.0; PNG-only precheck and no error-preview caching in 0.3.1) and honest notes. Resource-pack inspection only, not hidden world data. |
| **Sound Inspector** | Read-only sound-event resolver over active `sounds.json` pack layers: shows append/replace merges, winning and shadowed packs, missing `.ogg` warnings, event references, translated subtitles and up to 8 variants. Searchable event list, selected-event preview through the UI channel, and a compact mixer for the 11 vanilla sound channels in 5% steps (saved to `options.txt`, same as vanilla Sound settings). No per-sound volume overrides, mute lists or presets. |
| **Performance Lab** *(opt-in, off by default)* | Per-frame `GameRenderer` hook sampling, time-based live FPS statistics (10 s window, bounded at 8192 samples; 200-tick ring), separate average FPS and `MINECRAFT NOW` cards, millisecond frame-time graph axis with a time-based 15 s graph (`FrameHistory`, worst frame per 250 ms bucket), whole-recording benchmark statistics with active/elapsed time and frame count, paused-state reporting, responsive A/B comparison, Polydium-aware environment notes and sanitized local diagnostics. |
| **Change Receipt** | Saves a local baseline of installed mods and supported Minecraft settings, shows exact differences, copies a sanitized non-causal support report, and scans local `mods/` metadata read-only using Fabric Loader's resolved mod list (nested mods, `provides` aliases, built-ins, version predicates; installed vs active counts; hard breaks vs soft conflicts; missing mixin/access-widener files; server-only mods; informational resource overlaps). Findings can be expanded (`Show all N` / `Show less`) with wrapped lines and scrolling. Never loads, changes or downloads mods. |

Detailed feature notes, limits and verification results are in the [documentation index](docs/README.md). Branding assets and logo concepts are in [docs/BRANDING.md](docs/BRANDING.md).

## Screenshots

All captures are from the isolated `0.4.0-alpha` Fabric Client GameTest runs. They show the test world and synthetic test data only. Open the [screenshot index](docs/screenshots/README.md) for source capture names.

| Overview | Tools |
| :---: | :---: |
| [![Control Home overview](docs/screenshots/overview.png)](docs/screenshots/overview.png) | [![Tools hub with pinned shortcut](docs/screenshots/tools.png)](docs/screenshots/tools.png) |
| **Diagnostics** | **Pack X-Ray** |
| [![Diagnostics with Change Receipt and Mod Health](docs/screenshots/diagnostics.png)](docs/screenshots/diagnostics.png) | [![Pack X-Ray texture preview](docs/screenshots/pack-xray.png)](docs/screenshots/pack-xray.png) |
| **Sound Inspector** | **Performance Lab** |
| [![Sound Inspector channel mixer](docs/screenshots/sound-inspector.png)](docs/screenshots/sound-inspector.png) | [![Performance Lab live FPS cards](docs/screenshots/performance-lab.png)](docs/screenshots/performance-lab.png) |

## Requirements and installation

- Minecraft Java Edition **1.21.11**
- Fabric Loader **0.20.1** or newer
- **Fabric API** `0.141.7+1.21.11` (the only additional required dependency)
- Java **21**
- Client only; do not install on a server

No public JAR is released yet. Build it locally:

```bash
# Git Bash, Linux or macOS
./gradlew build
```

```bat
:: Windows cmd or PowerShell
gradlew.bat build
```

Install **only** `build/libs/control-0.4.0-alpha.jar` in your Minecraft `mods` folder. The build intentionally does not create a sources JAR: a JAR with a mod metadata file and mixin configs but no compiled classes is treated as a broken mod by Fabric Loader. `build/libs` must contain only the production JAR.

## Usage

- `F10` opens Control Home in gameplay (rebindable). `/control` is always available as a client-side fallback command.
- Existing saved hotkeys are preserved. A custom binding already saved in vanilla `options.txt` takes priority over stale Control configuration.
- `I` arms Input Scope for 5 seconds when that experimental module is enabled.
- `Ctrl+K` opens Quick Actions from any Control Home page.
- In Control Home: type to search (search never takes focus automatically on page open or switch), `Tab` toggles search focus, `Up`/`Down` moves or scrolls, `Enter` activates, `Left`/`Right` cycles the six primary pages and `Esc` closes or cancels. Mouse click and wheel scrolling are supported.
- On **Tools**, search cards, use the **All**/**Favorites** chips, click the star to favorite a tool and the pin to add an optional sidebar shortcut. Pinned shortcuts appear under **SHORTCUTS** in the sidebar. Existing pages and deep links such as `/control open modules`, `/control open receipt`, `/control open actions`, `/control open xray`, `/control open perf`, `/control open sounds` and `/control open diagnostics` still work.

## Compatibility summary

Verified in isolated Minecraft instances on 2026-12-17. See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md) and [docs/TESTING.md](docs/TESTING.md) for versions and exact results.

| Environment | Status |
| --- | --- |
| Clean Fabric 1.21.11 | Verified: 539 automated client checks (72 screenshots) and 127 unit tests pass. |
| Sodium 0.8.15 + Iris 1.10.8 + ImmediatelyFast 1.14.4 + Mod Menu 17.0.1 | Verified together: 551 automated client checks (74 screenshots) pass, including real Mod Menu and Iris config-screen navigation, responsive comparison/scrollbar checks, four-color Pack X-Ray preview pixel checks, Sound Inspector override-pack checks and Tools/Diagnostics navigation checks. |
| Owner OneClient `1.4.45` + Polydium + Vulkan (manual, `0.3.3-alpha`) | Owner manual pass: Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export passed. Mod Health reported **145 JARs, 405 loaded mods, 0 errors, 0 warnings, 3 informational resource overlaps**. |
| Isolated OneClient `v2.0.682` 1.21.11 mod set (408 loaded mods; 0.3.3 health probe 149 JARs / 407 mods) | Production JAR (`control-0.3.3-alpha.jar`) startup verified with Hotwire, OneConfig, Polydium, Sodium and Iris loaded; no Control mixin errors. Mod Health reported 0 errors / 0 warnings on the isolated full set. Isolated `0.3.4` Polydium `1.4.43` lite Vulkan target reached world/sampling with no Control mixin errors. The owner's personal installation was not touched by automated runs. |
| VulkanMod `0.6.8+1.21.11` | Isolated production startup verified with Fabric API + Control (63 loaded mods, reached `Sound engine started`, no Control mixin errors). Interactive VulkanMod UI/gameplay rendering is not verified. |
| VulkanMod + Polydium | Not compatible in the isolated test: Polydium `1.4.43` declares a conflict with any VulkanMod version, and startup with the pair failed inside VulkanMod device enumeration. Use one renderer/optimizer stack at a time; no compatibility claim is made. |

Optional integrations are detected only when the other mod is installed and never become required dependencies. OneClient and other launchers or modpacks are shown as **Unknown** because Fabric does not expose reliable launcher metadata; Control does not guess a mod ID.

## Privacy and safety

Control has no accounts, telemetry, analytics, relay servers, network calls, token access or shell execution. All data stays local. Configuration, baselines and benchmark sessions use validated atomic saves with bounded sizes and `.corrupt` recovery; config and baseline backup copies are skipped above 1 MB. Pack X-Ray, change reports and the read-only mod folder health scan read local game metadata only; clipboard use happens only when the player presses a copy button.

Input Scope never records typed characters, chat, passwords or OS-wide input. It traces only while explicitly armed, auto-disarms after 5 seconds and stops immediately in text-entry screens. Read [SECURITY.md](SECURITY.md) for the full model.

## Development and documentation

Start with the [documentation index](docs/README.md):

- [Development guide](docs/DEVELOPMENT.md) — toolchain, commands and workflow
- [Architecture](docs/ARCHITECTURE.md) — source layout and technical contracts
- [Navigation, Tools and Diagnostics](docs/NAVIGATION.md) — sidebar, searchable tool cards, favorites, shortcuts, deep links and config v3
- [Branding and logo concepts](docs/BRANDING.md) — original Core Cube mark and assets
- [Audit 2026-12-16](docs/AUDIT_2026-12-16.md) — focused correctness, performance, security, privacy and compatibility audit
- [Tooling and capabilities](docs/TOOLING.md) — local skills, RTK, Serena/MCP and Freebuff workflow notes
- [Testing](docs/TESTING.md) — automated results and the owner testing checklist for OneClient, Polydium/Vulkan and normal Fabric clients
- [Compatibility](docs/COMPATIBILITY.md) — verified versions and limits
- [Pack X-Ray](docs/PACK_XRAY.md), [Sound Inspector](docs/SOUND_INSPECTOR.md), [Performance Lab](docs/PERFORMANCE_LAB.md) and [Mod folder health](docs/MOD_HEALTH.md) — implementation details and limits
- [Roadmap](docs/ROADMAP.md) and [Backlog](docs/BACKLOG.md) — future work and known gaps
- [Research overview](docs/research/README.md) — competitor findings, Lens and Swift summaries, opportunities, architecture and milestones; [next-capability research (2026-12-17)](docs/research/2026-12-17-next-capabilities.md)
- [Changelog](CHANGELOG.md), [security](SECURITY.md), [third-party notices](THIRD_PARTY_NOTICES.md)

### Build and checks

```bash
./gradlew build                  # compile, unit tests and remapped production JAR
./gradlew runClient              # local development client
./gradlew runClientGameTest      # isolated 539-check client suite in a flat test world
./gradlew runClientGameTest -PcontrolCompatMods   # optional 551-check compatibility suite
```

GitHub Actions runs `./gradlew build --console=plain` on Java 21, validates the Gradle wrapper, verifies that the single artifact is a production JAR containing the mod metadata, mixin config, license, icon and entry point, with no source files, and scans tracked files for local user paths and credential patterns. Actions are pinned to full commit SHAs and Dependabot is configured for Actions and Gradle. CI does not upload a release or publish to Modrinth. Client game tests require a display/GPU and are run locally.

## Known limitations

- `0.4.0-alpha` is a candidate for owner testing. The owner manual pass covered `0.3.3-alpha` (Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison, diagnostic export); human visual/interactive checks for `0.4.0-alpha` (and the retained `0.3.6-alpha` navigation and `0.3.5-alpha` Sound Inspector) in OneClient `1.4.45`/Vulkan remain open; see [docs/TESTING.md](docs/TESTING.md).
- Tools favorites and sidebar shortcuts are local config lists only: up to 8 favorites and 4 shortcuts, no drag reordering or cloud sync. The sidebar keeps six primary entries; tool pages remain reachable from Tools, Quick Actions and deep links.
- Sound Inspector is diagnostic plus vanilla channel mixing only: it does not add per-sound volume/mute/frequency, presets, zones or profiles. Preview always uses the UI and Master channels; playback category is chosen by game code or `/playsound`, not `sounds.json`. Missing `.ogg` files are listed with a warning, and event references are shown without recursive expansion. Bounds are 16 layers, 24 variants, 32 notes, 1 MB per JSON layer and 8 displayed variants.
- Control's overhead was measured only in an isolated Polydium `1.4.43` lite Vulkan high-FPS scenario (0.3.4 runtime code and the final 0.4.0 JAR: no measurable difference beyond noise); other scenes, GPUs and the owner's personal install are not covered.
- The 10 s live FPS window is bounded at 8192 samples, so at very high FPS it covers less than 10 s (~1.6 s at ~5000 FPS); `MINECRAFT NOW` is Minecraft's live 1-second FPS counter, not a per-frame instantaneous reading.
- Mod folder health uses Fabric Loader's resolved metadata for active mods and version predicates; installed JARs that are not loaded are not dependency-verified, and findings do not prove a crash cause.
- Pack X-Ray reports resource-pack candidates only; it does not show atlas stitching, animated `.mcmeta` frames, shader overrides or rendered models. Multipart selection is conservative and labeled.
- Performance Lab records local observations only. It does not optimize the game, change graphics settings or claim FPS gains without measured benchmarks.
- Input Scope remains experimental and disabled by default until a human manual pass and product decision.
- VulkanMod startup is verified in isolation, but interactive VulkanMod rendering is not. Polydium declares a conflict with VulkanMod; the pair failed isolated startup and is not claimed compatible.

## License

Control is licensed under the [MIT License](LICENSE). Copyright (c) 2026 gingewe. The license text is included in the built JAR as `LICENSE_control`.

Dependencies, optional integrations, test-only mods and research references are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). No code or assets from NoxPhone+, its upstream or any competing mod were copied.

Minecraft is a trademark of Mojang Studios. Control is not affiliated with Mojang or Microsoft.
