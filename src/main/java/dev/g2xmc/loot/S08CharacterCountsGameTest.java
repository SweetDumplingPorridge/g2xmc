package dev.g2xmc.loot;

import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** D155: unentangled six-character S08 count shape and documented static save ambiguities. */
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
		// Explicitly show Profiles still uses the single-player prototype attachment.
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			Profiles.s08FoodTalent(player).recordEnemyKill(3);
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"profiles still holds the single-player D145 prototype, not the six-slot model");
		} finally {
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
}
