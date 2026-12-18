# Control documentation

This folder contains the development, verification, branding and research documentation for Control `0.4.0-alpha`. User-facing setup and an overview live in the root [README](../README.md).

## Project and design

- [Architecture](ARCHITECTURE.md) — source layout, data flow and technical contracts
- [Navigation, Tools and Diagnostics](NAVIGATION.md) — primary sidebar, searchable tool cards, favorites, sidebar shortcuts, deep links and config v3 (including the 0.4.0 shared model and UX refinements)
- [Screenshots](screenshots/README.md) — verified 0.4.0-alpha UI captures shown in the root README
- [Branding and logo concepts](BRANDING.md) — original logo concepts, selected Core Cube mark and asset paths
- [Roadmap](ROADMAP.md) — completed milestone and future work
- [Backlog](BACKLOG.md) — known gaps and manual follow-ups
- [Changelog](../CHANGELOG.md) — full milestone history
- [Security and privacy](../SECURITY.md) — data handling and safety rules
- [Third-party notices](../THIRD_PARTY_NOTICES.md) — licenses, optional mods and research references

## Development and verification

- [Development guide](DEVELOPMENT.md) — toolchain, commands, workflow and 1.21.11 API notes
- [Tooling and capabilities](TOOLING.md) — local skills, RTK, Serena/MCP, Freebuff tools and workflow notes
- [Audit 2026-12-16](AUDIT_2026-12-16.md) — focused correctness, performance, security, privacy and compatibility audit
- [Testing](TESTING.md) — automated results, production startup checks and the concise owner testing checklist (OneClient, Polydium/Vulkan and normal Fabric)
- [Compatibility](COMPATIBILITY.md) — verified versions, mixin list and optional integrations
- [Pack X-Ray](PACK_XRAY.md) — implementation, verification and limits
- [Sound Inspector](SOUND_INSPECTOR.md) — sound-event resolution, pack layers, preview, vanilla channel mixer and limits
- [Performance Lab](PERFORMANCE_LAB.md) — sampling architecture, verification and benchmark protocol
- [Mod folder health](MOD_HEALTH.md) — read-only mods/ metadata scan, checks, bounds and privacy
- [Handoff](HANDOFF.md) — current checkpoint state for the next development session

## Research

- [Research overview](research/README.md) — summary of competitor, Lens and Swift research with opportunities, recommended architecture, reusable components and milestones
- [Competitive landscape and integration research](research/2026-12-15-competitive-landscape.md)
- [Lens smart-glasses research](research/2026-12-15-lens-research.md)
- [Swift optimizer research](research/2026-12-15-swift-research.md)
- [Competitive utilities and VulkanMod follow-up (2026-12-16)](research/2026-12-16-competitive-and-vulkan.md)
- [Next capabilities: Sound Inspector, deeper Inspector, resource diagnostics and configuration tools (2026-12-17)](research/2026-12-17-next-capabilities.md)

## Repository rules

- [Agent instructions](../AGENTS.md) — project rules for coding agents

Local-only material such as `.agents/memory/`, `artifacts/` and `build/` is ignored and is not part of the public repository.
