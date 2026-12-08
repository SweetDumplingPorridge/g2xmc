# Mod design plan (index)

**Current owner-approved design direction (2026-12-07): see §9.** The entries below describe the 2026-12-05 implementation milestones; they are not the latest requirements where §9 supersedes them.
1. *skill & weapon data fidelity* — delivered and closed (`PROGRESS.md` 17:45,
   `DECISIONS.md` D36); see §2–§6.
2. *G2 fidelity P0–P5* — authorized and in progress; see §7.

The formal plan documents in this folder remain the authoritative source for
*what* to build. This file is an index; sections below are only filled from an
explicit owner instruction, and must not be invented or "helpfully" extended.

Related documents in this folder:

- `G2xMC-开发计划书-v0.1.md` — the high-level porting roadmap (authoritative
  for *what* to build where §9 does not supersede it).
- `基建Mod选型评估-v0.1.md` — third-party library / infrastructure evaluation.
- `详细设计-属性与装备-v0.1.md` §7.1 — the numeric scaling rule the conversion
  follows (absolute values scaled, percentages copied verbatim).
- `REVIEW-G2还原度-v0.1.md` — the fidelity review that scopes §7.

Rules for this file:

- Do not invent, guess or "helpfully" extend the mod requirements.
- Milestones or plan changes are only recorded here from explicit owner instructions. See §2, §7, §8 and §9.
- When a milestone is authorized, record its concrete requirements here and link
  any extra design documents, so that every future agent reads requirements from
  one place.

---

## 1. Overview

Milestone 1: **skill & weapon data fidelity** (owner instruction, 2026-12-05).
Extract skill and weapon definitions out of Java into JSON definition tables,
align their schema and provenance with the original G2 Depart data tables, and
apply the owner-specified **proportional conversion** from the original numeric
rows. Weapon effects, skill effects and the set of playable content stay as they
are; this was infrastructure for fidelity, not new gameplay.

Milestone 2: **G2 fidelity P0–P5** (owner instruction, 2026-12-05) — see §7.

## 2. Gameplay / feature requirements (milestone 1)

Owner words: 「技能需要更加还原原版 G2 的角色。以及武器需要从物品中独立出来，同样是为了追求还原 G2」,
then 「按默认口径做」, then 「数值我不是说了要用比例转换的吗」.

Authorized scope:

1. **Weapons become independent definitions.** Add a JSON weapon table carrying
   both the decoded original `Table_gun_data` row and the converted Minecraft
   values (`damage` / `range` / `magazine` / `reload` / `fireRate` / `spread` /
   `noise` / `ammoType`, plus the fire-rate and empty-magazine cooldowns
   currently hard-coded in `GunItem`). `GunItem` holds only a weapon id and reads
   all values from the definition; the item becomes a carrier.
2. **Proportional conversion (owner requirement).** Follow
   `详细设计-属性与装备-v0.1.md` §7.1 (absolute values scaled, percentages
   verbatim) and `G2xMC-开发计划书-v0.1.md` §2 (do not copy the original curve
   verbatim). Anchor = the existing `light_pistol` (6.0 / 32 / 12 / 30t / 6t),
   mapped to original row 1 (375 / 1600 / 12 / 2.5s / 0.2s). Formula:
   `mc = anchor_mc * (original / anchor_original)`; counts are 1:1; 1 s = 20
   ticks. All 9 original guns are stored with derived values. The 10th dump
   row is the PTRD test weapon and is excluded per the roadmap.
3. **Skills become data-driven.** Move the skill catalogue into JSON with
   fields aligned to `table_spell_data` / `table_skill_CD`
   (id / owner / cooldown / cost / power / `spell_max_Lv` / per-level gain /
   unlock level / skill point cost) and to the original character assets
   (aya: wind / hammer / armour; mmj: shield / sword). Original CD seconds are
   converted at 20 ticks/s. **`table_skill_CD` has no readable
   `character_type`, so no row is mapped to an individual skill: the 4 runtime
   cooldowns stay unchanged instead of inventing a mapping.**
4. **Fidelity provenance.** Store the decoded original numeric rows and asset
   list inside the repository, so "restore G2" is traceable and the remaining
   gaps are explicit. No external directory is a runtime dependency.
5. **No invented gameplay.** Existing 4 skill ids, their effects, the number of
   items, models/animations and all other runtime behaviour stay unchanged.

## 3. Technical requirements (milestone 1)

- Definition tables live in `src/main/resources/data/g2xmc/gameplay/`, loaded
  once at mod initialisation from the classpath (JDK + Gson, which Minecraft
  already provides). No new third-party library, no new Mixin, no version bump.
- The registry is immutable after startup; loading failures are fail-fast with a
  clear error. Datapack override / hot reload is **out of scope** for this
  milestone (recorded as a known limitation).
- Common code only: no `net.minecraft.client.*` in `src/main/java`. The client
  HUD keeps reading through `Skills`/`GunItem` as before.
- Existing public APIs (`Skills.of`, `Skills.all`, `Characters.of`,
  `GunItem.magazine`) keep their signatures so HUD, commands, network payloads
  and GameTests are untouched.

## 4. Client / server responsibilities

- Authoritative state stays on the logical server (`SkillExecutor`,
  `SkillProgression`, weapon use). No client-side mutation.
- Both sides load the same definition tables during `ModInitializer`; the
  client uses them only for display (skill names, magazine capacity).

## 5. Out of scope (milestone 1)

- Models / animations (owner: 暂缓).
- Re-ordering the skill groups to the original 3+2 layout (would change save
  data, keybindings and existing tests; needs a separate decision).
- Registering all 9 guns as items (M1 roadmap says "先 3 种"; this milestone
  delivered the definition table only, `light_pistol` remained the sole item).
  *Milestone 2 P2 lifts this.*
- Datapack reload, new skill effects, new runtime numeric mapping from
  `table_skill_CD`.
- Other known gaps (conversion animation, 魔界之石, DEX/INT, equipment affixes).

## 6. Acceptance criteria (milestone 1)

- `./gradlew build` and `./gradlew runGameTest` both green.
- Unit tests lock: JSON schema completeness, the decoded original numeric
  provenance, the proportional conversion formula, `Skills` reference
  consistency, and every JSON skill still has an effect implementation.
- Reverse verification: changing a JSON value or the conversion anchor makes the
  corresponding assertion fail, then restore.
- `PROGRESS.md` / `CHANGELOG.md` / `DECISIONS.md` updated; the conversion rule
  and its known limitations are recorded.

---

## 7. Milestone 2 — G2 fidelity P0–P5 (authorized 2026-12-05)

Owner instruction: 「请你根据审查报告，完善目前的mod」, scope selection **全量 P0–P5**.
Scope and sequencing come from `REVIEW-G2还原度-v0.1.md` §7 (decision list) and
附录 C (implementation order). The review's §7 questions are hereby answered with
the defaults below; **each one is a contractual constraint, not a suggestion.**

| # | Decision | Authorized default |
| --- | --- | --- |
| 1 | Combat mode | Key-toggled, server-authoritative; 3 weapon slots independent of the hotbar; block interaction locked in combat mode except "devices" (lever, button, door, trapdoor, fence gate, bed); **drawing a weapon locks the hotbar and all interaction, sheathing restores the device whitelist** (2026-12-07) |
| 2 | Roll / slide | Roll only (original evidence: DEX 「翻滚无敌」); slide is **not** implemented (no original evidence) |
| 3 | Boss / danger zone | Elite telegraph skills first; **no Boss framework** in this milestone |
| 4 | Third-party libs | **None added.** Gun Core / GeckoLib / SmartBrainLib / YACL stay un-adopted (D1 unchanged) |
| 5 | Data layer | Stays classpath JSON; datapack override remains out of scope |
| 6 | Self-built equipment slots | Server-side `Attachment` container + vanilla `Menu`; no third-party slot library |
| 7 | Skill group layout | **Unchanged** (aya 2, mmj 2). The original 3+2 re-layout still needs its own decision (D36 in force) |
| 8 | Art | Placeholder icons only; no pixel reuse from the original game |
| 9 | Client GameTest | **Deferred** — it changes `build.gradle` + a source set and is not required to deliver gameplay; recorded as an open gap |
| 10 | Character names | Only names/assets with decoded evidence are added; `ten`/`yuk` stay explicitly UNKNOWN |

### 7.1 Deliverables per phase

- **P0 baseline** — this authorization recorded; README §9.4 drift fixed; dead
  code removed or wired; unknown character id fails loudly instead of silently
  becoming `aya`.
- **P1 combat mode** — server-authoritative combat flag; 3-slot weapon module
  independent of the hotbar; fire key with server-side `fire_rate_ticks`
  throttling; interaction lock with a device whitelist; combat HUD.
- **P2 weapon runtime** — the 9 defined guns registered as items backed by the
  definition table; per-weapon ammo type, spread and armour piercing; danger
  zone telegraph (data packet + `LevelRenderEvents`) cast by elites.
- **P3 characters & talent tree** — character definitions moved into data with
  only decoded values; switching becomes a server transaction (blocked in
  combat, stats/points restored); numeric-only talent table + talent `Screen`
  + server adjudication; profile schema migration chain.
- **P4 equipment & looting** — item registration pipeline with placeholders;
  equipment definitions + affixes + sets + the self-built slots; loot tables
  with quality and a pity floor; supply camp / infection nest / boss arena
  structures.
- **P5 economy & workstations** — three-currency read/write; disassembly,
  market, storage, respec, armour bench, weapon bench, commission board.

### 7.2 Boundaries that stay in force

- `AGENTS.md` §3: no Minecraft/Fabric API from memory; verify in `.dev-sources`.
- `AGENTS.md` §4: Fabric API first, Mixin last (**no Mixin is authorized here**).
- `AGENTS.md` §6: no direct OpenGL; rendering only through the 26.2 extraction +
  drawing model and `src/client/java`.
- `AGENTS.md` §8: every phase ends with `./gradlew build` + `./gradlew runGameTest`.
- No original-game numeric value is invented. Where the decoded tables do not
  carry a value, the field is documented as UNKNOWN and the code uses the
  documented generic fallback instead of a made-up number.

### 7.3 Acceptance criteria (milestone 2)

- `./gradlew build` and `./gradlew runGameTest` green after each phase.
- Combat mode, weapon slots, interaction lock, talent adjudication and the
  equipment modifier net-zero rule each have a GameTest.
- `PROGRESS.md`, `CHANGELOG.md`, `DECISIONS.md` updated per phase.

---

## 8. Milestone 3 — combat modality + stat-point equipment (authorized 2026-12-05)

Owner instruction: 「装备直接提供属性点而非护甲…战斗状态下的玩家就是 G2 的游玩体验」
plus the follow-up receipts. This supersedes parts of milestone 2's assumptions
(armour material, five-channel talent mapping); see DECISIONS D46.

### 8.1 Two-mode architecture

- **Normal mode** = untouched vanilla Minecraft.
- **Combat mode** = G2 play: hunger is frozen and snapshotted as the stamina cap
  (`cap × (0.10 + 0.90 × hunger/20)`), no natural regen, only guns/melee in hand,
  stamina/shield/pain/dodge/armour/downed/ADS/backstab all active.
- **Combat mode takes over the vanilla hotbar and interaction** (owner, 2026-12-07):
  while the mode is on, the vanilla hotbar is hidden, the held slot cannot be
  changed, items cannot be used, blocks cannot be placed or broken, and entities
  cannot be attacked by hand — guns and the quick-melee key are the only offence.
  **Sheathing every weapon is the escape hatch, and it restores *block*
  interaction only**: with no active weapon slot, the "device" whitelist (lever,
  button, door, trapdoor, fence gate, bed) becomes usable again, exactly as it was
  before this rule. Breaking stays refused, and **hand attacks on entities stay
  refused too** — a sheathed player still cannot punch a mob, a villager or an
  armour stand, because the mode is "only guns and melee". Creative and spectator
  players are exempt from all of it, on both sides.
- **Downed**: at 0 HP in combat mode the player is invulnerable, cannot ADS, may
  fire the secondary weapon; dies after 10s without another combat-mode player
  nearby; can be revived.
- Passives carry a scope: `always` or `combat`.

### 8.2 Stat points

- **Single-stat ceiling is 282**: 12 slots × 16 + 42 assignable + 12 × 2 × 2 upgrades.
- Equipment grants stat points; only the defensive part (VIT) converts to armour.
- `stats.json` holds `per_point = target_at_282 / 282`; targets are the graduation
  ("≈2× vanilla") values from the plan (`combat-modality-plan-v6.md` §2).
- `LevelCurve` must hand out the 2 starting points it currently skips.

### 8.3 Eight systems

Stamina, shield (generator + frontal arc, no dodge/immunity on shielded damage),
recoil (vertical + horizontal + recovery), ADS (per-weapon hip/ads spreads;
shotgun pellet spread is attachment-only), dodge (frontal 180°; Momiji converts
dodge to damage reduction), pain tolerance (no mitigation; full bar = hard stun),
G2 armour (capacity + coverage + per-type efficiency, independent durability that
never destroys the item), weapon swap (primary ×0–2, fixed secondary, melee;
vanilla `attack_speed`-derived ticks), backpack (base 5 slots + gear, mod items
unstackable and restricted to it), roll/slide (stamina + i-frames, combat only).

### 8.4 Damage layering (authoritative order)

`shield → dodge → coverage split → armour & flesh each ÷ eff(type) → pain → downed`.
Three types: ranged (shield-strong), melee (armour-strong), magic (flesh-strong).
Vanilla `ARMOR` no longer mitigates for players; damage is taken over with a
`bypasses_armor` type and computed here.

### 8.5 Economy and ammo

Scrap / credits / tech become player-bound points (kept on death); ammo items are
deleted with a one-time conversion. Reserves are per weapon and crafted at the
ammo press; secondaries never run out; the heavy pistol falls back to infinite
reserve when special ammo is spent; swapping weapons refunds 1% (rounded up) less.

### 8.6 Crit and backstab

Crit sources: base chance, weak-point hits (bounding-box height approximation),
and skill-guaranteed crits. Backstab uses the target's facing: 60° behind for
×1.5, extendable to 120°/180° with ×2 by a talent; multiplies with crit.

### 8.7 Acceptance

- B1–B7 batches from the plan; each ends with `build` + `runGameTest`.
- Graduation math, damage-layer ordering, hunger conversion, swap gating, ammo
  refund rounding, backpack restriction and armour durability each have a test.

## 9. New-player survival and sanctuary (owner design, 2026-12-07)

- [Current gameplay design](GAMEPLAY-DESIGN-v0.2.md): starter camp, comms and nine facilities; character onboarding and loadouts; AI rescue and emergency extraction; live combat backpack pickup; Marker corruption and fallen structures. This supersedes older requirements only on the named points.
- [Architecture migration and implementation checklist](ARCHITECTURE-MIGRATION-v0.2.md): state ownership, affected existing code, phased refactors, decisions still needed and acceptance tests. No backward compatibility with unpublished slice saves is required; test on fresh saves without deleting existing files.
- **Status:** specification recorded only; neither a release nor an implementation update. The old v0.1 plans and §8 describe older goals or code, not player-facing v0.2 behavior. Keep the guide's real feature status separate from this plan.
