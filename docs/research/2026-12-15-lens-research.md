# Lens — smart-glasses mod research (separate future project)

Date: 2026-12-15. Scope: an original, lightweight Fabric 1.21.11 client mod. **Lens is not implemented in Control**, and nothing in the NoxPhone+ project was modified. Facts are from inspected public pages/source metadata; hypotheses are marked.

## NoxPhone+ identification and licensing facts

- Candidate public repository: [tech2488-stack/Noxphonemodtest](https://github.com/tech2488-stack/Noxphonemodtest). Its [README](https://raw.githubusercontent.com/tech2488-stack/Noxphonemodtest/main/README.md) is titled **NoxPhone+** and describes a client-side NoxPhone mod for Minecraft Java 1.21.11, Fabric and Java 21. It credits original NoxPhone by **noxcoded (Nox)** and links upstream [sillyuh0-bit/phone-mod](https://github.com/sillyuh0-bit/phone-mod).
- `fabric.mod.json` in that repository declares `"id": "phone"`, version `1.18.2`, author `noxcoded`, and `"license": "MIT"`.
- [LICENSING.md](https://raw.githubusercontent.com/tech2488-stack/Noxphonemodtest/main/LICENSING.md) states that the original Fabric metadata declares MIT, but the complete upstream copyright and permission notice was not available in the inspected source. It asks maintainers to obtain/preserve the correct notice and confirm permission to redistribute original assets and code before publication. It does not invent a notice or grant third-party rights.
- Bundled notices exist under `src/main/resources/META-INF/licenses/` (DeepFilterNet Apache/MIT, nnnoiseless GPL/runtime/notices/Rust copyright) and `src/main/resources/assets/phone/licenses/` (Anton, Gelasio, Inter/Noto OFL font licenses). Audio dependencies are bundled as `META-INF/jars/concentus-1.0.2.jar`, `jaad-0.8.7.jar`, `jlayer-1.0.1.4.jar`.
- Native/audio assets include `win32-x86-64/DeepFilterNet3_onnx.tar.gz`, `noxphone_df.dll`, `noxphone_nn.dll`; LICENSING.md says DeepFilterNet/nnnoiseless binaries and models require separate source/provenance/license verification. It calls the inventory preliminary, not a legal/security review.
- Upstream [sillyuh0-bit/phone-mod](https://github.com/sillyuh0-bit/phone-mod) has no repository-level license shown by the GitHub API and no root README/license file in the inspected tree (only font OFL files under `assets/phone/licenses`). A `phone` module contains the original source.

### Reuse status

| Component (observed in NoxPhone+ tree) | Examples | Status for Lens |
| --- | --- | --- |
| Phone data/settings/app logic | `Phone.java`, `PhoneData.java`, `Settings.java`, `SettingsApp.java`, `PhoneScreen.java` | **Inspiration only** until the upstream copyright/permission notice and project license are confirmed in writing. Do not copy code. |
| Rendering/HUD helpers | `PhoneRenderer.java`, `PhoneScreenTexture.java`, `DynImage.java`, `Frames.java`, `FramePace.java`, `Theme.java`, `Widgets.java`, `TextField.java` | **Inspiration only.** Original Lens renderer must use documented Fabric/vanilla APIs. |
| World mixins/camera/game renderer hooks | `GameRendererMixin.java`, `GuiRendererMixin.java`, `ItemInHandRendererMixin.java`, `LevelRendererLightMixin.java`, `PhoneMesh.java`, `PhonePlacement.java` | **High-risk, not reusable.** Avoid direct OpenGL/custom world projection for Iris/VulkanMod safety. |
| Networking/relay/voice | `RelayClient.java`, `Net.java`, `CallManager.java`, `AudioIO.java`, `Microphone.java`, `DeepFilter*`, `nnnoiseless`, native DLLs | **Not reusable** and out of scope for local Lens HUD. Native/bundled terms unverified. |
| Fonts/icons/assets | `assets/phone/licenses/*`, `assets/phone/**` | **Inspiration only** even for OFL fonts until attribution and redistribution terms are verified. Use own or clearly licensed assets. |
| General ideas (glasses-like HUD, compact cards, status widgets) | N/A | **Reusable ideas**; independent implementation is required under clean-room practice. |

**Conclusion:** no NoxPhone+ code, assets, textures, sounds or native libraries have a verified sufficient license basis for reuse today. Lens must be clean-room and original unless explicit permission and complete notices are obtained.

## Original Lens architecture (hypothesis / proposal)

**Goal:** a lightweight client-side "glasses" HUD: small screen-space cards (time/coords/direction, optional waypoint, notification pill, focus/visibility mode), no phone simulator, no accounts/relay/voice.

- **Platform:** Fabric 1.21.11, Java 21, Fabric API only extra required dependency; client-only source set.
- **HUD rendering:** Fabric 1.21.11 [`HudElementRegistry`](https://maven.fabricmc.net/docs/fabric-api-0.141.4+1.21.11/net/fabricmc/fabric/api/client/rendering/v1/hud/HudElementRegistry.html) with `HudElement` instances attached to explicit vanilla layers (`VanillaHudElements.MISC_OVERLAYS` / `BOSS_BAR`, or ordered with `addFirst`/`addLast`). Docs: [Fabric HUD guide 1.21.11](https://github.com/FabricMC/fabric-docs/blob/main/versions/1.21.11/develop/rendering/hud.md). `HudRenderCallback` is deprecated since 0.116.
- **Drawing:** vanilla `GuiGraphics` fills/scissors/text only; `Matrix3x2fStack` for HUD `PoseStack` replacement in 1.21.8+ ([rendering concepts](https://docs.fabricmc.net/develop/rendering/basic-concepts)). No custom shaders, framebuffers, direct `GL11`, or world-space projection.
- **Configuration:** vanilla `Screen` subclass ("Lens HUD editor") that edits anchors, opacity, scale and visibility, then writes atomic local JSON. Runtime HUD only reads cached config; no per-frame file access. See [custom screens guide](https://docs.fabricmc.net/1.21/develop/rendering/gui/custom-screens).
- **State:** local player/level facts only while in gameplay; hide in menus/text-entry/full-screen screens or when configured. No chat/player name/server capture by default.
- **Local HUD needs no networking.** Optional server markers (if ever added): versioned `CustomPacketPayload` S2C/C2S with capability gating, validation of untrusted client packets on servers, and graceful no-op when absent ([Fabric 1.21.11 networking guide](https://github.com/FabricMC/fabric-docs/blob/main/versions/1.21.11/develop/networking.md)). Do not implement until a concrete need exists.
- **Performance:** no per-frame allocations in the hot render path (pre-sized arrays/cached strings), hidden/disabled overlay does one boolean check, no timers/polling when hidden. Persist only on user edits.

## Compatibility risks

- **Sodium:** HUD-only vanilla drawing is low risk; no terrain/buffer hooks. Since Sodium 0.6.0 Indium is unnecessary/incompatible ([Indium README](https://github.com/comp500/Indium/blob/1.21.x/main/README.md)). Do not compile against Sodium.
- **Iris:** shader packs change projection/world rendering; keep HUD in screen space. Older reports show FOV/positioning bugs in third-party overlays ([Iris #1737](https://github.com/IrisShaders/Iris/issues/1737)) — not proof of current breakage, but a reason to avoid custom projection matrices.
- **VulkanMod:** [incompatible list](https://github.com/xCollateral/VulkanMod/wiki/Incompatible-mods) warns mods using OpenGL calls can break; Iris FAQ says Vulkan mods are incompatible ([Iris FAQ](https://www.irisshaders.dev/)). Fabric HUD/Screen APIs are the safest choice, but VulkanMod behavior needs real testing before any claim.
- **NVGRenderer:** [NVGRenderer](https://github.com/Noamm9/NVGRenderer) offers polished shapes for Fabric 1.21.11 but adds Kotlin and a third-party render layer; reject for the lightweight default **(hypothesis)**.

## Clean-room next steps (no implementation in Control)

1. Confirm whether the owner's "NoxPhone+" refers to this repository or a private project; if reuse is desired, obtain the missing upstream license/permission notice first.
2. Write a Lens-specific design doc and prototype pure-Java layout logic with unit tests.
3. Build an isolated Fabric 1.21.11 prototype using only `HudElementRegistry` + `GuiGraphics`/`Screen`; test clean, Sodium+Iris, and later VulkanMod/Polydium if available.
4. Keep Lens a separate repository and installable mod; Control may list Lens as an optional detected component only.
