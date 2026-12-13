# AGENTS.md — working rules for coding agents

This repository is a Fabric mod for **Minecraft Java Edition 26.2** (unobfuscated
since 26.x), Java 25, Gradle wrapper, Fabric Loom. Read this file before touching
any code. It is the contract between the human owner and every agent working here.

## 0. Read first, in this order

1. `docs/PLAN.md` — the mod design plan. **If it is still a placeholder, stop
   writing gameplay code**; only infrastructure work is allowed.
2. `docs/ENVIRONMENT.md` — verified versions, source locations, known issues.
3. `README.md` — commands for build / test / run.

## 1. Scope discipline

- Never change the project goals, the technical stack, or the mod identity on
  your own initiative.
- Allowed without asking: bug fixes, tests, documentation, tooling, refactors of
  code you just wrote.
- Asking first is required for: changing Minecraft/Fabric/Loom/Gradle/JDK
  versions, adding third-party libraries, changing the package/mod id, adding
  new gameplay systems, touching Git history other than a normal commit.
- Do not implement features that the plan does not require. "It would be nice"
  is not a requirement.
- Do not perform large unrelated refactors to fix a local problem. Keep diffs
  reviewable.

## 2. Version pinning

- Versions live in `gradle.properties`. Do not bump them spontaneously.
- Minecraft is pinned to `26.2`. Do not upgrade or downgrade it.
- Fabric Loader / Fabric API / Loom / Gradle are pinned to the versions recorded
  in `docs/ENVIRONMENT.md`. They were verified against
  <https://fabricmc.net/develop> and <https://fabricmc.net/2026/06/15/262.html>.
- If a dependency must change, verify against the official source first, then
  update `gradle.properties`, `docs/ENVIRONMENT.md` and `README.md` together.

## 3. Never invent APIs

- Do not write Minecraft or Fabric API calls from memory. Class names, method
  names and signatures change between versions.
- Before using an API, confirm it exists in **this** version:
  - decompiled sources: `.dev-sources/minecraft/common`, `.dev-sources/minecraft/client`
  - Fabric API sources: `.dev-sources/deps/fabric-api/<module>`
  - Fabric Loader sources: `.dev-sources/deps/fabric-loader`
  - regenerate with `./gradlew genSources && tools/sources.sh --with-fabric-api`
- Quick check without sources: `javap -classpath <jar> <fqcn>`, or search the
  class files of the resolved dependencies.
- Old 1.21.x tutorials are not a reliable reference for 26.2. Vanilla rules that
  changed in 26.x include: no obfuscation, no Yarn mappings, `implementation`
  instead of `modImplementation`, `jar` instead of `remapJar`, split
  `Gui`/`Hud` classes, separate block/item id registries.

## 4. Fabric first, Mixin last

- Prefer official Fabric API events/registries. Use a Mixin only when no API
  exists, and say why in the commit message or code comment.
- Before writing a Mixin:
  - confirm the target class, method name and exact descriptor in the decompiled
    sources of 26.2 (not in a wiki);
  - check the call sites so the injection point is unambiguous;
  - check whether the injection is client-only or common;
  - prefer `@Inject` / `@ModifyVariable` over overwriting whole methods.
- Mixin config files, when added, must be registered in `fabric.mod.json` with
  the correct `environment`.

## 5. Client / server separation

- `src/main/java` = common code, runs on both sides. Never import
  `net.minecraft.client.*` there.
- `src/client/java` = client-only code (rendering, screens, input, keybinds).
- Authoritative game state must be modified on the **logical server**
  (`level.getServer() != null && !level.isClientSide`). Client code only sends
  intentions (packets / `Serverbound*` interactions) and renders results.
- Never read client-only state from common code; use `ClientModInitializer`
  entrypoints or `ClientPlayNetworking` handlers instead.
- Multiplayer-safe: no assumptions about a single player, no client-side world
  mutation, no static mutable state shared across dimensions/players.

## 6. Rendering rules (26.2 specific)

- 26.2 introduced a selectable rendering backend: OpenGL (default) and an
  experimental Vulkan backend. OpenGL is planned to be removed.
- **Never call OpenGL directly** (`GL11`, `GL30`, raw `gl*` calls,
  `RenderSystem` GL internals). Use Blaze3D / vanilla abstractions
  (`GuiGraphics`, `RenderPipeline`, `RenderType`, `VertexConsumer`,
  `PoseStack`, `BufferBuilder`).
- Any rendering code lives in `src/client/java`.
- Text/GUI must go through `GuiGraphics`; never draw with immediate-mode GL.

## 7. Performance and threading

- Avoid per-tick work that can be event-driven, cached, or throttled.
- Never block the render or server thread: no I/O, no `Thread.sleep`, no
  synchronous network calls there.
- Off-thread work must hand results back to the main thread (`server.execute(...)`,
  `Minecraft.getInstance().execute(...)`).
- Registries are frozen after startup: register during mod initialization only.

## 8. Tests are part of the change

- Unit tests: `src/test/java` (JUnit 5, `./gradlew test`).
- In-game tests: `src/main/java/**/gametest` (GameTest, `./gradlew runGameTest`).
- Core mechanics must have a repeatable automated test. Prefer GameTest for
  anything that needs a world, blocks, entities or the server.
- After every code change run at least `./gradlew build` (compiles + unit tests)
  and, when game behaviour is involved, `./gradlew runGameTest`.
- A green build does not prove the feature works. If you cannot test something,
  say so explicitly — never mark unverified work as verified.
- Never delete, skip or weaken an existing test to make the build pass, and never
  swallow exceptions to hide a real failure. Fix the cause.

- Apply the [development merge and playtest policy](CONTRIBUTING.md#开发期合并与实机验收): incomplete playtest coverage alone does not block a development merge. Record unverified cases, keep required checks, and do not treat merged experimental code as approved for player access or release.

## 9. Repository hygiene

- Never commit: `.gradle/`, `build/`, `run/`, `.dev-sources/`, logs, crash
  reports, game saves, Minecraft jars or decompiled sources, IDE local settings,
  secrets/tokens.
- Do not commit a `run/` world; game tests must use the isolated run dirs.
- Commit messages: short imperative summary, e.g.
  `feat: add copper wrench item` / `fix: guard null level in tick handler`.
- Do not create remotes, push, or publish anything without explicit instruction.

## 10. Documentation duties

- Record important design decisions (why, not only what) in `DECISIONS.md`
  (repository root, numbered entries) — this is the same file that `README.md`,
  `CONTRIBUTING.md` and `docs/README.md` point at. Add a numbered entry, never
  rewrite an existing one: when a decision is reversed, keep the old entry and
  mark it as superseded by the new number. Fall back to the commit message and
  `docs/ENVIRONMENT.md` "known issues" only for decisions too small to number.
- Keep `README.md` commands accurate; if a task name changes, update the docs in
  the same commit.
- When the mod identity changes (name, id, package), update in one pass:
  `gradle.properties`, `fabric.mod.json`, Java packages, `build.gradle` mods
  block, README.

## 11. Environment

- JDK: Eclipse Temurin 25 (`C:\Users\114514\.jdks\jdk-25.0.5.1+2` on this
  machine). `JAVA_HOME` must point at a JDK 25 before running Gradle.
- Network note: `services.gradle.org`, `libraries.minecraft.net` and GitHub
  release downloads are blocked on the current network; the build uses the
  Aliyun Maven mirror and a pre-seeded Gradle wrapper cache. Do not "fix" this by
  upgrading Gradle.
- Never launch the user's real Minecraft installation
  (`C:\Program Files\MC\.minecraft`) for testing. Use `./gradlew runClient`,
  `runServer` or `runGameTest`, which use isolated directories under `run/`.
