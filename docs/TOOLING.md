# Development tooling and capability notes

Updated: 2026-12-18. This page records the tools available in the local development environment and the practical rules for using them on Control. It is not a requirement list for building Control; the project itself needs only Java 21 and the Gradle wrapper.

## Local agent skills

Skills installed locally under `~/.agents/skills` (not part of this repository) that are relevant to Control:

- `minecraft-fabric-mod` — 1.21.11 Fabric/Loom rules, client source-set layout, mixin and test checklist. Loaded while working on Control.
- `minecraft-perf` — measure first; no speed claim without numbers; Sodium/Iris checks. Loaded when reviewing Performance Lab or render overhead.
- `minecraft-testing` — not installed locally (cloud read returned not found); GameTest guidance is kept in `docs/DEVELOPMENT.md` and `docs/TESTING.md`.
- `security-audit` — read-only finding format (Critical/High/Medium/Low); used for the 2026-12-16 audit.
- `git-workflow` — status/diff first, stage only the change, no force-push or unrequested push.
- `rtk-token-efficiency` — RTK command wrappers and safety bypasses.
- `find-skills` — how to search the public skills registry; no new skill was installed for this work.
- Other installed skills (design/frontend, documentation, debugging, research, Supabase/Vercel, etc.) do not apply to this Fabric mod and were not used.

## RTK

RTK `1.3.0` is installed (`rtk --help`, `rtk gain`). It wraps shell output to save tokens: `rtk git status`, `rtk test ./gradlew build`, `rtk log file.log`, `rtk deps`, `rtk gh ...`. Rules used here:

- Do not wrap commands where exact raw output matters (pipes, exit codes, debugging, secret-bearing output).
- `rtk ls` hides dot files; use plain `ls -la` when hidden files matter.
- Preserve exit codes; never infer failure from empty compressed output.
- `rtk rg` needs ripgrep installed as `rg` in PATH; this machine uses `code_search` (built-in ripgrep) instead.

## Serena (MCP)

Serena is available through the `Serena` MCP server on the local development computer (`activate_project`, `serena_repl`). Project memories are in `.serena/memories/`. On 2026-12-16:

- Serena was switched from another project to Control successfully (`activate_project` with the Control path).
- The Java language server was **not active** (`Active language servers: []`), so `lsp.get_symbols_overview` returned `Cannot extract symbols ... Active language servers: []`. Configure a Java LSP backend in Serena before relying on symbol/reference tools.
- File search/read and memory operations remain usable in `serena_repl`; for this project, built-in `code_search`, `read_files` and the Gradle build were faster.

## Other MCP tools present

- Context7 (remote) — up-to-date library documentation lookup. Not needed for vanilla Minecraft APIs; use Loom mappings/generated sources instead.
- Cloudflare Docs (remote + local), Vercel (remote), Firecrawl, Exa — web/docs search; useful for research, not part of building or running Control.
- Playwright (local) — browser automation; reserved for website/preview work, not needed for the mod.
- Sequential Thinking (local) — optional structured reasoning; not needed for routine edits.
- GitHub, Linear, Sentry, Slack, Supabase, Discord, Google, Tavily connected apps — not used for this task; no messages were sent, no data changed.
- Figma is **not connected** as an MCP tool. Logo concepts were produced with a deterministic local generator and Freebuff's design artifact tool instead.

## Freebuff capabilities used

- File read/edit/search/write tools and `code_search`/`glob`/`read_files`.
- Background commands for long client runs and bounded polling.
- `spawn_agents` (`freebuff-auditor` is available for audits; web researcher was used for the competitive/VulkanMod check).
- Artifacts: design boards for logo concepts; docs can be exported/shared from the artifact panel.
- No websites, deployments, paid services or accounts were created.

## Practical workflow for Control

1. Read `docs/HANDOFF.md` and `.agents/memory/MEMORY.md`.
2. Make small changes; keep pure Java in `src/main/java` with JUnit tests and Minecraft-facing code in `src/client/java`.
3. Run `./gradlew build --console=plain` and `./gradlew test` for unit checks.
4. Run `./gradlew runClientGameTest --console=plain` and `-PcontrolCompatMods` for UI/client changes; use `docs/TESTING.md` for the manual list.
5. Isolated production startups use `build/tmp/prodtest/run-client.mjs` (local-only runner, not tracked) with `CONTROL_JAR` pointing at the current JAR; never launch the owner's personal instance.
6. Update memory, handoff, changelog and relevant docs; scan for local paths/secrets; commit only intended files to `dev`.
