# Mod folder health (read-only)

Control `0.3.2-alpha` adds a lightweight, read-only structural scan of the local `mods/` folder inside the existing **Change Receipt** page. It is not a new sidebar page or module and shares Change Receipt's local metadata approach. No mods are loaded, executed, changed, downloaded or deleted.

## What it checks

The scan opens top-level `.jar` files in `<game dir>/mods` with `ZipFile` and reads only `fabric.mod.json` and ZIP entry names:

- unreadable or non-ZIP `.jar` files;
- missing, malformed, non-object, oversized (> 256 KB) or id-less `fabric.mod.json`;
- missing mod version;
- duplicate mod IDs across JARs;
- missing required dependencies (`depends`), ignoring built-in `minecraft`, `java` and `fabricloader`; `provides` satisfies a dependency;
- declared `breaks` / `conflicts` against mods present in the folder;
- `environment: "server"` mods in the client `mods/` folder;
- declared mixin configs and access wideners that are missing from the same JAR;
- duplicate `assets/` or `data/` resource paths between different JARs;
- nested jars (`META-INF/jars/*.jar`) are noted but not scanned.

## What it does not do

- It does not evaluate version ranges; a present dependency ID satisfies the check even if the version range would not match.
- It does not load mod classes, run Mixin, inspect nested jars, parse access wideners, or diagnose crashes.
- Resource-path overlaps are a structural hint; two mods may intentionally ship the same path.
- It does not check server-side mods, world data, player data or remote modpacks.
- Findings are hints, not proof that a mod caused a crash. The report says so explicitly.

## Bounds and privacy

- Max 512 JARs, 256 KB metadata per JAR, 20,000 ZIP entries per JAR, 50,000 tracked resource paths, 200 reported issues and 40 resource-overlap issues. Truncation is reported in the result.
- The report contains only folder-relative JAR names, mod IDs/names/versions, resource paths and structural messages. It never includes absolute filesystem paths, player names, server addresses, world names, chat or tokens.
- The scan runs only when the user presses **Scan mods folder**. It performs no network access and writes no files. **Copy health report** copies the sanitized plain-text report to the clipboard only when pressed.
- The UI shows the summary and up to six issue lines; the full report is available through the copy button.

## Implementation

- Pure Java (`src/main/java/com/gingewe/control/health`): `ModHealthIssue`, `ModHealthReport`, `ModHealthScanner`.
- Client wrapper (`src/client/java/com/gingewe/control/client/ModHealthService.java`): resolves `<game dir>/mods` and calls the scanner.
- UI: `ControlHomeScreen.drawModHealthCard` in `drawReceiptPage`; fields `modHealthReport`, `healthScanButtonX/Y/W/H`, `healthCopyButtonX/Y/W/H`.
- Tests: `ModHealthScannerTest` (clean folder, duplicate IDs, missing dependency, built-ins, `provides`, declared conflicts present/absent, malformed/unreadable/non-Fabric/oversized JARs, missing mixin/access widener, server-only, resource overlap, missing folder, nested jars, sanitized report) and the Change Receipt GameTest section with synthetic JARs and screenshot `12d-home-receipt-health.png`.

## Verified (2026-12-16, 0.3.2-alpha)

- `./gradlew build --console=plain`: 83 unit tests pass, including 6 `ModHealthScannerTest` tests and the `ReceiptDiffTest` oversized-baseline backup test.
- Clean GameTest: 377 checks pass, 0 failures; screenshot `12d-home-receipt-health.png` reviewed (health card, summary and issue lines visible after a partial scroll).
- Compatibility GameTest: 389 checks pass, 0 failures.
- Isolated production startup with `control-0.3.2-alpha.jar`: clean 49 mods, VulkanMod 63 mods, full OneClient set 408 mods; all `STARTUP_OK`.

## Manual follow-up

- Owner visual/interactive pass with a real mods folder containing a known duplicate or missing dependency.
- Decide whether version-range evaluation or nested-jar scanning is worth the added complexity; both are intentionally out of scope for this lightweight pass.
