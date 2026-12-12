# Security policy

## Reporting a vulnerability

Report privately through GitHub's **Security → Advisories → Report a
vulnerability** on this repository rather than a public issue. Please include the
version or commit, what you observed, and the smallest reproduction you have.

This is a hobby mod for a single-player-focused Minecraft server. There is no
bug bounty.

## Publishing findings

The project is public, but not every finding is. What may be written in a public
comment, issue or PR:

- Ordinary, already-disclosed problems: a missing permission check, a bounds
  check, a test gap, a documentation drift. These can be discussed in the open.
- Anything de-identified and authorised by the owner for publication.

What must stay in the private channel (Security → Advisories) and must **not** be
pasted into a public issue, PR comment or remediation reply:

- A vulnerability that has not been disclosed yet, with enough detail to exploit
  it.
- Credentials, tokens, private keys, or any real deployment identifier.
- Sensitive evidence: production configuration, connection details, customer or
  player data, internal host names.

Practical consequences for the groups' handoff documents:

- Publishing a conclusion to GitHub is the default for ordinary review work, but
  it is **not** a requirement that overrides the rules above. When a finding
  falls in the second list, record it in the private channel and write only that
  it was handled there — no public link, no detail.
- A handoff note is a reference, not an authorisation. Reading it does not grant
  permission to publish anything.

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

The 2026-12-07 audits (`docs/REVIEW-SECURITY.md`) drove these; each has a test.

| Area | Rule |
| --- | --- |
| `/g2` commands | **Administration and debug** commands require the `commands/gamemaster` permission, and the debug ones are additionally opt-in: they exist only when `-Dg2xmc.debugCommands=true` is set. **Normal player functions stay open**: `/g2 info`, `/g2 combat`, `/g2 skill list`, casting your own skill, and the player's own combat actions. |
| Combat session | Leaving and re-entering combat inside 30 s does not refill stamina, shield or the armour plate. A disconnect or respawn starts full -- only a manual leave arms the carry. |
| C2S packets | Per-player, per-channel budget (`RequestBudget`); a flood is dropped, not answered. Fire and the control actions have separate budgets. Decoding does format checks only; catalogue lookups happen after the token is taken. |
| S2C packets | Collection counts and string lengths are bounded before allocation (`PacketBounds`). `combat_sync` keeps its slot-count field for layout compatibility and refuses a value other than the protocol constant. |
| Damage | Computed server-side; the client never reports a damage number. |
| RCON | The dev client reads `G2_RCON_PASSWORD` from the environment and refuses a non-local host unless explicitly allowed. |
| Gradle | The wrapper verifies the distribution against a pinned SHA-256. |

## Development vs production

The debug commands being opt-in means the two setups differ, and it is worth
stating both:

- `./gradlew runClient` / `runServer` / `runGameTest` pass
  `-Dg2xmc.debugCommands=true`, so local development keeps the diagnostic
  commands.
- A production server that does not pass that flag has no debug commands at all,
  even for an operator. If you want them on a real server, opt in deliberately;
  there is nothing to turn off.

## Known gaps

- Dependency verification is tracked in PR #16 and is not on `main` yet; see
  `docs/REVIEW-SECURITY.md` for the remaining checklist.
- Secret scanning, branch protection and the production RCON configuration are
  repository or deployment settings. They are verified by the maintainer, not by
  a commit.
