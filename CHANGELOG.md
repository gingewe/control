# Changelog

## 0.1.0-alpha — 2026-12-15

First local alpha checkpoint for Minecraft 1.21.11 (Fabric, Java 21, official Mojang mappings).

### Added

- Fabric project scaffold with Gradle wrapper 9.8.2 and Loom 1.17.21 (`fabric-loom-remap`), Loader 0.20.1, Fabric API 0.141.7+1.21.11.
- Pure-Java module system (`ControlModule`, `ModuleRegistry`) with toggle lifecycle callbacks.
- Local config persistence (`ConfigStore`, `ControlConfig`): versioning, safe defaults, invalid value repair, `.corrupt` backup recovery, atomic save writes.
- Input Scope technical prototype: armed 5-second tracing for Space (jump) and E (inventory), bounded last-test memory, gameplay vs screen route correlation, text-entry disarm, bounded overlay renderer, three non-canceling client mixins plus Fabric screen/HUD events. Disabled by default and marked experimental.
- Control Home native UI: dark gradient layout, sidebar pages (Modules, Inspector, Quick Actions, Settings, About), searchable module list, module details, enable/disable controls, hotkey rebinding, config status.
- Inspector: previous-screen title/class/source/widgets, keybind list with overlap detection and filter, Mod Menu optional integration.
- Quick Actions palette: Control pages, vanilla settings screens, keybind and installed mod metadata search, optional mod config screens, explicit local utility actions (copy version info, clear trace).
- Unit tests (28) for config, Input Scope logic, keybind inspector, action registry and module registry.
- Documentation set (`README.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `TESTING.md`, `COMPATIBILITY.md`, `SECURITY.md`, `BACKLOG.md`, `THIRD_PARTY_NOTICES.md`, `HANDOFF.md`), updated `AGENTS.md`, and GitHub Actions build workflow.

### Verified

- `./gradlew build` passes; 28 tests pass.
- Dev client starts to title screen with Control loaded; no mixin or Control errors in `run/logs/latest.log`.
- Built JAR: `build/libs/control-0.1.0-alpha.jar`; mixin annotations verified remapped to intermediary targets.

### Not yet verified

- All manual runtime, UI visual, gameplay input, privacy, persistence-in-game and mod compatibility checks. See `TESTING.md`.
