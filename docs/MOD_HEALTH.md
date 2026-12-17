# Mod folder health (read-only)

Control `0.3.3-alpha` uses a lightweight, read-only structural scan of the local `mods/` folder inside the existing **Change Receipt** page. It is not a new sidebar page or module and shares Change Receipt's local metadata approach. No mods are loaded, executed, changed, downloaded or deleted.

## What it checks

The scan combines two read-only sources:

1. **Fabric Loader resolved metadata** (`FabricLoader.getAllMods()`, converted by `ModHealthService` into a sanitized `ModHealthSnapshot`): active mods, nested jar mods, `provides` aliases, built-in modules, and Loader-evaluated `ModDependency.matches` version predicates. This is the source of truth for dependency, break and conflict checks.
2. **Top-level `mods/*.jar` files** opened with `ZipFile`: `fabric.mod.json` and ZIP entry names for installed-file checks.

Checks and severities:

- unreadable or non-ZIP `.jar` files (ERROR);
- missing, malformed, non-object, oversized (> 256 KB) or id-less `fabric.mod.json` (ERROR);
- missing mod version (WARNING);
- duplicate mod IDs across installed JARs (ERROR), and an installed JAR whose ID is already loaded from another file (ERROR);
- missing required dependencies (`depends`) against Loader's resolved mod list, including version-range mismatch (WARNING); built-in modules and `provides` aliases satisfy dependencies;
- declared `breaks` whose installed version matches the declared range (ERROR); reciprocal declarations are deduplicated as "Mutual declared break";
- declared `conflicts` whose installed version matches the declared range (INFO, soft: Fabric Loader does not block loading); reciprocal declarations are deduplicated as "Mutual declared conflict";
- non-matching version ranges produce no issue;
- `environment: "server"` mods in the client `mods/` folder or active in the client environment (WARNING);
- declared mixin configs and access wideners that are missing from the same JAR (WARNING);
- duplicate `assets/` or `data/` resource paths between different JARs (INFO: resolved by mod order, usually harmless);
- installed JARs that are not loaded in this session (INFO: not dependency-verified; restart Minecraft and scan again);
- nested jar entries are noted; nested mods are taken from Loader's resolved metadata, not read directly.

Installed files (`jarsScanned`) and actively loaded mods (`activeMods`, excluding built-in modules) are reported separately; the report also shows `nestedMods` and `builtinMods`.

## What it does not do

- It does not load mod classes, run Mixin, inspect nested jar contents directly, parse access wideners, or diagnose crashes.
- It does not verify dependencies of installed JARs that are not active in the current session.
- Resource-path overlaps are informational; two mods may intentionally ship the same path.
- It does not check server-side mods, world data, player data or remote modpacks.
- Findings are hints, not proof that a mod caused a crash. The report says so explicitly.

## Bounds and privacy

- Max 512 JARs, 256 KB metadata per JAR, 20,000 ZIP entries per JAR, 50,000 tracked resource paths, 200 reported issues, 40 resource-overlap issues, 4096 resolved mods, 128 dependencies per mod, 20,000 dependency checks, 64 provides per mod and 32 mixin checks. Truncation is reported in the result.
- The report contains only folder-relative JAR names, mod IDs/names/versions, resource paths and structural messages. It never includes absolute filesystem paths, player names, server addresses, world names, chat or tokens.
- The scan runs only when the user presses **Scan mods folder**. It performs no network access and writes no files. **Copy health report** copies the sanitized plain-text report to the clipboard only when pressed.
- The scan runs asynchronously on a single daemon worker (`Control-ModHealth`) so the render thread is not blocked. The latest result is kept across page switches and screen reopen until the client stops.
- The UI shows the summary (wrapping up to two lines when needed) and up to six issue lines; the full report is available through the copy button.

## Implementation

- Pure Java (`src/main/java/com/gingewe/control/health`): `ModHealthIssue`, `ModHealthReport`, `ModHealthScanner`, `ModHealthSnapshot`, `ResolvedMod`, `ResolvedDependency`.
- Client wrapper (`src/client/java/com/gingewe/control/client/ModHealthService.java`): resolves `<game dir>/mods`, builds the sanitized Loader snapshot and runs the scan asynchronously.
- UI: `ControlHomeScreen.drawModHealthCard` in `drawReceiptPage`; fields `modHealthReport`, `healthScanButtonX/Y/W/H`, `healthCopyButtonX/Y/W/H`.
- Tests: `ModHealthScannerTest` (9 tests: clean folder with built-ins/`provides`/present mixin/access widener, duplicate IDs, missing dependency, version-range mismatch, declared breaks/conflicts present/absent, mutual dedup, malformed/unreadable/non-Fabric/oversized JARs, missing mixin/access widener, server-only, resource overlap INFO, installed-not-loaded INFO, missing folder, nested jars, sanitized report) and the Change Receipt GameTest section with synthetic JARs, async completion, separate counts, page preservation, clipboard copy and screenshot `12d-home-receipt-health.png`.

## Verified (2026-12-17, 0.3.3-alpha)

- `./gradlew build --console=plain`: 89 unit tests pass, including 9 `ModHealthScannerTest` tests and 3 `FrameHistoryTest` tests.
- Clean GameTest: 384 checks pass, 0 failures; screenshot `12d-home-receipt-health.png` reviewed (summary wraps cleanly, issue lines visible).
- Compatibility GameTest: 396 checks pass, 0 failures.
- Real isolated OneClient health verification with a temporary probe mod (local isolated copy; personal install untouched): **149 JARs installed, 407 mods loaded, 0 errors, 0 warnings**, 2 INFO resource overlaps (`respackopts`/`modmenu`, `shieldstatus`/`shieldfixes`); full OneClient startup `STARTUP_OK`; Vulkan confirmed on NVIDIA GTX 1660 SUPER.

## Manual follow-up

- Owner visual/interactive pass with `control-0.3.3-alpha.jar` on the real OneClient `1.4.45`/Vulkan install.
- Decide whether nested-jar file-level scanning is worth the added complexity; nested mods are already covered through Loader metadata.
