# Mod design plan (index)

**Status: one milestone is authorized (2026-12-05): skill & weapon data fidelity.**
**Delivery: implemented and verified on 2026-12-05 (see `PROGRESS.md` 17:45 and `DECISIONS.md` D36);
this milestone is closed. No further gameplay work is authorized by this file.**
The formal plan documents in this folder remain the authoritative source for
*what* to build. This file is an index; sections below are only filled from an
explicit owner instruction, and must not be invented or "helpfully" extended.

Related documents in this folder:

- `G2xMC-开发计划书-v0.1.md` — the high-level porting roadmap (authoritative
  for *what* to build).
- `基建Mod选型评估-v0.1.md` — third-party library / infrastructure evaluation.
- `详细设计-属性与装备-v0.1.md` §7.1 — the numeric scaling rule this milestone
  follows (absolute values scaled, percentages copied verbatim).

Rules for this file:

- Do not invent, guess or "helpfully" extend the mod requirements.
- Until the user explicitly issues the next-phase development instruction, work
  on this repository is limited to tooling, build configuration, documentation
  and infrastructure. **That instruction was issued for the milestone in §2 on
  2026-12-05 ("按默认口径做", with the conversion rule clarified on the same
  day); §2–§6 record that instruction only.**
- When a milestone is authorized, record its concrete requirements here and link
  any extra design documents, so that every future agent reads requirements from
  one place.

---

## 1. Overview

Milestone: **skill & weapon data fidelity** (owner instruction, 2026-12-05).
Extract skill and weapon definitions out of Java into JSON definition tables,
align their schema and provenance with the original G2 Depart data tables, and
apply the owner-specified **proportional conversion** from the original numeric
rows. Weapon effects, skill effects and the set of playable content stay as they
are; this is infrastructure for fidelity, not new gameplay.

## 2. Gameplay / feature requirements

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

## 3. Technical requirements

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

## 5. Out of scope

- Models / animations (owner: 暂缓).
- Re-ordering the skill groups to the original 3+2 layout (would change save
  data, keybindings and existing tests; needs a separate decision).
- Registering all 9 guns as items (M1 roadmap says "先 3 种"; this milestone
  delivers the definition table only, `light_pistol` remains the sole item).
- Datapack reload, new skill effects, new runtime numeric mapping from
  `table_skill_CD`.
- Other known gaps (conversion animation, 魔界之石, DEX/INT, equipment affixes).

## 6. Acceptance criteria

- `./gradlew build` and `./gradlew runGameTest` both green.
- Unit tests lock: JSON schema completeness, the decoded original numeric
  provenance, the proportional conversion formula, `Skills` reference
  consistency, and every JSON skill still has an effect implementation.
- Reverse verification: changing a JSON value or the conversion anchor makes the
  corresponding assertion fail, then restore.
- `PROGRESS.md` / `CHANGELOG.md` / `DECISIONS.md` updated; the conversion rule
  and its known limitations are recorded.
