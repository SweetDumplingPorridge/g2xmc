# Fabric Mod Workspace — Minecraft 26.2

Fabric mod workspace for **Minecraft Java Edition 26.2**.

> **Status: infrastructure only.** The mod has no gameplay features yet: the
> design plan in [`docs/PLAN.md`](docs/PLAN.md) is still a placeholder. The
> current identity (`placeholder_mod` / `Fabric Mod Workspace` / `dev.placeholder.mod`)
> is temporary and will be replaced in one pass once the real plan arrives.

---

## 1. Requirements

| Tool | Version | Notes |
| --- | --- | --- |
| JDK | **Eclipse Temurin 25** (`25.0.5.1+2`) | Minecraft 26.2 itself requires Java 25 |
| Gradle | 9.8.2 | provided by the Gradle wrapper, do not install globally |
| Git | any recent | |

`JAVA_HOME` must point at a JDK 25. On this machine:

```bash
export JAVA_HOME=/c/Users/114514/.jdks/jdk-25.0.5.1+2
```

(`cmd`: `set JAVA_HOME=C:\Users\114514\.jdks\jdk-25.0.5.1+2`,
PowerShell: `$env:JAVA_HOME="C:\Users\114514\.jdks\jdk-25.0.5.1+2"`)

Always call the wrapper (`./gradlew`, or `gradlew.bat` on cmd/PowerShell), never
a globally installed `gradle`.

## 2. Pinned versions

| Component | Version | Source of truth |
| --- | --- | --- |
| Minecraft | `26.2` (release, 2026-06-16) | `gradle.properties` → `minecraft_version` |
| Fabric Loader | `0.20.1` | <https://meta.fabricmc.net/v2/versions/loader/26.2> |
| Fabric API | `0.161.0+26.2` | <https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml> |
| Fabric Loom | `1.19.7` | <https://maven.fabricmc.net/net/fabricmc/fabric-loom/maven-metadata.xml> |
| Gradle | `9.8.2` | `gradle/wrapper/gradle-wrapper.properties` |
| JUnit | `5.14.5` (JUnit 5 Jupiter + BOM) | `gradle.properties` → `junit_version` |

Minecraft 26.x is **not obfuscated**, so this project intentionally has:

- no Yarn / intermediary mappings (`mappings` line does not exist),
- plain `implementation` dependencies instead of `modImplementation`,
- `jar` instead of `remapJar`,
- no `Mixin` configuration yet (add it only when a Mixin is actually needed —
  see `AGENTS.md`).

## 3. Build

```bash
./gradlew build          # compile + unit tests + jar
./gradlew compileJava    # common code only
./gradlew compileClientJava
./gradlew jar            # jar only
```

## 4. Test

```bash
./gradlew test           # JUnit 5 unit tests (src/test/java)
./gradlew runGameTest    # headless in-game GameTest (server, exits by itself)
```

- Unit test report: `build/reports/tests/test/index.html`
- GameTest JUnit XML: `build/gametest/TEST-gametest.xml`
- GameTest classes live next to the mod code (`src/main/java/.../gametest`) and
  are declared through the `fabric-gametest` entrypoint in `fabric.mod.json`.
  They are annotated with `@net.fabricmc.fabric.api.gametest.v1.GameTest` and use
  the built-in empty structure (`fabric-gametest-api-v1:empty`), so no structure
  files are required.
- `runGameTest` exits with a non-zero code when a test fails, which makes it
  usable in scripts/CI.

## 5. Run the game

```bash
./gradlew runClient      # development client, run dir: run/client
./gradlew runServer      # development server, run dir: run/server (EULA already accepted there)
./gradlew runGameTest    # headless GameTest server, run dir: run/gametest
```

Every run uses its **own isolated directory** under `run/`. The real Minecraft
installation (`C:\Program Files\MC\.minecraft`) and its worlds are never touched.
`run/` is git-ignored and can be deleted at any time.

## 6. Output

```text
build/libs/placeholder_mod-0.1.0-dev.jar            # the mod jar
build/libs/placeholder_mod-0.1.0-dev-sources.jar    # sources jar
```

The jar name comes from `archives_base_name` + `version` in `gradle.properties`.

## 7. Searching Minecraft / Fabric sources (for humans and agents)

```bash
./gradlew genSources                     # decompile Minecraft 26.2 (Vineflower)
tools/sources.sh --with-fabric-api       # extract sources into .dev-sources/
```

Result (git-ignored):

```text
.dev-sources/minecraft/common/           # game code, both sides (~4850 files)
.dev-sources/minecraft/client/           # client-only code (~2200 files)
.dev-sources/deps/fabric-loader/         # Fabric Loader sources
.dev-sources/deps/fabric-api/<module>/   # Fabric API module sources
```

Examples:

```bash
rg -n "class GameTestHelper" .dev-sources/minecraft
rg -n "public void onInitializeClient" .dev-sources/deps
rg -n "class .*Screen" .dev-sources/minecraft/client/net/minecraft/client/gui/screens
```

Check a signature without sources:

```bash
javap -classpath ~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-common-*/26.2/*.jar \
      net.minecraft.world.level.Level
```

See `docs/ENVIRONMENT.md` §4 for the exact jar paths and more search recipes.

## 8. FAQ

**`JAVA_HOME` is not JDK 25 / "Unsupported class file major version".**
Set `JAVA_HOME` to a JDK 25 as shown in §1. The build declares a Java 25
toolchain, and Loom refuses to run on older JDKs.

**Gradle wrapper cannot download the distribution.**
`services.gradle.org` is unreachable from this network. The distribution
`gradle-9.8.2-bin.zip` has been pre-seeded into
`~/.gradle/wrapper/dists/gradle-9.8.2-bin/`, so `./gradlew` works offline. On a
fresh machine use any Gradle 9.x to run `gradle wrapper --gradle-version 9.8.2`,
or fetch the distribution from a mirror (e.g.
`https://mirrors.cloud.tencent.com/gradle/gradle-9.8.2-bin.zip`).

**`libraries.minecraft.net` connection errors / TLS handshake failures.**
The host is blocked on this network. `build.gradle` therefore declares the
Aliyun Maven Central mirror *before* Loom's repositories — all libraries needed
by 26.2 (LWJGL, slf4j, gson, …) resolve from Maven Central. If resolution still
fails, check that the mirror entries are first in the `repositories` block:
Gradle aborts the whole resolution when a repository fails to connect, it does
not silently continue.

**`runServer` stops with "You need to agree to the EULA".**
`run/server/eula.txt` must contain `eula=true`. It is already set in this
workspace; it is a disposable dev-only directory.

**GameTest says "No tests found" or the run finishes instantly.**
Check that (a) the test class is listed under the `fabric-gametest` entrypoint in
`fabric.mod.json`, (b) methods are `public`, non-static, return `void` and take a
single `GameTestHelper` parameter.

**Where do I add a Mixin?**
Only when no Fabric API event fits. Put common mixins in
`src/main/java/<pkg>/mixin`, client mixins in `src/client/java/<pkg>/mixin`, add
the config JSON under the matching `resources` folder and register it in the
`mixins` array of `fabric.mod.json` (client configs get
`"environment": "client"`). Verify the target signature in `.dev-sources` first.

**Is the `icon` missing from `fabric.mod.json`?**
Yes — on purpose. A placeholder logo has no value before the mod identity is
known; add one together with the real name/id.
