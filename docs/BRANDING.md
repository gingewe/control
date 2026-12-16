# Control branding and logo concepts

Updated: 2026-12-16 (`0.3.2-alpha`; branding unchanged from 0.3.1). All assets are original Control work created from code and geometry. No Windows, PowerToys, Minecraft or other proprietary logo or texture was copied.

## Selected mark: Core Cube

The selected Control mark is an **isometric voxel cube with an inset dark core and a power glyph**: three shaded cube faces (light top, mid left, deep right) frame a dark circular core holding a bold power symbol. It reads as a Minecraft-inspired power block without using any vanilla block texture, and the power symbol connects the mark to Control's utility-suite purpose.

Why it was selected:

- **Recognizable at small sizes**: the 16×16 in-game mask stays legible in the 22 px sidebar mark; the power glyph remains clear at 32 px and 128 px.
- **Consistent across surfaces**: the same geometry drives the mod icon tile, the in-game dashboard mark (tinted by the active accent), and the vector website lockup.
- **Original and neutral**: built from simple geometric faces, a circle and a power glyph; no four-square Windows-style grid remains. The Overview navigation icon was also changed from four equal squares to a three-panel dashboard layout.

## Concepts explored

| Concept | Idea | Strengths | Limitation |
| --- | --- | --- | --- |
| **A. Core Cube** (selected) | Isometric voxel block + inset core disc + power glyph | Strong at 16/22 px, clearly "block + control", works with accent tints | Visually busier than a flat glyph at 512 px, deliberate pixel style |
| **B. Power Prism** | Isometric split-facet cube with a bright lightning bolt | Energetic, simple silhouette | Bolt shape competes with small-size legibility; less directly about control |
| **C. Mech Block** | Front-facing beveled technical block with vents, rivets and coring | Most "mechanical core" and smallest-size legibility | Less voxel/isometric; front-facing block feels more industrial than Minecraft-inspired |

Concept source files and exports:

- `docs/branding/concepts/concept-a-core-cube.svg` and `-128.png`, `-32.png`, `-512.png`, `-icon-128.png`
- `docs/branding/concepts/concept-b-power-prism.svg` and the same sizes
- `docs/branding/concepts/concept-c-mech-block.svg` and the same sizes

## Production assets

| Asset | Path | Use |
| --- | --- | --- |
| Vector logo mark | `docs/branding/control-logo.svg` | Website / documentation / README |
| Raster mark | `docs/branding/control-logo-{64,128,256,512}.png` | Website, social, docs |
| Website lockup | `docs/branding/control-logo-lockup.svg` | Website header / hero |
| Mod icon | `src/main/resources/assets/control/icon.png` (also `docs/branding/control-icon-128.png`) | Fabric mod icon (`fabric.mod.json` `icon`), Mod Menu, launchers |
| In-game mark | `UiDraw.brand(...)` with the 16×16 `BRAND_MASK` | Sidebar brand mark and About hero; tinted by the active accent palette |

Design-tool notes: Figma was not connected in this environment, so the concepts were created with a deterministic pixel/vector generator (code is local evidence under `artifacts/phase5/branding/generate_logos.py`), exported to SVG/PNG, and assembled in a Freebuff design board for comparison. The generator uses no third-party artwork.

## Implementation notes

- `UiDraw.brand` draws the 16×16 mask using simple `GuiGraphics.fill` calls; no textures, shaders or framebuffers are added. The palette is derived from the active accent: light face = `accentText`, left face = `accent`, right face = darkened `accent`, core = input background, glyph = text color.
- `fabric.mod.json` declares `"icon": "assets/control/icon.png"`.
- `ProductionJarPackagingTest` checks the icon entry and the single-JAR rule; `CI` checks the icon entry in the production JAR.
- The verified `0.3.0-alpha` JAR was preserved locally in `artifacts/phase4-0.3.0/` before the candidate build.
