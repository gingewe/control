# Third-Party Notices

Control is original code by the Control project (MIT License). No code or assets from OneConfig, OneClient, Hotwire, PowerToys or NoxPhone were copied.

Build and runtime dependencies:

| Component | Usage | License | Source |
| --- | --- | --- | --- |
| Fabric Loom (`net.fabricmc.fabric-loom-remap` 1.17.21) | Gradle build plugin | Apache-2.0 | https://github.com/FabricMC/fabric-loom |
| Gradle Wrapper 9.8.2 | Build tool wrapper (committed wrapper scripts/JAR) | Apache-2.0 | https://gradle.org/ |
| Fabric Loader 0.20.1 | Mod loader (runtime dependency) | Apache-2.0 | https://github.com/FabricMC/fabric-loader |
| Fabric API 0.141.7+1.21.11 | Public events/keybinding/HUD/screen APIs (runtime dependency) | Apache-2.0 | https://github.com/FabricMC/fabric-api |
| SpongePowered Mixin (bundled with Fabric Loader) | Mixin annotations and application | MIT | https://github.com/SpongePowered/Mixin |
| MixinExtras | Bundle used by Fabric ecosystem | MIT | https://github.com/LlamaLad7/MixinExtras |
| Gson 2.13.2 | JSON config serialization (matches Minecraft's bundled version) | Apache-2.0 | https://github.com/google/gson |
| JUnit Jupiter 6.1.3 / JUnit Platform Launcher 6.1.3 | Unit tests only | EPL-2.0 | https://github.com/junit-team/junit-framework |
| Mod Menu 17.x | Optional, not bundled, not required; invoked only if installed via its public API | MIT | https://github.com/TerraformersMC/ModMenu |

Test-only compatibility dependencies (not bundled, not required at runtime; loaded only by the optional `-PcontrolCompatMods` game test): Sodium 0.8.15+mc1.21.11 (LGPL-3.0), Iris 1.10.8+mc1.21.11 (LGPL-3.0), ImmediatelyFast 1.14.4+1.21.11 (LGPL-3.0), Mod Menu 17.0.1 (MIT), Text Placeholder API 2.8.2+1.21.10 (MIT), Reflect 1.6.2 (MIT, dev runtime only). Isolated production startup checks also used downloaded mods that are not build or test dependencies in the repository and are not bundled or copied: Hotwire `0.9.8.1-beta.2+mc1.21.1-1.21.11` (LicenseRef-Modified-Polyform-Strict-1.0.0), VulkanMod `0.6.8+1.21.11` (LGPL-3.0), OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, fabric-language-kotlin `1.14.4` and Polycompose `3.2.1` (confirm exact upstream license texts before reusing any test artifacts in distributions).

Research references (facts attributed in `docs/research/2026-12-15-*.md` and `docs/research/2026-12-16-competitive-and-vulkan.md`; no code or assets copied from NoxPhone+, its upstream or any competing mod):

- NoxPhone+ public repository `tech2488-stack/Noxphonemodtest` and upstream `sillyuh0-bit/phone-mod` (license/permission status unresolved; inspiration-only, no reuse).
- Hotwire public repository/license, Control Freak, Input Tweaks, GUI Inspector, ConfigGuard, Scope Launcher, Sodium, Iris, ImmediatelyFast, Polydium, VulkanMod, Beryl, BadOptimizations, ModernFix, C2ME, EntityCulling, FerriteCore, Spark, ModLint, FPS Inspector, Packscope, Crash Assistant and others linked in the research documents.

Design inspiration (no code or assets used):

- Microsoft PowerToys — https://github.com/microsoft/PowerToys
- Polyfrost OneConfig — https://github.com/Polyfrost/OneConfig
- OneClient — https://polyfrost.org/projects/oneclient
- Hotwire — https://modrinth.com/mod/irenehotwire

## License review summary

- Control's own source code, UI drawing, icons, translations, documentation and branding assets (including the Core Cube logo concepts in `docs/branding/` and the mod icon) are original work by the Control project and are released under the MIT License (`LICENSE`). No Windows, PowerToys, Minecraft or other proprietary logo or texture was copied.
- The build packages the MIT license inside the production JAR as `LICENSE_control`; no third-party JARs, native libraries, mod code or assets are bundled.
- OneConfig, OneClient, Hotwire and PowerToys are inspiration and compatibility targets only. Control does not depend on, bundle, copy or link their code or assets. Hotwire's modified PolyForm Strict license was reviewed for research; Control does not copy or use Hotwire code or its API.
- Optional integration and compatibility mods are separate downloads under their own licenses and remain optional. Test-only mods are not distributed with Control.
- NoxPhone+ research found no verified sufficient reuse license for its code, assets, fonts, audio or native components; none are used in Control, Lens or Swift.

Minecraft is a trademark of Mojang Studios. Control is not affiliated with Mojang or Microsoft.
