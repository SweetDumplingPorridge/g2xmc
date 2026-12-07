# Security policy

## Reporting a vulnerability

Report privately through GitHub's **Security → Advisories → Report a
vulnerability** on this repository rather than a public issue. Please include the
version or commit, what you observed, and the smallest reproduction you have.

This is a hobby mod for a single-player-focused Minecraft server. There is no
bug bounty.

## Scope

In scope:

- The server-side code (`src/main/java`): anything a remote player can make the
  server do without permission, corrupt another player's state, or crash.
- The client-side code (`src/client/java`): anything a hostile server can make
  the client execute, allocate without bound, or write outside its own run
  directory.
- The tooling under `tools/` when it processes untrusted input.

Out of scope:

- Anything a player can already do with operator permissions or with a
  client-side mod of their own choosing.
- Vulnerabilities in Minecraft, Fabric Loader, Fabric API or the JVM. Report
  those upstream.

## What is already enforced

The 2026-12-07 audit (`docs/REVIEW-SECURITY.md`) drove these; each has a test.

| Area | Rule |
| --- | --- |
| `/g2` commands | State-changing branches require the `commands/gamemaster` permission. Debug branches require it too **and** an explicit `-Dg2xmc.debugCommands=true`: the switch defaults to off, so a server that never sets it has no debug commands. |
| Combat session | Leaving and re-entering combat inside 30 s does not refill stamina, shield or the armour plate. |
| C2S packets | Per-player, per-channel budget (`RequestBudget`); a flood is dropped, not answered. |
| S2C packets | Collection counts and string lengths are bounded before allocation (`PacketBounds`); the weapon slot count is a protocol constant, not read from the wire. |
| Damage | Computed server-side; the client never reports a damage number. |
| RCON | The dev client reads `G2_RCON_PASSWORD` from the environment and refuses a non-local host unless explicitly allowed. |
| Gradle | The wrapper verifies the distribution against a pinned SHA-256. |

## Known gaps

- Debug commands are opt-in: a server that never passes
  `-Dg2xmc.debugCommands=true` has none of them. The `client` / `server` /
  `gameTest` run tasks pass it for local development only.
- Dependency verification is enabled (`gradle/verification-metadata.xml`, 184
  components). Regenerate it with the `Verification metadata` workflow after any
  dependency change. The file carries a narrow trust entry for the two jars Loom
  merges locally, because their bytes are machine-specific and a CI hash can never
  match a developer's; everything Loom downloads is still hash-verified.
- Dependency locking is not enabled; versions are pinned by hand in
  `gradle.properties` and `.github/dependabot.yml` ignores the pinned families.
- Repository settings: secret scanning, push protection and Dependabot security
  updates are on. `main` rejects force pushes and deletion and requires the
  `build` and `Analyze Java` checks to pass. Requiring every change to go through
  a pull request is deliberately left off, so the owner can still push directly.
