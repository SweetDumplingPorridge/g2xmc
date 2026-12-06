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
| `/g2` commands | State-changing and debug branches require the `commands/gamemaster` permission. Debug branches additionally honour `-Dg2xmc.debugCommands=false`. |
| Combat session | Leaving and re-entering combat inside 30 s does not refill stamina, shield or the armour plate. |
| C2S packets | Per-player, per-channel budget (`RequestBudget`); a flood is dropped, not answered. |
| S2C packets | Collection counts and string lengths are bounded before allocation (`PacketBounds`); the weapon slot count is a protocol constant, not read from the wire. |
| Damage | Computed server-side; the client never reports a damage number. |
| RCON | The dev client reads `G2_RCON_PASSWORD` from the environment and refuses a non-local host unless explicitly allowed. |
| Gradle | The wrapper verifies the distribution against a pinned SHA-256. |

## Known gaps

- The debug commands are on by default in this build; a production server should
  start with `-Dg2xmc.debugCommands=false`.
- Dependency verification (`gradle --write-verification-metadata`) is not enabled
  yet; see `docs/REVIEW-SECURITY.md` for the remaining checklist.
- No secret scanning is configured on the GitHub repository yet (that is a
  repository setting, not something a commit can turn on).
