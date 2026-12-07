# Environment report — Minecraft 26.2 Fabric workspace

Initialized on 2026-12-03. Everything below was executed and observed on this
machine; nothing is copied from an older tutorial.

## 1. Host

| Item | Value |
| --- | --- |
| OS | Windows 11, build 22631 (amd64) |
| Shell | Git Bash (MINGW64) |
| Project | `D:\G2_Depart_Minecraft_Version` |
| Git | `git version 2.55.0.windows.3` |

Pre-existing environment (left untouched, deliberately):

- `java` on `PATH` → Temurin **17.0.20.1**
- `JAVA_HOME` → `C:\Users\114514\scoop\apps\temurin21-jdk\current` (Temurin 21)
- Oracle JDK `25.0.1` in `C:\Program Files\Java\oracleJdk-25` (not used)
- A Minecraft 26.2 + Fabric installation at
  `C:\Program Files\MC\.minecraft\versions\26.2-Fabric` (not used, not modified)

Because the global `JAVA_HOME` belongs to other projects, **no global environment
variable was changed**. JDK 25 is selected per shell:

```bash
export JAVA_HOME=/c/Users/114514/.jdks/jdk-25.0.5.1+2
```

## 2. Installed for this project

| Component | Version | Location | How |
| --- | --- | --- | --- |
| Eclipse Temurin JDK | `25.0.5.1+2` (LTS, build 25.0.5.1+2-LTS) | `C:\Users\114514\.jdks\jdk-25.0.5.1+2` | zip from the TUNA Adoptium mirror (GitHub release downloads are blocked), extracted user-locally, no installer, no admin rights |
| Gradle | `9.8.2` | `C:\Users\114514\.gradle-tools\gradle-9.8.2` | only used once to generate the wrapper; the build itself uses `./gradlew` |
| Gradle wrapper cache | `gradle-9.8.2-bin.zip` | `~/.gradle/wrapper/dists/gradle-9.8.2-bin/8wepis63pzuhrlfaiy04bagwu/` | pre-seeded from the Tencent mirror because `services.gradle.org` is unreachable |

Sanity check:

```text
$ ./gradlew --version
Launcher JVM:  25.0.5.1 (Eclipse Adoptium 25.0.5.1+2-LTS)
Daemon JVM:    C:\Users\114514\.jdks\jdk-25.0.5.1+2
```

## 3. Version matrix (verified against official sources)

| Component | Version | Verification |
| --- | --- | --- |
| Minecraft | `26.2`, released 2026-06-16 | `launchermeta.mojang.com/mc/game/version_manifest_v2.json`; `javaVersion.majorVersion = 25`; downloads contain only `client`/`server` and **no** `client_mappings` → the game is unobfuscated |
| Fabric Loader | `0.20.1` (`stable: true`) | `https://meta.fabricmc.net/v2/versions/loader/26.2` |
| Fabric API | `0.161.0+26.2` (last `+26.2` build on Maven) | `fabric-api/maven-metadata.xml` |
| Fabric Loom | `1.19.7` | `fabric-loom/maven-metadata.xml`; the `26.2` template branch used `1.19-SNAPSHOT`, the stable `1.19.7` resolves and builds identically |
| Gradle | `9.8.2` | official `26.2` template wrapper; the 26.2 blog post recommended 9.5.1 "at the time of writing" |
| JUnit | `5.14.5` (BOM + Jupiter) | Maven Central metadata (`5.14.5` is the newest 5.x) |
| Java | `25` | `options.release = 25`, Gradle toolchain 25, `fabric.mod.json` `java >=25` |

26.x specifics that shaped the build file:

- No `mappings` dependency — Yarn/intermediary are not used for 26.x.
- Dependencies are plain `implementation`, not `modImplementation`.
- The artifact task is `jar`; **there is no `remapJar`** (`./gradlew tasks` proves it).
- `splitEnvironmentSourceSets()` → `src/main` (common) and `src/client` (client).
- Rendering: 26.2 can run on OpenGL or an experimental Vulkan backend, so all
  rendering code must go through Blaze3D (`GuiGraphics`, `RenderPipeline`, …).
  This is enforced by convention in `AGENTS.md` §6.

**Client and server must run the same build.** The mod registers custom
clientbound payload types (`PayloadTypeRegistry.clientboundPlay()`), and clients
learn about them exclusively from the server's `minecraft:register` handshake for
the play phase. A client lacking a type the server sends never hears about it, so
it cannot parse it — which is why new payload types are added as **new ids**
instead of changing an existing layout (see the SEC-04 entry in `DECISIONS.md`).

New sends check `ServerPlayNetworking.canSend(player, TYPE)` first and skip a
client that did not declare the channel (`Bars.canSend`, D66 decision 6). That
check answers "did this client declare this id" — it **cannot** distinguish a
different layout under the same id. That is why the combat bar channel is
`combat_resources_v2` rather than a revised `combat_resources`: a preview build of
this branch shipped the old id with an extra varint, and only a new id keeps the
two from cross-reading.

So the requirement is a **single build**: client and server must both carry the
new id and its layout. What a build without it experiences — the bars silently
missing, or a handshake disconnect — **has not been observed on a real client**;
do not state either as a measured result. See D66 and the "not covered" notes in
`PROGRESS.md`.

## 4. Source code locations (agent-readable)

### 4.1 Generated sources

| What | Path |
| --- | --- |
| Minecraft common (4850 classes → 4849 `.java`) | `.dev-sources/minecraft/common` |
| Minecraft client-only (2207 → 2206 `.java`) | `.dev-sources/minecraft/client` |
| Fabric Loader 0.20.1 (183 files) | `.dev-sources/deps/fabric-loader` |
| Fabric API modules (46 modules, 1572 files) | `.dev-sources/deps/fabric-api/<module>` |

All of `.dev-sources/` is git-ignored.

### 4.2 Source jars produced by Loom

```text
.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-common-<hash>/26.2/minecraft-common-<hash>-26.2-sources.jar
.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-<hash>/26.2/minecraft-clientOnly-<hash>-26.2-sources.jar
```

Compiled game jars (for `javap`, never commit):

```text
~/.gradle/caches/fabric-loom/26.2/minecraft-common.jar
~/.gradle/caches/fabric-loom/26.2/minecraft-client-only.jar
~/.gradle/caches/fabric-loom/26.2/minecraft-server.jar
.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-common-<hash>/26.2/*.jar
```

### 4.3 Regenerating / refreshing

```bash
./gradlew genSources                # Vineflower decompile (~2 min cold, cached afterwards)
tools/sources.sh --with-fabric-api  # re-extract everything into .dev-sources
```

`genSourcesWithCfr` exists as a fallback decompiler.

### 4.4 Search recipes

```bash
# class by name
rg -n "class GameTestHelper" .dev-sources/minecraft

# method / field
rg -n "public void succeed\(" .dev-sources/minecraft/common/net/minecraft/gametest/framework

# API surface of a Fabric module
rg -n "public static" .dev-sources/deps/fabric-api/fabric-networking-api-v1

# who calls a method (textual approximation)
rg -n "\.getLevel\(\)" .dev-sources/minecraft | head

# exact descriptor without sources
javap -classpath ~/.gradle/caches/fabric-loom/26.2/minecraft-common.jar \
      net.minecraft.resources.ResourceKey
```

Verified example: `ResourceKey` has `identifier()`, not `location()` — the first
draft of the GameTest failed to compile for exactly that reason, the sources were
checked, and the code was fixed.

## 5. Build and test results

| Step | Command | Result |
| --- | --- | --- |
| Task inventory (do not assume task names) | `./gradlew tasks --all` | `genSources`, `runClient`, `runServer`, `runGameTest`, `jar`, `test` present — **no** `remapJar` |
| Dependency resolution | `./gradlew build` | success |
| Compile common + client | `./gradlew build` | success (`compileJava`, `compileClientJava`) |
| JUnit 5 | `./gradlew test` | 4/4 passed (`ModMetadataTest`) |
| Jar packaging | `./gradlew jar` | `build/libs/placeholder_mod-0.1.0-dev.jar` (3.8 KB) |
| GameTest (headless) | `./gradlew runGameTest` | 2 tests passed, `BUILD SUCCESSFUL`, process exits by itself |
| Dedicated server | `./gradlew runServer` | `Done (5.873s)!`, then graceful `Stopping server` after `stop` on stdin |
| Development client | `./gradlew runClient` | reached the main menu: `Backend library: LWJGL 3.4.1-snapshot`, `Using graphics backend OpenGL, using drivers: 3.3.0 NVIDIA 596.36`, `Sound engine started`, 1585 recipes / 1688 advancements; exited cleanly |

GameTest report (`build/gametest/TEST-gametest.xml`):

```xml
<testcase classname="fabric-gametest-api-v1:empty"
          name="placeholder_mod:workspace_game_test_harness_and_mod_code_are_available"/>
<testcase classname="minecraft:empty" name="minecraft:always_pass"/>
```

Runtime state produced during verification (all git-ignored):

- `run/client`, `run/server`, `run/gametest` — isolated run directories
- `~/.gradle/caches/fabric-loom/assets` — 5059 assets (~475 MB), fully downloaded

## 6. Known issues / caveats

1. **Network blocks.** `services.gradle.org`, `libraries.minecraft.net`,
   `downloads.gradle.org` and GitHub release downloads fail from this machine.
   Mitigations in place: wrapper distribution pre-seeded, Aliyun Maven Central
   mirror declared before Loom's repositories, Temurin from the TUNA mirror.
   Consequence: the first build on a *new* machine may need the same mitigation;
   do not "fix" it by upgrading Gradle.
2. **Repository order matters.** Gradle aborts the whole resolution when a
   repository cannot be reached instead of falling through, so the mirror blocks
   in `build.gradle` must stay ahead of Loom's own repositories.
3. **GameTest classes ship in the jar.** `WorkspaceGameTest` lives in
   `src/main/java/.../gametest` and is declared through the `fabric-gametest`
   entrypoint. A separate source set would keep it out of the production jar but
   requires extra Loom wiring (run `source`, mod container membership). For a
   scaffold with a single 1 KB class the simple approach was chosen; revisit if
   test code starts to reference test-only libraries.
4. **No Mixin configuration yet.** Intentionally absent (no demo mixin). Add the
   JSON + `fabric.mod.json` entry only when a real Mixin is required.
5. **Client test is a smoke test only.** It proves the dev client boots to the
   menu; no gameplay, no GUI, no rendering was exercised.
6. **Existing installation is inconsistent (not touched).**
   `C:\Program Files\MC\.minecraft\versions\26.2-Fabric` uses the correct Fabric
   Loader `0.20.1`, but its `mods` folder still contains
   `fabric-api-0.128.2+1.21.6.jar` (for Minecraft 1.21.6) plus several disabled
   1.18.2 mods. That instance will fail to start a 26.2 world until Fabric API is
   replaced with a `+26.2` build (e.g. `0.161.0+26.2`) and incompatible mods are
   removed.
7. **Assets are cached globally**, so a first `runClient` on another machine will
   download ~500 MB.
8. `fabric-api-deprecated` publishes no sources jar; it is the only module not
   present under `.dev-sources/deps/fabric-api`.

## 7. Notes for the next phase

- The formal design plan is `docs/G2xMC-开发计划书-v0.1.md` (+
  `docs/基建Mod选型评估-v0.1.md`). It lists GeckoLib / SmartBrainLib / YACL /
  Gun Core as intended third-party libraries — **none of them were added here**,
  because no feature work has been authorized yet. Adding them is a build change
  that must be verified against 26.2 compatibility first.
- When the mod identity becomes real, replace in one pass: `gradle.properties`
  (`group`, `archives_base_name`, mod name), `fabric.mod.json` (`id`, `name`,
  entrypoint classes), Java packages, and the `mods { "placeholder_mod" }` block
  in `build.gradle`.
- Keep the loop `edit → ./gradlew build → ./gradlew runGameTest → read
  build/gametest/TEST-gametest.xml → fix`.
