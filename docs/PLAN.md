# Mod design plan (index)

**Beta 3 development, D224–D225.** [Five implementation batches](superpowers/plans/2026-12-28-next-field-loop.md) cover autonomous companions, rescue and twelve eligible daily commissions. [Squad and field instructions](工作站使用说明.md#每日委托) supersede D223 ammunition and rescue rules and D213 objectives. Lunar visitors, fairies and fifteen challenges remain deferred.

**Beta 2 development build, D221–D223.** [Precision hits, rear attacks and field supplies](superpowers/plans/2026-12-28-beta2-field-combat.md) and [one AI companion](superpowers/plans/2026-12-28-field-companion.md) describe the single-player implementation, test coverage and outstanding playtests. The Beta 1 tag remains unchanged.

**Chunk hordes and Overworld thunderstorms D218.** [Update plan](superpowers/plans/2026-12-28-horde-ecology.md) and [rules](../DECISIONS.md#d218--区块尸潮与主世界雷暴). Local kills, migration, acoustic adaptation and patrols share chunk state. The disaster warning precedes targeted lightning by 3600 game ticks.

**Ammo salvage D214.** Infected can drop a stack from the 173 recoverable miscellaneous items. Use the disassembler or recycle a full stack at the press. The old sample is reserved for tests and admin kits. See [ammo supply](工作站使用说明.md#补充弹药).

**Daily commissions D213.** [Board rules](工作站使用说明.md#每日委托) supersede the empty board, manual claims and overnight expiration. Accepted progress persists. [Marker encounters, elite resistance and audio cues (D215)](superpowers/plans/2026-12-27-marker-and-necromorphs.md).

**Single-player retest D199–D202.** See [commands](test-commands.md), [combat and progression](character-combat.md) and [visual references](ui-reference.md). Each character keeps their allocations. Ascension continues at level 100. The combat camera and HUD use the same skill phase, with a separate countdown for timed buffs. Reference footage demonstrates endgame gear and does not set baseline damage, costs or duration.

**Demo revisions D197–D198.** The first camp visit unlocks Q. Under D203 and D212, G advances at 30, 60 and 90 points spent in the first 3, 6 and 9 skill tiers respectively. Skill cinematics temporarily use the shoulder view. Ten's ultimate restores the original view after its brief protected opening. The [playtest changes](demo-retest.md) supersede earlier descriptions of manual skill purchases, vault input, range, motion and combat views.

**World lifecycle (owner, 2026-12-22).** Install before world creation. Adding the mod to an existing world and migrating older versions are outside the supported scope. Verify persistence, recovery and item integrity on worlds created with the same build. This supersedes earlier compatibility goals.

**Status: two milestones are authorized (both owner instructions, 2026-12-05).**
1. *skill & weapon data fidelity* — delivered and closed (`PROGRESS.md` 17:45,
   `DECISIONS.md` D36); see §2–§6.
2. *G2 fidelity P0–P5* — authorized and in progress; see §7.

The formal plan documents in this folder remain the authoritative source for
*what* to build. This file is an index; sections below are only filled from an
explicit owner instruction, and must not be invented or "helpfully" extended.

Related documents in this folder:

- `G2xMC-开发计划书-v0.1.md` — the high-level porting roadmap (authoritative
  for *what* to build).
- `基建Mod选型评估-v0.1.md` — third-party library / infrastructure evaluation.
- `详细设计-属性与装备-v0.1.md` §7.1 — the numeric scaling rule the conversion
  follows (absolute values scaled, percentages copied verbatim).
- `REVIEW-G2还原度-v0.1.md` — the fidelity review that scopes §7.

Rules for this file:

- Do not invent, guess or "helpfully" extend the mod requirements.
- Milestones are only recorded here from an explicit owner instruction. The two
  so far are §2 (data fidelity) and §7 (P0–P5).
- When a milestone is authorized, record its concrete requirements here and link
  any extra design documents, so that every future agent reads requirements from
  one place.

---

## Reading the milestone snapshots (2026-12-20, WP0)

Historical targets below describe their original milestones. For the current
implementation use [the decision log](../DECISIONS.md) and [progress](../PROGRESS.md).

- D46/D49 and §8 specify a cap of 282 per stat and four loadout slots
  (two primary, one secondary, one melee). D50 shares the dodge entry.
- D134 supersedes the generic pity floor in §7.1. Only S08 has evidence
  for guaranteed food. Counting misses for other drops stays disconnected.
- D1 and §7 keep the custom hitscan implementation, classpath data and
  existing dependencies. Datapack overrides and the Boss framework remain
  outside this milestone. Client GameTest infrastructure remains deferred.
- Under D173, check original data first. Where evidence is missing, identify
  the gap and document any configurable Minecraft adaptation separately.

- D174 (WP1). Added a bilingual field guide (U), filtered debug noise by dimension and blocked hidden disassembly controls.

- D175 (WP2). Registered 1,516 catalogue items with inherited models and 515 configurable recycle values. Original equipment quality codes determine pricing.

- D176 (WP3). Connected S08 drops, six character counters, held and backpack food consumption, healing, cooldown reduction and tooltip previews. The owner also authorized the arena without bosses, persistent M2 settlement with an admin-only payment screen, and the original Aya 3 / MMJ 2 skill layout.

- D177 (WP4a). Recovered all 1516 English item names, twelve original equipment positions, 75 cumulative set rules and three field sites. The four armour slots back the original jacket, shoes, armour and socks positions. Eight independent slots include knife, shield and colour. Menu and live effects follow separately.

- D178 (WP4b). Operators open the twelve-slot equipment menu with /g2 gear open. Equipped affixes and formal sets feed effective attributes. Credited kills and field chests roll gear using the registered quality and level gates. Generated worldgen JSON uses LF for byte-identical verification on Windows.

- D179 (WP5a). Camp terminals now use the world ledger and persistent player receipts. Purchases remain restricted to administrators for testing.

- D180 (WP5b). Read camp.standardFee once per new camp ledger. Legacy worlds retain their historical 40-credit fee.

- D181 (WP4c). Apply generator and chest-plate effects to combat. Retain wear on the original stack, preserve its wear ratio across capacity changes and apply melee attributes once.

- D182 (WP5c). Keep the standard press at 3 scrap for 6 rounds. Add gated multi-ammo press controls, eight attachment slots and component-preserving returns.

- D183 (WP5d). Add six operator-only workstations, session-bound quotes, per-player storage, equipment work, active character levels and six daily commission types.

- D184 (WP6a). Apply per-character skills and passive effects, restrict combat menus, combine noise and concealment bonuses, and quarantine unreadable profiles.

- D185 (WP5e). Apply catalogue research values and spending rewards, preserve claimed daily commissions, and limit supported installs to world creation.

- D186 (WP4d). Store real stacks in equipment-granted storage, retain overflow on shrink and require the kit charm in slot twelve.

- D187 (WP6). Read conditional talent bonuses and penalties on the current action, character and worn equipment.

- D188 (next). [Combat controls, six character kits, emergency treatment and local icon previews](superpowers/plans/2026-12-22-combat-and-emergency.md). Only the local pack tool is implemented in this planning change.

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
| 2 | Roll / slide | C rolls, sprint + C slides. See D197 for timing and vaults. |
| 3 | Boss / danger zone | Elite telegraph skills first; **no Boss framework** in this milestone |
| 4 | Third-party libs | **None added.** Gun Core / GeckoLib / SmartBrainLib / YACL stay un-adopted (D1 unchanged) |
| 5 | Data layer | Stays classpath JSON; datapack override remains out of scope |
| 6 | Self-built equipment slots | Server-side `Attachment` container + vanilla `Menu`; no third-party slot library |
| 7 | Skill group layout | D188 replaces the D176/D184 layout with Q active and G ultimate (three ranks) in combat. The old bindings remain until implementation. |
| 8 | Art | D188 allows local development previews from user-supplied icons. No original pixels in Git or distributed builds. |
| 9 | Client GameTest | **Deferred** — it changes `build.gradle` + a source set and is not required to deliver gameplay; recorded as an open gap |
| 10 | Character names | Use the six-character stock UI_table_ability (D188). Keep unidentified assets and names unassigned. |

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

### 7.4 P5 disassembly workstation — Owner ruling (2026-12-19, #119)

Owner ruling recorded for the disassembly workstation (D129 first slice):

- Formal recoverable objects are the decoded items whose item data carries a
  non-zero ammo-material recycle amount (`bullet_rate` / `price_bullet` in the
  decoded tables); category is not a second hard gate. Other categories with a
  non-zero amount are recoverable; zero-amount items are skipped without
  deduction.
- Output is the configured recycle amount credited as ammo material (scrap).
  D123's fixed 5 scrap/item remains test-only and is not production output.
  The existing ammo press ratio (`3 scrap -> 6 rounds`) stays unchanged.
- The machine consumes from its own built-in container using vanilla hopper slot
  order: skip empty slots and non-recoverable items, process the first
  recoverable item; no sorting by amount, category or stack count. Hoppers may
  insert into the built-in container; external hopper extraction rules are not
  defined in this slice.
- Acceptance suggestions: zero-amount front slot plus recoverable rear slot
  processes only the rear slot; multiple recoverable slots follow vanilla slot
  order; non-metal category with non-zero amount also produces; hopper-inserted
  items enter the same processing flow. Test fixture data and formal decoded
  data must stay separate.
- D129 status: internal container, hopper insertion, per-item recycle component
  and processing core implemented and covered by GameTests.
- D130 status: the admin workstation menu now binds the machine's 36-slot built-in
  container and uses machine-source ledger pending/commit/recover with the
  configured `RecycleAmount`; selected slot is display-only and the first
  recyclable machine slot is processed. The old fixed 5-scrap menu fixture is
  retired from the production menu path; mapping the decoded 515 positive rows
  onto actual item definitions, real client/world-restart verification and
  production pricing remain NOT RUN.
- D131 status: `DisassemblyScreen` no longer asks for a slot selection (button/Enter
  sends the first-recyclable request; the server processes machine slot order),
  and the EMPTY/NO_RECYCLE, slot-35, changed-pending and balance-full-retry
  branches have GameTests. Real client rendering and decoded item definitions
  remain NOT RUN.
- D136 status: the formal raw recycle resource
  (`data/g2xmc/gameplay/recycle_table.json`) now carries the 515 decoded
  non-zero rows (equipment 304 `bullet_rate`, misc 173 / upgrade_mods 38
  `price_bullet`, use 0) generated by `tools/gameplay/gen_recycle_table.py` and
  strictly loaded by `FormalRecycleTable`, kept separate from test fixtures.
  Rounding/derived output, item definitions/`Item.Properties`/registration,
  component stamping and production machine wiring remain NOT RUN.
- D150 status: `data/g2xmc/gameplay/price_bases.json` carries the decoded
  six-tier `table_price_info` money/bullet bases and original quality enums
  (generated by `gen_price_bases.py`, strictly loaded by `FormalPriceBases`).
  `RecycleMidpoint` computes a read-only verification candidate (equipment
  original enum -> bullet base x raw x 1.05; non-equipment direct raw) checked
  by `FormalPriceBasesGameTest` (144=340.2, 2=37.8, misc 771=450, 395 absent).
  Formal integer output/rounding, machine pricing, item definitions and clients
  remain NOT RUN.
- D144 status: formal equipment recycle rows now retain the original decoded
  `quality_enum` (e.g. equipment 144 = `NewEnumerator6`), and
  `test_source_value_alignment_for_formal_mapping` checks the 666 equipment
  midpoints against original enum + price-table base × `bullet_rate` × 1.05
  (max deviation 0.075; equipment 144/2/395 and misc 771 spot checks). Formal
  integer output/rounding, random ranges, display-quality changes, item
  registration and production wiring remain NOT RUN.
- D139 status: GameTest now exercises the production menu + machine ledger path
  for a real hopper-inserted stack (DISMANTLED once, replay without double
  credit) and machine destruction clearing machine pending without swallowing
  the dropped stack. Test-only change; real client/world restart/515 item
  definitions/pricing remain NOT RUN.
- D143 status: the fixed admin `/g2 kit` test supply now also contains a
  test-only `AMMO_RECYCLABLE` x3 stack with `RecycleAmount(5)` and an unmarked
  `JUNK_VALUABLE` x2 zero-control stack, so the machine can be exercised
  without extra commands. The 5 value is test-only and is not formal pricing;
  real command/client paths and formal item definitions remain NOT RUN.
- D137 status: the D136 loader/generator checks are tightened (section
  whitelist, field/catalogue-id rules, strict numeric parsing, counts and
  `total_rows` checks, no NPE on missing fields; generator rejects malformed
  numeric values and checks decoded runtime/catalogue rows) and covered by the
  new parser-rejection GameTest and three Python regression tests. The
  committed resource is unchanged; item definitions/registration, component
  stamping, rounding and production wiring remain NOT RUN.

### 7.5 Equipment drops and S08

D134 and #118 rule out equipment pity. The D126/D132 counters and guarantee prototype have been removed. D178 connects equipment rolls to actual drops. D176 handles the separate S08 food talent for each of six characters. Its threshold is 30/20/10 kills. The original 1.0.54 runtime remains unverified.

Historical evidence by decision, before production integration:

- D138 status: `data/g2xmc/gameplay/quality_weights.json` carries the decoded
  `table_loot_LV_random` six-tier weights (generated by
  `tools/gameplay/gen_quality_weights.py`) and `FormalQualityWeights` validates
  them and offers a pure fixed-seed draw prototype. Production quality drops,
  small/normal/big cohort mapping, level gates, drop-table wiring, pity rules,
  item generation and clients remain NOT RUN.
- D140 status: `EquipmentQuality` exposes the decoded six-tier RGB colors and
  the client quality tooltip line uses that color; the fixed admin `/g2 kit`
  supply now writes GOOD quality to all four anchor pieces (jacket keeps VIT+2,
  other pieces have no affix). Basic stats/prices/affixes/drops/ordinary entry
  and the other 662 equipment items remain unchanged; real client tooltip
  rendering and `/g2 kit` command runtime remain NOT RUN.
- D141 status: `QualityLootRoll` links the fixed-seed `SeededLootTable` item roll
  with `FormalQualityWeights` and writes the chosen `EquipmentQuality` component
  onto each rolled stack deterministically from the same seed. It is an
  unattached prototype; production drops, pity, cohort mapping, level gates,
  item definitions/registration and clients remain NOT RUN.
- D172 status: per #118 Owner request, traced `item_index_2=EQ_index` vs
  `item_index_state_144=STR_EQ.item_index_state_144` in backpack builders and
  EQ_fix_item_STR; FoodBackpackSelection.Candidate now separates itemIndexState
  from itemIndex (remove key). New distinguishing test uses state668 rows with
  keys101/202 and removes key202 keeping first row; D171 adds eq_0015
  same-quality but not-excluded negative control. Runtime slots/stacks and real
  consumption/loss remain NOT RUN/UNVERIFIED.
- D171 status: evidence-link regression: all 8 D167 excluded special item
  index states are equipment rows in the original decoded equipment table
  (rarity NewEnumerator7) and in formal catalogue.json with matching source_row
  and quality=6; all 11 S08 ids do not collide with catalogue equipment rows.
  Test-only change; runtime exclusion/item behavior remains NOT RUN.
- D170 status: decoded original `LOCO_remove_EQ_from_backpack` (Export 2535):
  local-control gate, sequential item_index matching, Array_Remove first
  matching row, then save/index-change/fit/bandage-count UX calls. Added
  read-only `removeFirstByItemIndex`/`RemovalResult` preview + GameTest.
  Actual array mutation/persistence/index/UI/runtime remain NOT RUN.
- D169 status: fidelity fix from D168 review: non-local control must stop
  before selection (`item_use_and_destroy_food` gate at statements 4-5), so
  `FoodUsePreview` returns consumed=false/index=-1/heal0/percent0 without
  scanning; adds upfront finite/hpMax validation and stricter Preview index/
  null invariants + tests. No gameplay/backpack/item/UI/resource/client change.
- D168 status: unattached read-only `FoodUsePreview` composes D167 selection,
  D162 heal amount, D163 reset_HP_step gates/clamp and D164 display percent in
  original call order; no new original evidence and no backpack/item/UI/HP/
  service/resource/client wiring. Runtime order/hook/consumption/items remain
  NOT RUN/UNVERIFIED.
- D167 status: decoded original `item_use_and_destroy_food` food filter:
  first backpack entry with main class 1, use class 1, and item_index_state
  not in allowed exclusion array [40,168,197,216,225,256,266,625]; all 11
  S08 ids are not excluded. Unattached read-only `FoodBackpackSelection` +
  GameTest added. Backpack mutation/UI/consumption/items/runtime NOT RUN.
- D166 status: test hardening only: adds null type_text and NaN/+Inf/-Inf
  gain rejection assertions for S08FoodHeal.formatTypeText/displayPercent.
  No production/resource/client/item changes.
- D165 status: fidelity fix from D164 review: the original UI percent branch
  has no FClamp, so `S08FoodHeal.displayPercent` now uses an unclamped
  `rawFraction` with only finite input checks, while `amount` keeps the
  original [0, 10000] FClamp. Tests pin negative/huge bonus divergence.
  No gameplay/widget/item/resource/client changes.
- D164 status: decoded UI_item_hovered `update_block_4` plus main/use enum
  ordinals: all 11 S08 foods take the percent branch and replace literal `{X}`
  with `Round(100 * food fraction) + "%"`. Read-only `S08FoodHeal.displayPercent`
  and `formatTypeText` preview + test added; formal table keeps raw `{X}` text
  and note/javadoc updated. Actual widget rendering, other branches, gain
  values, item definitions/registration/consumption and runtime remain
  NOT RUN/UNVERIFIED.
- D163 status: decoded original `reset_HP_step` (entry 533120, block
  20434-20454) for the food call `(amount,false,false)`: local-control gate,
  no down/get-up/TEN-down-skill when down_reset=false, check_gain=false uses
  multiplier 1.0, then `clamp(HP_current + amount, 0, HP_max)`, set_HP_current
  and OFL_HP_check. `S08FoodHeal.applyFoodHeal` pure preview + tests added.
  Network/OFL/flag sources/cooldown/items/runtime remain NOT RUN/UNVERIFIED.
- D162 status: decoded original `Player_BP_Child` Ubergraph `use_food_self`
  block (entry 718758, bytecode 27019-27033) computes HP restore as
  `HP_max * clamp((1 + skillGain + equipmentGain + suitGain) * (0.05 +
  (S3_on ? 0.02 : 0)), 0, 10000)` and calls `reset_HP_step`. Unattached
  read-only `S08FoodHeal` preview + GameTest added. Actual HP_max, gain units,
  S3_on source, reset/UI/skill CD effects, `{X}` substitution, item use/drop
  wiring and runtime healing remain NOT RUN/UNVERIFIED.
- D161 status: formal S08 food table now also stores original decoded
  `type_text`, `flavour` and `icon` for all 11 rows. `type_text` keeps the
  literal `{X}` placeholder and loader/generator reject missing/blank/floating
  metadata or a missing placeholder; icon remains raw decoded negative integer.
  Placeholder value/source, nutrition/effects, icon mapping, item definitions
  and clients remain NOT RUN/UNVERIFIED.
- D160 status: consequence test locks the static D159 default1/ready semantics
  through S08FoodService: fresh unset attachment is cache1/ready but gated off
  at level0; level3 activation makes first preview death return a formal
  candidate and clear to cache2, then 7 previews reach cache9, the 8th arms
  cache1/ready, and the next returns a candidate and clears to2. Also adds
  restored(-1) rejection / restored(0) zero fixture assertions and attachment
  javadoc. No production drop hook; relogin/switch runtime UNVERIFIED.
- D159 status: persistent player attachment `Profiles.S08_FOOD_TALENT`
  initializer and helper fallback now use `S08FoodTalent.originalDefault()`
  (cache1/ready) matching the original CDO default 1; `new S08FoodTalent()`
  remains the zero-state test fixture. Fresh attachment GameTest added;
  Profiles/S08FoodService six-slot switch, relogin/character-switch runtime
  and production drops remain UNVERIFIED/NOT RUN.
- D158 status: original pak extraction of `GG_save_D` CDO confirms all six
  `S8_kill_count_*` defaults are 1 (matching ReleaseProbe readbacks);
  unattached `S08CharacterCounts` now defaults each slot to cache1/ready using
  `S08FoodTalent.restored(1)`, with tests for first-kill clear, 9-kill arm from
  default1, partial map defaults, observed 4/5/7/8 round-trip and isolation.
  Profiles/S08FoodService remain single-player; relogin/character-switch
  runtime and production drops remain UNVERIFIED/NOT RUN.
- D157 status: `tools/gameplay/scan_s8_saves.py` provides a reproducible
  read-only GVAS IntProperty scan (`--root`) plus synthetic-frame Python tests.
  Local run: 5148 total .sav, 2039 GG_save_D, 707 GG with S8, one other-path S8
  file; only AYA fields counted (696/6/5/1 for 4/5/7/8 overall; GG-only
  695/6/5/1), no value 1 and no other character fields. Relogin/character-switch
  runtime evidence remains UNVERIFIED and no production wiring is changed.
- D156 status: read-only scan of local 2039 GG_save_D fixture saves found 707
  with S8 fields, all only `S8_kill_count_AYA` values 4 (695)/5 (6)/7 (5)/8 (1),
  no value 1 and no other character fields. Test now locks 4/5/7/8 as ordinary
  unready cache values through codec round-trip; relogin sentinel behavior and
  character-switch inheritance remain UNVERIFIED; no production wiring.
- D155 status: per #118 comment `7876814669`, local GG_save_D fixtures did
  not contain S8 fields and no original runtime save was available, so the
  relogin/cache-1 sentinel ambiguity and character-switch inheritance remain
  UNVERIFIED and production drops stay unwired. Added unattached prototype
  `S08CharacterCounts` with static six character slots
  (aya/mmj/nue/yuk/ten/res) and a GameTest that demonstrates both cache-1
  states encode to the same integer and reload ready=true. Profiles/S08FoodService
  still use the single-player prototype attachment; actual original save
  checks remain NOT RUN.
- D153 status: `S08FoodService.previewEnemyDeath` models the static death
  order (check/roll S08 drop before counting): the threshold kill arms the next
  kill without dropping, the next kill returns a formal candidate then clears
  readiness to cache 2. `S08FoodDeathOrderGameTest` covers 9-preview ramp,
  threshold no-drop, next-kill candidate/reset, post-drop none and inactive
  talent no-op. Still unwired; no item spawn, real death hook, food items or
  client changes; those remain NOT RUN.
- D149 status: `S08FoodService` composes the existing `survival_008` talent
  level from the active character state with D145 attachment and D147 selection
  prototype: level>0 acts as the current S8_on proxy, threshold uses the original
  formula, inactive levels neither advance nor expose due/roll, and service rolls
  do not mutate state. Still unwired to real kills/drops; independent original
  S8_on flag semantics, food items/nutrition/effects/registration, friend AI,
  RNG parity, client/live saves/multiplayer remain NOT RUN.
- D147 status: `S08FoodDrop` prototype reproduces the static
  `check_S_8_EX_food_drop` eligibility (`S8_on && S8_is_enable`) and inclusive
  `RandomIntegerInRange(0, lastIndex)` selection over the formal 11-row S08
  table using a supplied fixed seed; it returns a candidate global id only,
  does not mutate readiness/state, does not spawn items, and is not wired to
  kills or production drops. `S08FoodDropGameTest` covers unarmed/talent-off
  refusals, seed determinism, 11-table membership/no 667, variation, unchanged
  readiness and post-kill reset. Real kill wiring, engine RNG parity, food
  items/nutrition/effects/registration and client remain NOT RUN.
- D152 status: S08 metadata review P3 hardening only: generator numeric
  parsing rejects bool/non-finite values, Python source checks decode raw
  prices independently instead of reusing generator numeric(), and strict
  parser javadoc notes raw rarity/prices. No resource/gameplay changes; that is
  S08 metadata only. Nutrition/effects/random probability/item
  definitions/drops/client remain NOT RUN.
- D151 status: the formal S08 food table now also keeps decoded raw
  `rarity_enum`/`price_money`/`price_bullet` per original global id (strict
  generator and parser validation; e.g. 668 rarity NewEnumerator4 price 30/0,
  672 rarity NewEnumerator3 price 30). Nutrition/effects, random probability,
  item definitions/registration and kill-drop wiring remain NOT RUN.
- D146 status: `data/g2xmc/gameplay/s08_food_table.json` carries the original
  v1.0.52 S08 candidate list (11 global ids 668/672/674/675/676/680/681/682/
  691/692/714; 667 excluded) with decoded name/kind_enum, generated by
  `gen_s08_food_table.py` and strictly loaded by `FormalS08FoodTable`
  (`FormalS08FoodTableGameTest`). Random draw order/probability, nutrition or
  effects, item definitions/registration and kill-drop wiring remain NOT RUN.
- D145 status: `S08FoodTalent` now holds the original v1.0.52 S08 kill-count
  state (`clamp(40 - level*10, 10, 30)`, saved ready sentinel `1`, post-armed
  next count restarting at `2`) and a `CODEC` round-trip on the player
  `s08_food_talent` attachment (copy on death). This is a state/persistence
  prototype only: no kill-event wiring, food item definitions or selection,
  talent unlock/level source, six-character save slots, client or live save
  checks are done. `S08FoodTalentGameTest` covers LV1/LV2/LV3 thresholds,
  ready/restart transitions, codec sentinel and per-player isolation.
- D142 status: quality-weight/roll/kit review P3 hardening only: strict exact
  integer/type parsing for `FormalQualityWeights`, duplicate-stack/empty-stack
  coverage for `QualityLootRoll`, and explicit no-affix assertions for the three
  non-jacket anchor pieces. No data, gameplay, drop or client changes; real
  production drops/cohort/level gates/item registration/client remain NOT RUN.

### 7.6 Combat backpack narrow pickup feedback (D135 / D148)

- D154 status: test-only hardening adds compact pitch=23 widths 345/352/353
  geometry assertions (rows 3 bottom 93 above bar 109; without guard 4 rows/111
  would overlap) and locks the S08 generator numeric() accept/reject contract
  (numbers/+0 strings accepted; bool/non-finite/nonnumeric rejected). No
  production/resource changes; real client rendering and S08 item work remain
  NOT RUN.
- D148 status: per #120's 381x180 target, compact side list geometry now
  reserves 4 px for the eating progress bar (`BackpackLayout.compactRows`),
  reducing 5 rows to 4 and list bottom from 127 to 109 above bar y=123; the
  336x168 control remains 3 rows/bottom 95 above bar y=107. `BackpackLayout`
  moved to common for `BackpackCompactLayoutGameTest`; actual client rendering
  at both sizes and pixel-level checks remain NOT RUN.
- `CombatBackpackScreen` reuses the same `pickup.*` result text/color in the
  compact/narrow layout instead of only below the wide left panel. When the
  compact list is expanded it reserves an 11px status strip (visible rows are
  recalculated, usually one fewer while feedback is shown; still at most 5
  normally); collapsed/empty lists show the same feedback in the action status
  line for 60 ticks. `INVENTORY_FULL` uses the warning color. No
  server/protocol/keybind changes.
- `CombatBackpackPickupGameTest` covers a full-inventory pickup reporting
  `INVENTORY_FULL` without moving the drop. Real client rendering, narrow/wide
  screen checks, saves, multiplayer and client network timing remain NOT RUN.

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

A random crit, an exposed weak point on the shot ray or a guaranteed crit grants one
critical multiplier. For the six infected forms and vanilla zombies/skeletons, the first
contact with a body-local weak zone must precede the trunk. Other bodies use a height
fallback. Melee has no aimed weak zone. A rear hit adds a separate ×1.5 multiplier.
Monster body yaw and talent 75 give a 120° full arc, 180° with one bearer or 210°
with two. Incoming player protection keeps its own 60° default. See D221.

### 8.7 Acceptance

- B1–B7 batches from the plan; each ends with `build` + `runGameTest`.
- Graduation math, damage-layer ordering, hunger conversion, swap gating, ammo
  refund rounding, backpack restriction and armour durability each have a test.

### 8.8 Attachments — first slice (S4, D89)

- **Data** — one `g2xmc:attachments` component on the gun stack holding at most
  one `muzzle` and one `optic` id; an absent component means "no attachments"
  and decodes to the same value as an explicit empty record. Stored on the stack,
  not in the profile, so two identical guns keep their own accessories and a gun
  that changes hands carries them.
- **Effects** — a muzzle attachment scales only the shot's `NoiseBus` loudness;
  an optic scales only the *aimed* cone. Damage, range, armour piercing and hip
  spread never read the component, and an empty record multiplies by exactly
  1.0, so a bare gun resolves to the pre-S4 numbers bit for bit.
- **First-slice numbers** (authored anchors, no decoded counterpart): suppressor
  `noise_multiplier = 0.35` (−65% radius, deliberately not silence, so the S5
  `NoiseModel` still sees the event); scope `ads_spread_multiplier = 0.60`
  (light pistol 1.05° → 0.63°, hip 3.0° untouched).
- **Illegal combinations** — an unknown id, or an id in the wrong slot, is refused by
  both codecs: a `DataResult` error in the persistence codec and a
  `DecoderException` when the `StreamCodec` decodes an item-stack sync, so the
  value fails before the component is installed (not "installed and then ignored").
  `WeaponAttachments#with` throws for the same reason, and the effect lookup
  ignores a mis-filed id as defence in depth. Empty and absent stay legal on both
  paths.
- **Out of scope here (S4-4, deferred)** — attachment items, acquisition, install
  UI and per-gun legality; the ordinary player entry stays closed until then.

---

## 9. Route update — generic features: evaluate mature Fabric mods first
(owner instruction 2026-12-12, issue #40)

Owner words: 「以后对已有成熟 Mod 的通用功能，优先验证现成方案，能直接接入就接入；
有少量差异时，优先通过配置、数据包、公开 API 或薄适配层获得所需行为。只有接口不足、
授权允许且收益明确时才考虑适度改造。现成方案无法保留 G2XMC 的玩法、运行边界或维护性
时，再选择自研。不要因为存在同类就替换主线已有且工作正常的功能。」

Contractual constraints:

- The first batch is the five features listed in issue #40. The per-feature record
  (G2XMC status, candidate version/loader, install side, licence/maintenance,
  public extension points, G2 rule gap, removal fallback, verdict) lives in
  [`通用功能接入评估-v0.1.md`](通用功能接入评估-v0.1.md). Status is one of
  **主线已实现 / 草稿 / 规划**; verdict is one of
  **直接接入 / 薄适配 / 授权后改造 / 保留自研 / 暂缓**.
- Planning and actual integration are separate PRs. This section records the route:
  it does not change §8's G2 gameplay, does not lift the #39 acceptance, and does
  not batch-replace a working mainline implementation.
- No third-party source, JAR or asset is copied, modified or redistributed without
  a checked licence; versions are locked and real-machine evidence is required
  before an integration is recorded as adopted. Untested targets stay marked
  untested.
- The first validation sample is nearby dropped-item selection (PickLoot) in an
  isolated 26.2 Fabric save; the plan is in the evaluation document §2.

---

## 10. Server-side configuration — migrate by module
(owner/cloud instruction recorded for S6-2, 2026-12-15; DECISIONS D101;
combat module migrated under D103, 2026-12-16; combat.roll under D104, 2026-12-16;
combat.aim/swap under D105, 2026-12-16; combat.eating/backpack under D106, 2026-12-16;
combat.resources under D107, 2026-12-16; combat.damage under D108, 2026-12-16; combat.melee/recoil under D109, 2026-12-17; combat.dangerZone under D110, 2026-12-17; downed floor/slow and hunger scaling under D111, 2026-12-17)

- Server behaviour parameters live in the server-owned config
  (`config/g2xmc-server.json` on the logical server; `-Dg2xmc.config=<path>`
  may override the path for tests/operators). There is no client read/write
  path, no network packet and no command for it.
- **New gameplay parameters ship with the feature that needs them**: a new
  feature registers its own module/keys in the same change instead of adding
  hard-coded magic numbers that later need a migration.
- **Existing project parameters are migrated module by module** in separate
  follow-up tasks; a feature change must not bulk-migrate unrelated parameters
  into the same pull request.
- Missing files/keys use the documented defaults; wrong types log and fall back
  to defaults; out-of-range values log and clamp to their declared bounds.
  Hard safety ceilings (for example the noise radius 128-block cap) cannot be
  bypassed by configuration.
- **Migration progress**:
  - `hearing` + `noise` — migrated with S6-2 (D101).
  - `combat.downed` + `combat.session` — migrated under **D103**:
    `combat.downed.timeoutTicks` (default 200 tick, 1–1200),
    `combat.downed.reviveHealthFraction` (default 0.20, 0.0–1.0),
    `combat.downed.allyRadius` (default 8.0 blocks, 0.0–64.0),
    `combat.downed.itemLossRate` (D216, default 0.50 per eligible stack, 0.0–1.0).
    A standing teammate in range resets the timer. Expiry recalls to the nearest safe
    active camp in the original dimension, then the Overworld, at 1 HP. Drops stay
    in the original dimension. Personal respawn binding is separate from recall.
    See [the terminal guide](工作站使用说明.md#倒地召回与重生点).
    `combat.session.reentryCooldownTicks` (default 600 tick, 0–2400, 0 = off),
    `combat.session.exitRegenWindowTicks` (default 200 tick, 0–1200, 0 = off).
    Defaults come from the existing public constants on `Downed`/`CombatSession`;
    default behaviour is unchanged.
  - `combat.roll` — migrated under **D104**:
    `combat.roll.invulnerableTicks` (default 8 tick, 0–100),
    `combat.roll.slideInvulnerableTicks` (default 6 tick, 0–100),
    `combat.roll.speed` (default 0.39 blocks/tick, 0.0–4.0),
    `combat.roll.slideSpeed` (default 0.46 blocks/tick, 0.0–4.0),
    `combat.roll.cooldownTicks` (default 20 tick, 1–240).
    D197 sets `rollTicks` to 18 and `slideTicks` to 37. Protection expires independently.
  - `combat.aim` + `combat.swap` — migrated under **D105**:
    `combat.aim.raiseTicks` (default 4 tick, 1–100),
    `combat.aim.stillSpeedSqr` (default 0.0025, 0.0–1.0),
    `combat.swap.baseTicks` (default 6 tick, 1–20; `MAX_SWAP_TICKS=20` remains
    the hard ceiling). Defaults come from the existing public constants on
    `AimState`/`WeaponSwap`; default behaviour is unchanged.
  - `combat.eating` + `combat.backpack` — migrated under **D106**:
    `combat.eating.requestTtlTicks` (default 200 tick, 1–1200),
    `combat.backpack.sessionTicks` (default 600 tick, 1–2400).
    Defaults come from the existing public constants on `CombatEating`/
    `CombatBackpack`; default behaviour is unchanged.
  - `combat.resources` — migrated under **D107** (12 consumed values):
    `baseStamina` 100, `staminaRegenPerSecond` 12, `baseStaminaDelaySeconds` 1.2,
    `rollCost` 15, `slideCost` 10, `shieldRegenPerSecond` 2,
    `baseShieldDelaySeconds` 5, `shieldArcDegrees` 120, `painCapFraction` 0.5,
    `painDecayPerSecond` 2, `painStunMovePenalty` -0.6,
    `painStunReleaseFraction` 0.5. `SPRINT_COST_PER_SECOND` is currently unused
    and is not migrated.
  - `combat.damage` — migrated under **D108** (5 values):
    `painFraction` 0.30, `critMultiplier` 1.5, `weakPointHeight` 0.75,
    `backstabArcDegrees` 60, `mobRearArcDegrees` 120, `backstabMultiplier` 1.5. Defaults come from
    `DamagePipeline`/`CriticalHit`; armour rules remain in `armor.json`.
  - `combat.melee` + `combat.recoil` — migrated under **D109** (4 values):
    `reach` 3.0, `minFacing` 0.5, `staminaCost` 10.0,
    `recoil.recoveryPerTick` 0.65. Defaults come from `QuickMelee`/`Recoil`.
  - `combat.dangerZone` — migrated under **D110** (3 values):
    `telegraphTicks` 30, `defaultRadius` 4.0, `damage` 4.0. Defaults come from
    `DangerZones`.
  - `combat.downed.floorHealth`/`slowAmount` and
    `combat.session.minHungerFraction`/`fullHunger` — migrated under **D111**:
    `floorHealth` 1.0 (0.1–100), `slowAmount` -0.85 (-1–0),
    `minHungerFraction` 0.10 (0–1), `fullHunger` 20.0 (1–20). Defaults come from
    `Downed`/`CombatSession`.
  - **Not migrated yet**: the unused `SPRINT_COST_PER_SECOND` only.

---

## 11. Hit retaliation has priority over search/return; losing sight searches the LKP
(owner instruction recorded for S6-3, 2026-12-16; DECISIONS D102)

- Reference is the perception/awareness model of *Splinter Cell: Blacklist*
  (GameAIPro2 ch.28 / GDC 2014): graded alert states (suspicious → search →
  combat), loudness/priority on sound events (quiet clues do not interrupt a
  higher state), a hit exposes the attacker and enters combat, and losing sight
  searches the **last known position (LKP)** instead of tracking an invisible
  target, then returns.
- A real hit on a living necromorph by a valid living attacker (logical server,
  `damageTaken > 0`, same dimension, not a necromorph, `Necromorphs.canAttack`
  so downed/creative/spectator players are excluded) immediately enters
  `COMBAT` toward the attacker from any state (`CALM`/`SUSPICIOUS`/`SEARCHING`/
  `COMBAT`/`RETURN`): target = attacker, LKP = attacker position, loss timer
  reset, investigation phase/clues/vision progress cleared, anchor captured
  only when absent, consumed sound sequence preserved.
- This supersedes only the D101 rev4 policy that suppressed a hit while
  `SEARCHING`. D101's rules stay: a single quiet clue does not interrupt
  `COMBAT`; an alert-upgrading sound still takes priority over a chase; and
  `blocksTargetAcquisition` still refuses **non-hit** external targets in
  `SUSPICIOUS`/`SEARCHING`/`RETURN` (the hit path enters `COMBAT` first).
- Losing sight after a hit uses the existing `hearing.targetLoss.ticks`
  (default 20) grace: the target is dropped and the body searches the LKP,
  then returns to the anchor. No new config keys and no changes to the client,
  network, rendering, dependencies, versions or Mixin.
