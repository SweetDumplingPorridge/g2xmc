# Agent tooling for Minecraft 26.2 Fabric development

A survey of existing, usable resources for an AI coding agent working on this
project. Verified on 2026-12-03 against the linked pages; **"documented"** means
the project claims support, **"verified"** means it was actually exercised on
this machine. Everything marked *not installed* is a deliberate choice — install
it only when a concrete need appears.

## 1. What this workspace already provides (verified)

| Capability | Mechanism | Status |
| --- | --- | --- |
| Read Minecraft 26.2 source | `./gradlew genSources` + `tools/sources.sh` → `.dev-sources/minecraft` | verified, 4849 + 2206 files |
| Read Fabric API source | `tools/sources.sh --with-fabric-api` → `.dev-sources/deps/fabric-api` | verified, 46 modules |
| Read Fabric Loader source | same script → `.dev-sources/deps/fabric-loader` | verified, 183 files |
| Check a real signature | `javap -classpath <loom jar> <fqcn>` | verified |
| Compile / unit test | `./gradlew build` (JUnit 5) | verified |
| In-game automated test | `./gradlew runGameTest` (headless, JUnit XML) | verified |
| Client smoke test | `./gradlew runClient` (isolated `run/client`) | see `docs/ENVIRONMENT.md` |
| Server smoke test | `./gradlew runServer` (isolated `run/server`) | verified, graceful `stop` |
| Drive a running dev server | `tools/dev_rcon.py "<command>" ...` (RCON, needs `enable-rcon=true`) | verified |
| Inspect a generated chunk offline | `tools/inspect_chunk.py <region.mca> <chunkX> <chunkZ>` (structure starts, `g2xmc:*` blocks, biomes) | verified |
| Summarise Marker sites | `tools/check_marker_sites.py [chunkX:chunkZ ...]` (terrain fit, cleared volume, 1/2/4-block ring profile, biome per site) | verified |
| Render a site offline | `tools/render_site.py <chunkX:chunkZ> ...` → `build/renders/*.png` (isometric voxel view, no display needed) | verified |
| Decode original item tables | `tools/gameplay/decoded/decode_item_tables.py` (pak → `item_tables.json`) | verified, 1516 rows |
| Decode original item icons | `tools/gameplay/decode_item_icons.py` (pak → `export/icons/*.png`) | verified, 1516 PNG |
| Build the item workbook | `tools/gameplay/export_item_catalogue.py` (JSON → `export/G2物品总表.xlsx`) | verified, 9 sheets |

Piping commands into `./gradlew runServer` via stdin does **not** work: the
console lines are consumed before the command source is usable and every command
answers "An unexpected error occurred". Enable RCON in `run/server/server.properties`
and use `tools/dev_rcon.py` instead; it prints each command's response.

`/locate structure` walks outward ring by ring and can take well over a minute on
a world where the chunk is not generated yet. `tools/dev_rcon.py` reads with a
180 s timeout by default; override it with `G2_RCON_TIMEOUT=<seconds>` for larger
search radii. A 20 s cap used to surface as `RuntimeError: connection closed`
instead of a result.

The ring profile of `check_marker_sites.py` is limited to 1/2/4 blocks outside the
platform on purpose: the 7-wide footprint usually straddles two chunks, so wider
rings can leave the force-loaded 3×3 neighbourhood and read as missing chunk data.

`tools/render_site.py` replaces the in-game screenshot for geometry checks: this
machine has no display session, but the blocks are on disk after `forceload` +
`save-all`. It draws an isometric view (painter's algorithm, exposed faces only,
vegetation hidden by default — trees legitimately overhang a Marker, `--foliage`
puts them back) and writes a PNG under `build/renders/`. It answers "do the wings
attach, does the platform sit on the ground" but says nothing about lighting,
textures or entities.

This is enough for the loop *edit → compile → test → read log → fix* without any
external service. External tools below add convenience (indexed search, call
graphs, live game control), not capability.

## 2. Official documentation (authoritative, check first)

- <https://fabricmc.net/develop/> — version matrix for the current Minecraft
  version (loader / API / Loom).
- <https://fabricmc.net/develop/template/> — online project generator; use it to
  cross-check `build.gradle` when something looks off.
- <https://docs.fabricmc.net/> — the docs site (events, networking, mixins,
  data generation, class tweakers, enum extension).
- <https://github.com/FabricMC/fabric-example-mod> (branch `26.2`) — the
  reference template this project was derived from.
- <https://github.com/FabricMC/fabric> (branch `26.2`) — Fabric API sources.
- <https://github.com/FabricMC/fabric-loom> — build plugin; run
  `./gradlew tasks` to see the real task names for the pinned version.
- <https://fabricmc.net/2026/06/15/262.html> — what changed in 26.2 (Vulkan
  backend / Blaze3D requirement, `Gui`/`Hud` split, separate block/item ids …).
- <https://fabricmc.net/2026/03/14/261.html> — 26.1 changes; still relevant
  background (unobfuscated game, no Yarn).
- NeoForged porting primer for 26.2
  (<https://github.com/ChampionAsh5357/neoforged-github/tree/port/26.2/primers>)
  — the most complete list of vanilla changes, useful even for Fabric.

## 3. MCP servers / agent bridges (candidates, not installed)

| Project | What it gives an agent | 26.2 fit | Notes |
| --- | --- | --- | --- |
| [`use-ai-for-mc/mcdev-mcp`](https://github.com/use-ai-for-mc/mcdev-mcp) (`npx mcdev-mcp`) | Downloads + Vineflower-decompiles Minecraft, builds a symbol index and a call graph (`mc_search`, `mc_get_class`, `mc_find_refs`, `mc_find_hierarchy`), plus optional runtime tools through the *DebugBridge* mod (snapshot, screenshot, Groovy execution) | promising: explicitly handles dev snapshots without ProGuard mappings; does not depend on Yarn | needs `npx mcdev-mcp init -v 26.2` (~2 GB cache, terminal-only by design). Overlaps with what `.dev-sources` already does; the call graph and the runtime bridge are the real value |
| [`adhisang/minecraft-modding-mcp`](https://www.npmjs.com/package/@adhisang/minecraft-modding-mcp) (`npx -y @adhisang/minecraft-modding-mcp`) | 41 tools: source inspection, symbol/mapping analysis, version diffing, mod-jar analysis, **Mixin / Access Widener / Access Transformer validation**, registry dumps | partial: mapping tools are aimed at obfuscated versions; validation tools are version-agnostic | best fit if Mixins become unavoidable — it can lint a Mixin before the game is launched |
| [`denfry/mcpfabric`](https://github.com/denfry/mcpfabric) (`npx -y mcpfabric-mcp-server`) | A Fabric/NeoForge mod exposing an in-game HTTP bridge; ~50 tools to observe and control the game (blocks, entities, screens, screenshots, commands) | documented for 1.21.1–26.3 on Modrinth | the practical way to drive a *running* client, e.g. click through a custom GUI. Requires installing the mod into a dev client and a token from its config |
| [`langyo/minecraft-mod-mcp`](https://github.com/langyo/minecraft-mod-mcp) (`npx minecraft-mod-mcp`) | Mod in `mods/` + local HTTP bridge on port 9876; agent can see the screen, click GUI, send commands | documented for 26.1.2 (not yet 26.2 at the time of writing) | alternative to mcpfabric, Chinese-language docs/guides |
| [`rafalohaki/fabric-mcp`](https://github.com/rafalohaki/fabric-mcp) | Yarn mapping conversion, Fabric code linting, Mixin validation | **not suitable**: built around Yarn mappings, which 26.x no longer uses | skip |
| `KralisXC/MC_MCP` | Tree-sitter index of vanilla + mod sources, semantic search, Mixin conflict detection | unclear | C#/ONNX stack, heavier setup than the local `rg` workflow |

Recommendation for this project:

1. Keep using `genSources` + `.dev-sources` + `rg` + `javap` as the default. It
   is offline-capable, version-exact and costs nothing.
2. Add `mcdev-mcp` only if call-graph queries (`who calls this method`) become
   the bottleneck.
3. Add `mcpfabric` (or `minecraft-mod-mcp`) only when a feature must be verified
   by *interacting* with a running client; prefer GameTest for everything that
   can be expressed as an assertion.
4. Any MCP server is registered in `~/.workbuddy/mcp.json` (WorkBuddy) — never
   commit tokens or config into this repository.

## 4. Other useful tooling

- **IntelliJ IDEA + Minecraft Development plugin** — best-in-class navigation of
  the Loom sources; optional, the terminal workflow does not depend on it.
- **`fabric-cli`** (<https://fabricmc.net/develop/cli/>) — scaffolding new
  projects from the command line.
- **Vineflower** — already used by Loom (`genSourcesWithVineflower`); produces
  noticeably more readable output than CFR
  (`genSourcesWithCfr` is available as a fallback).
- **`javap`** (ships with the JDK) — fastest way to confirm a method descriptor
  without decompiling anything.
- **`rg`** (ripgrep) — the search tool assumed by all recipes in
  `docs/ENVIRONMENT.md`.

## 5. Anti-patterns to avoid

- Do not install a Yarn/mapping-based assistant for a 26.2 project; mappings do
  not exist for unobfuscated versions and the advice it produces will be wrong.
- Do not let an external tool "download and decompile Minecraft" into the
  repository; keep every generated source tree under `.dev-sources/` (ignored)
  or the Gradle cache.
- Do not automate the game through screen coordinates when a GameTest assertion
  would do the same job more reliably.
