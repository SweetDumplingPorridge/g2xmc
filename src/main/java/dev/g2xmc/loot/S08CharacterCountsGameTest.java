package dev.g2xmc.loot;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** D155: six-character S08 count shape, migration, isolation and documented static save ambiguities. */
public final class S08CharacterCountsGameTest {
	@GameTest(maxTicks = 40)
	public void s08CharacterSlotsIsolateAndPreserveDocumentedStaticAmbiguity(GameTestHelper helper) {
		helper.assertTrue(S08CharacterCounts.CHARACTERS.equals(
						java.util.List.of("aya", "mmj", "nue", "yuk", "ten", "res")),
				"six original character slots must be modeled in original order");
		S08CharacterCounts counts = new S08CharacterCounts();
		for (String character : S08CharacterCounts.CHARACTERS) {
			helper.assertTrue(counts.cache(character) == S08CharacterCounts.DEFAULT_SAVED_COUNT
							&& counts.ready(character),
					"fresh slot must use original CDO default cache1/ready for " + character);
		}
		helper.assertFalse(counts.recordEnemyKill("aya", 3),
				"aya's first kill transitions from default cache1 to cache2, not ready");
		helper.assertTrue(counts.cache("aya") == 2 && !counts.ready("aya"),
				"aya must be cache2/unready after its first level-3 kill");
		helper.assertTrue(counts.cache("mmj") == 1 && counts.ready("mmj"),
				"aya activity must not touch mmj's separate default slot");
		for (int kill = 0; kill < 7; kill++) {
			helper.assertFalse(counts.recordEnemyKill("aya", 3),
					"aya must not arm before cache9, failed at " + kill);
		}
		helper.assertTrue(counts.recordEnemyKill("aya", 3)
						&& counts.cache("aya") == 1 && counts.ready("aya"),
				"aya must arm at cache1/ready on its 9th level-3 kill from default1");
		helper.assertFalse(counts.recordEnemyKill("aya", 3),
				"aya's next kill must clear its own readiness");
		helper.assertTrue(counts.cache("aya") == 2 && !counts.ready("aya"),
				"aya must restart at cache2 after its armed kill");
		helper.assertTrue(counts.ready("mmj") && counts.cache("mmj") == 1,
				"aya's clear must not touch mmj's default armed slot");

		helper.assertFalse(counts.recordEnemyKill("mmj", 3),
				"mmj first kill must clear default readiness to cache2");
		helper.assertTrue(counts.cache("mmj") == 2 && !counts.ready("mmj")
						&& counts.cache("aya") == 2 && !counts.ready("aya"),
				"mmj first kill must stay isolated from aya");
		for (int kill = 0; kill < 7; kill++) {
			helper.assertFalse(counts.recordEnemyKill("mmj", 3),
					"mmj must not arm before cache9, failed at " + kill);
		}
		helper.assertTrue(counts.recordEnemyKill("mmj", 3)
						&& counts.cache("mmj") == 1 && counts.ready("mmj"),
				"mmj must arm independently on its 9th level-3 kill from default1");

		S08CharacterCounts partial = new S08CharacterCounts();
		partial.recordEnemyKill("aya", 3);
		Tag saved = S08CharacterCounts.CODEC.encodeStart(NbtOps.INSTANCE, partial).getOrThrow();
		S08CharacterCounts reloaded = S08CharacterCounts.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
		helper.assertTrue(reloaded.cache("aya") == 2 && !reloaded.ready("aya")
						&& reloaded.cache("mmj") == 1 && reloaded.ready("mmj"),
				"saved cache2 stays unready while default cache1 reloads ready");
		CompoundTag partialMap = new CompoundTag();
		partialMap.putInt("aya", 4);
		S08CharacterCounts fromPartial = S08CharacterCounts.CODEC.parse(
				NbtOps.INSTANCE, partialMap).getOrThrow();
		helper.assertTrue(fromPartial.cache("aya") == 4 && !fromPartial.ready("aya")
						&& fromPartial.cache("mmj") == 1 && fromPartial.ready("mmj"),
				"missing character keys must default to original cache1/ready");
		CompoundTag unknownSlot = new CompoundTag();
		unknownSlot.putInt("bad", 0);
		helper.assertTrue(S08CharacterCounts.CODEC.parse(NbtOps.INSTANCE, unknownSlot).isError(),
				"unknown character slot key must be rejected by the codec");

		boolean rejected = false;
		try {
			counts.slot("bad");
		} catch (IllegalArgumentException expectedFailure) {
			rejected = true;
		}
		helper.assertTrue(rejected, "unknown character slot lookup must be rejected");
		// Profiles now stores the six-slot model; the legacy helpers address the active slot.
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			Profiles.s08FoodTalent(player).recordEnemyKill(3);
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"the legacy helper must address the active character's six-slot entry");
			S08CharacterCounts attached = Profiles.s08CharacterCounts(player);
			helper.assertTrue(attached.cache("aya") == 1 && !attached.ready("aya")
							&& attached.cache("mmj") == S08CharacterCounts.DEFAULT_SAVED_COUNT
							&& attached.ready("mmj"),
					"writing aya's active slot must leave mmj at default1/ready");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void originalSaveObservedCountsRoundTripAsPlainUnreadyCaches(GameTestHelper helper) {
		int[] observedCounts = {4, 5, 7, 8};
		for (int observed : observedCounts) {
			S08CharacterCounts counts = new S08CharacterCounts();
			for (int kill = 1; kill < observed; kill++) {
				helper.assertFalse(counts.recordEnemyKill("aya", 3),
						"observed non-sentinel count " + observed + " must stay below threshold at kill " + kill);
			}
			helper.assertTrue(counts.cache("aya") == observed && !counts.ready("aya"),
					"observed original-save count " + observed + " must be an unready plain cache");
			Tag saved = S08CharacterCounts.CODEC.encodeStart(NbtOps.INSTANCE, counts).getOrThrow();
			S08CharacterCounts reloaded = S08CharacterCounts.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			helper.assertTrue(reloaded.cache("aya") == observed && !reloaded.ready("aya"),
					"observed count " + observed + " must reload unchanged and not become ready");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void legacySingleAttachmentMigratesOnceToFirstActiveCharacterBeforeSwitch(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = new PlayerProfile();
			profile.active = "aya";
			Profiles.set(player, profile);
			player.setAttached(Profiles.S08_FOOD_TALENT,
					S08FoodTalent.CODEC.parse(NbtOps.INSTANCE, IntTag.valueOf(4)).getOrThrow());

			CharacterSwitch.Result switched = CharacterSwitch.switchTo(player, "mmj", true);
			helper.assertTrue(switched == CharacterSwitch.Result.SWITCHED,
					"switching from aya to mmj must succeed, got " + switched);
			helper.assertTrue("mmj".equals(Profiles.get(player).active),
					"the active character must now be mmj");

			S08CharacterCounts counts = Profiles.s08CharacterCounts(player);
			helper.assertTrue(counts.cache("aya") == 4 && !counts.ready("aya"),
					"the old single attachment must migrate to the first-load active character aya");
			for (String character : S08CharacterCounts.CHARACTERS) {
				if (!"aya".equals(character)) {
					helper.assertTrue(counts.cache(character) == S08CharacterCounts.DEFAULT_SAVED_COUNT
									&& counts.ready(character),
							"unmigrated slot " + character + " must stay default1/ready");
				}
			}
			helper.assertFalse(player.hasAttached(Profiles.S08_FOOD_TALENT),
					"the legacy attachment must be removed after one migration");

			counts.recordEnemyKill("aya", 3);
			player.setAttached(Profiles.S08_FOOD_TALENT, S08FoodTalent.restored(8));
			Profiles.get(player);
			S08CharacterCounts after = Profiles.s08CharacterCounts(player);
			helper.assertTrue(after.cache("aya") == 5 && !after.ready("aya"),
					"a duplicate legacy attachment must not overwrite the migrated six-slot state");
			helper.assertTrue(after.cache("mmj") == 1 && after.ready("mmj"),
					"the current active slot must not inherit the legacy count on duplicate migration");
			helper.assertFalse(player.hasAttached(Profiles.S08_FOOD_TALENT),
					"the duplicate legacy attachment must also be removed");
		} finally {
			player.removeAttached(Profiles.S08_FOOD_TALENT);
			Profiles.set(player, new PlayerProfile());
		}

		ServerPlayer activeOne = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = new PlayerProfile();
			profile.active = "res";
			Profiles.set(activeOne, profile);
			activeOne.setAttached(Profiles.S08_FOOD_TALENT,
					S08FoodTalent.CODEC.parse(NbtOps.INSTANCE, IntTag.valueOf(1)).getOrThrow());
			S08CharacterCounts migrated = Profiles.s08CharacterCounts(activeOne);
			helper.assertTrue(migrated.cache("res") == 1 && migrated.ready("res"),
					"legacy saved value 1 must migrate to res with original load-ready semantics");
			for (String character : S08CharacterCounts.CHARACTERS) {
				if (!"res".equals(character)) {
					helper.assertTrue(migrated.cache(character) == S08CharacterCounts.DEFAULT_SAVED_COUNT
									&& migrated.ready(character),
							"other slot " + character + " must stay default1/ready after active-one migration");
				}
			}
			helper.assertFalse(activeOne.hasAttached(Profiles.S08_FOOD_TALENT),
					"active-one migration must remove the legacy attachment");
		} finally {
			activeOne.removeAttached(Profiles.S08_FOOD_TALENT);
			Profiles.set(activeOne, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void attachedSixSlotsStayIndependentAcrossCharacterSwitches(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, S08FoodTalent.restored(2));
			S08CharacterCounts counts = Profiles.s08CharacterCounts(player);
			helper.assertTrue(counts.cache("aya") == 2 && !counts.ready("aya"),
					"setS08FoodTalent must replace aya's slot with cache2/unready");
			helper.assertTrue(counts.cache("mmj") == 1 && counts.ready("mmj"),
					"mmj's untouched slot must remain default1/ready");

			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", true)
							== CharacterSwitch.Result.SWITCHED,
					"switch to mmj must succeed");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"after switching, the legacy helper must read mmj's default1/ready slot");

			S08FoodTalent mmjSlot = new S08FoodTalent();
			for (int kill = 0; kill < 4; kill++) {
				helper.assertFalse(mmjSlot.recordEnemyKill(1),
						"level 1 must not arm during mmj's first four kills, kill " + kill);
			}
			Profiles.setS08FoodTalent(player, mmjSlot);
			helper.assertTrue(counts.cache("mmj") == 4 && !counts.ready("mmj")
							&& counts.cache("aya") == 2 && !counts.ready("aya"),
					"writing mmj's active slot must not modify aya's separate slot");

			helper.assertTrue(CharacterSwitch.switchTo(player, "aya", true)
							== CharacterSwitch.Result.SWITCHED,
					"switch back to aya must succeed");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"switching back to aya must expose its preserved cache2/unready slot");
			for (String character : S08CharacterCounts.CHARACTERS) {
				if (!"aya".equals(character) && !"mmj".equals(character)) {
					helper.assertTrue(counts.cache(character) == S08CharacterCounts.DEFAULT_SAVED_COUNT
									&& counts.ready(character),
							"untouched slot " + character + " must stay default1/ready");
				}
			}
		} finally {
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void codecReloadSeparatesDefaultOneFromReadyAndReloadsAttachment(GameTestHelper helper) {
		S08CharacterCounts counts = new S08CharacterCounts();
		S08FoodTalent cacheOneUnready = new S08FoodTalent();
		helper.assertFalse(cacheOneUnready.recordEnemyKill(1),
				"the zero fixture's first level-1 kill must stay below threshold");
		helper.assertTrue(cacheOneUnready.cacheValue() == 1
						&& !cacheOneUnready.readyForFoodDrop(),
				"cache1/unready must be distinct from the default cache1/ready slot");
		counts.setSlot("mmj", cacheOneUnready);
		counts.recordEnemyKill("aya", 3);
		for (int kill = 0; kill < 8; kill++) {
			helper.assertFalse(counts.recordEnemyKill("nue", 3),
					"nue must not arm before its 9th level-3 kill, kill " + (kill + 1));
		}
		helper.assertTrue(counts.recordEnemyKill("nue", 3)
						&& counts.cache("aya") == 2 && !counts.ready("aya")
						&& counts.cache("mmj") == 1 && !counts.ready("mmj")
						&& counts.cache("nue") == 1 && counts.ready("nue"),
				"fixture states must distinguish cache2/unready, cache1/unready and cache1/ready");

		Tag saved = S08CharacterCounts.CODEC.encodeStart(NbtOps.INSTANCE, counts).getOrThrow();
		S08CharacterCounts reloaded = S08CharacterCounts.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
		helper.assertTrue(reloaded.cache("aya") == 2 && !reloaded.ready("aya")
						&& reloaded.cache("mmj") == 1 && !reloaded.ready("mmj")
						&& reloaded.cache("nue") == 1 && reloaded.ready("nue")
						&& reloaded.cache("yuk") == 1 && reloaded.ready("yuk")
						&& reloaded.cache("ten") == 1 && reloaded.ready("ten")
						&& reloaded.cache("res") == 1 && reloaded.ready("res"),
				"codec reload must preserve separate cache and ready for all six slots");

		CompoundTag legacyOne = new CompoundTag();
		legacyOne.putInt("aya", 1);
		S08CharacterCounts fromLegacyOne = S08CharacterCounts.CODEC.parse(
				NbtOps.INSTANCE, legacyOne).getOrThrow();
		helper.assertTrue(fromLegacyOne.cache("aya") == 1 && fromLegacyOne.ready("aya")
						&& fromLegacyOne.cache("mmj") == 1 && fromLegacyOne.ready("mmj"),
				"legacy single-integer slot 1 must keep original load-ready semantics");
		CompoundTag invalidReady = new CompoundTag();
		CompoundTag invalidSlot = new CompoundTag();
		invalidSlot.putInt("cache", 2);
		invalidSlot.putBoolean("ready", true);
		invalidReady.put("aya", invalidSlot);
		helper.assertTrue(S08CharacterCounts.CODEC.parse(NbtOps.INSTANCE, invalidReady).isError(),
				"ready with cache != 1 must be rejected");

		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = new PlayerProfile();
			profile.active = "mmj";
			Profiles.set(player, profile);
			player.setAttached(Profiles.S08_CHARACTER_COUNTS, reloaded);
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"the reloaded attachment must expose mmj's cache1/unready slot as active");
			helper.assertTrue(CharacterSwitch.switchTo(player, "aya", true)
							== CharacterSwitch.Result.SWITCHED,
					"switch to aya must succeed on the reloaded attachment");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& Profiles.s08CharacterCounts(player).ready("nue"),
					"the reloaded attachment must expose aya cache2/unready and keep nue ready");
		} finally {
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void unknownActiveCharacterRetainsLegacyAndSkipsFoodTalent(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			String unknown = "future_character";
			PlayerProfile profile = new PlayerProfile();
			profile.active = unknown;
			var future = new dev.g2xmc.player.CharacterState();
			future.talents.put(S08FoodService.TALENT_ID, 3);
			profile.characters.put(unknown, future);
			Profiles.set(player, profile);
			player.removeAttached(Profiles.S08_CHARACTER_COUNTS);
			player.setAttached(Profiles.S08_FOOD_TALENT, S08FoodTalent.restored(7));

			helper.assertTrue(unknown.equals(Profiles.get(player).active),
					"reading an unknown saved character must preserve the active character");
			helper.assertTrue(player.hasAttached(Profiles.S08_FOOD_TALENT)
						&& player.getAttached(Profiles.S08_FOOD_TALENT).cacheValue() == 7
						&& !player.hasAttached(Profiles.S08_CHARACTER_COUNTS),
					"an unknown active character must not migrate or consume the legacy counter");
			helper.assertFalse(S08FoodService.foodDropDue(player),
					"an unknown active character with learned S08 has no supported drop slot");
			helper.assertFalse(S08FoodService.rollFoodDrop(player, 123L).selected(),
					"direct rolling must not look up an unknown slot");
			helper.assertFalse(S08FoodService.recordEnemyKill(player),
					"an unknown active character's credited kill must not change its counter");
			helper.assertFalse(player.hasAttached(Profiles.S08_CHARACTER_COUNTS),
					"skipping unsupported S08 must not create six-slot state");

			S08CharacterCounts counts = new S08CharacterCounts();
			counts.setSlot("aya", S08FoodTalent.restored(4));
			player.setAttached(Profiles.S08_CHARACTER_COUNTS, counts);
			helper.assertFalse(S08FoodService.previewEnemyDeath(player, 123L).selected(),
					"an existing six-slot attachment must not enable S08 on an unknown character");
			helper.assertTrue(counts.cache("aya") == 4 && player.hasAttached(Profiles.S08_FOOD_TALENT)
						&& future.talentLevel(S08FoodService.TALENT_ID) == 3,
					"skipping S08 must preserve both saved attachments and the unknown character's talent");
		} finally {
			player.removeAttached(Profiles.S08_FOOD_TALENT);
			player.removeAttached(Profiles.S08_CHARACTER_COUNTS);
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void unknownActiveDefersLegacyUntilSwitchToKnownCharacter(GameTestHelper helper) {
		for (boolean existingSixSlots : new boolean[]{false, true}) {
			ServerPlayer player = helper.makeMockServerPlayerInLevel();
			try {
				String unknown = "future_character";
				PlayerProfile profile = new PlayerProfile();
				profile.active = unknown;
				profile.characters.put(unknown, new dev.g2xmc.player.CharacterState());
				Profiles.set(player, profile);
				player.removeAttached(Profiles.S08_CHARACTER_COUNTS);
				player.setAttached(Profiles.S08_FOOD_TALENT, S08FoodTalent.restored(7));
				if (existingSixSlots) {
					S08CharacterCounts counts = new S08CharacterCounts();
					counts.setSlot("res", S08FoodTalent.restored(11));
					counts.setSlot("yuk", S08FoodTalent.restored(13));
					player.setAttached(Profiles.S08_CHARACTER_COUNTS, counts);
				}
				helper.assertTrue(unknown.equals(Profiles.get(player).active)
								&& player.getAttached(Profiles.S08_FOOD_TALENT).cacheValue() == 7,
						"unknown active must preserve the legacy count before switching");
				helper.assertTrue(CharacterSwitch.switchTo(player, "res", true) == CharacterSwitch.Result.SWITCHED,
						"switch from unknown active to res must succeed");
				helper.assertFalse(player.hasAttached(Profiles.S08_FOOD_TALENT),
						"legacy state must be retired once a supported character is active");
				int resCount = existingSixSlots ? 11 : 7;
				int yukCount = existingSixSlots ? 13 : S08CharacterCounts.DEFAULT_SAVED_COUNT;
				helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == resCount,
						"res must receive the legacy counter only if no six-slot attachment existed");
				helper.assertTrue(CharacterSwitch.switchTo(player, "yuk", true) == CharacterSwitch.Result.SWITCHED,
						"switch to yuk must succeed");
				helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == yukCount,
						"switching to yuk must not reapply the legacy counter");
				helper.assertTrue(CharacterSwitch.switchTo(player, "res", true) == CharacterSwitch.Result.SWITCHED,
						"switch back to res must succeed");
				helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == resCount
								&& !player.hasAttached(Profiles.S08_FOOD_TALENT),
						"switching back must retain res's own value with no duplicate migration");
			} finally {
				player.removeAttached(Profiles.S08_FOOD_TALENT);
				player.removeAttached(Profiles.S08_CHARACTER_COUNTS);
				Profiles.set(player, new PlayerProfile());
			}
		}
		helper.succeed();
	}
}
