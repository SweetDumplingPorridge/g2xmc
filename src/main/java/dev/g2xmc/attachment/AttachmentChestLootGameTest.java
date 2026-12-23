package dev.g2xmc.attachment;

import dev.g2xmc.gametest.MockConnection;
import net.minecraft.server.permissions.Permissions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.registry.G2Components;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

/** AttachmentChestLoot: field-site chest attachment bonus, isolated from vanilla drops. */
public final class AttachmentChestLootGameTest {
	@GameTest(maxTicks = 40)
	public void configChoicesAndDefaultsAreUsable(GameTestHelper helper) {
		AttachmentChestLoot.Config config = AttachmentChestLoot.config();
		helper.assertTrue(Double.isFinite(config.fieldSiteProbability())
						&& config.fieldSiteProbability() >= 0.0 && config.fieldSiteProbability() <= 1.0,
				"independent field-site probability must be in [0, 1], got " + config.fieldSiteProbability());
		helper.assertTrue(AttachmentRules.dropChance() >= 0.0 && AttachmentRules.dropChance() <= 1.0,
				"source table probability must remain valid");

		helper.assertTrue(AttachmentChestLoot.FIELD_SITE_LOOT_TABLE.equals(G2xmc.id("chests/field_site")),
				"chest loot target must be g2xmc:chests/field_site");
		helper.assertFalse(AttachmentChestLoot.FIELD_SITE_LOOT_TABLE.equals(
						G2xmc.id("chests/abandoned_mineshaft")),
				"other chest loot tables must not be targeted");

		List<Item> choices = AttachmentChestLoot.choices();
		helper.assertTrue(choices.size() == AttachmentMarket.offers().size(),
				"every active market offer should be a usable chest choice, choices=" + choices.size()
						+ " offers=" + AttachmentMarket.offers().size());
		for (Item item : choices) {
			ItemStack stack = new ItemStack(item);
			Attachment definition = AttachmentItems.of(stack);
			helper.assertTrue(!stack.isEmpty() && definition != null,
					"chest choice must be a registered attachment item: " + item);
			helper.assertTrue(AttachmentItems.stackOf(definition).is(item),
					"stackOf must resolve back to the same attachment item: " + item);
		}

		for (double bad : new double[] { -0.01, 1.01, Double.NaN, Double.POSITIVE_INFINITY }) {
			boolean rejected = false;
			try {
				new AttachmentChestLoot.Config(bad);
			} catch (IllegalArgumentException expectedFailure) {
				rejected = true;
			}
			helper.assertTrue(rejected, "probability " + bad + " must be rejected");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void zeroChanceNeverDropsAndOneChanceDropsOnlyAttachments(GameTestHelper helper) {
		AttachmentChestLoot.Config none = new AttachmentChestLoot.Config(0.0);
		AttachmentChestLoot.Config always = new AttachmentChestLoot.Config(1.0);
		RandomSource zeroRandom = RandomSource.create(123456789L);
		for (int i = 0; i < 64; i++) {
			helper.assertTrue(AttachmentChestLoot.roll(zeroRandom, none).isEmpty(),
					"probability 0 must never append a part");
		}
		RandomSource random = RandomSource.create(987654321L);
		Set<Item> seen = new HashSet<>();
		for (int i = 0; i < 64; i++) {
			ItemStack stack = AttachmentChestLoot.roll(random, always);
			helper.assertFalse(stack.isEmpty(), "probability 1 must always append a part");
			helper.assertTrue(stack.getCount() == 1, "chest bonus must be a single part");
			helper.assertTrue(AttachmentItems.of(stack) != null,
					"rolled stack must be a registered attachment, got " + stack);
			seen.add(stack.getItem());
		}
		helper.assertTrue(seen.size() > 1,
				"rolls across a fixed seed must select from multiple choices, saw " + seen);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void bonusAppendsWithoutReplacingExistingDrops(GameTestHelper helper) {
		List<ItemStack> drops = new ArrayList<>();
		ItemStack original = new ItemStack(Items.IRON_INGOT, 2);
		drops.add(original);
		boolean appended = AttachmentChestLoot.appendDrops(drops::add, RandomSource.create(7L),
				new AttachmentChestLoot.Config(1.0));
		helper.assertTrue(appended, "probability 1 must append one bonus");
		helper.assertTrue(drops.size() == 2,
				"existing drop plus exactly one bonus expected, got " + drops.size());
		helper.assertTrue(drops.get(0) == original,
				"the original drop instance must remain untouched");
		helper.assertTrue(ItemStack.isSameItemSameComponents(original, drops.get(0)),
				"the original drop contents must not change");
		helper.assertTrue(AttachmentItems.of(drops.get(1)) != null,
				"the appended stack must be an attachment");

		helper.assertFalse(AttachmentChestLoot.appendDrops(drops::add, RandomSource.create(8L),
						new AttachmentChestLoot.Config(0.0)),
				"probability 0 must not append");
		helper.assertTrue(drops.size() == 2, "probability 0 must leave the drop list unchanged");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void gateStaysClosedForNoPlayerAndOpensForSurvivalByDefault(GameTestHelper helper) {
		helper.assertFalse(AttachmentChestLoot.permittedOpener(null),
				"no player must not append field-site loot");
		ServerPlayer player = MockConnection.survival(helper);
		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"the fixture must be an ordinary survival player");
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"unset property must keep the field-site roll available by default");
			helper.assertTrue(AttachmentChestLoot.permittedOpener(player),
					"ordinary players must be eligible for the field-site roll by default");
			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "false");
			helper.assertFalse(AttachmentNetwork.entryEnabled(),
					"explicit false must close the field-site roll");
			helper.assertFalse(AttachmentChestLoot.permittedOpener(player),
					"explicit opt-out must refuse the chest loot roll for a normal player");
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
			player.disconnect();
			helper.getLevel().getServer().getPlayerList().remove(player);
		}
		AttachmentChestLoot.init();
		AttachmentChestLoot.init();
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void fieldSiteChestGivesTheAttachmentBonusToOrdinaryPlayerAndKeepsVanillaDrops(GameTestHelper helper) {
		AttachmentChestLoot.init();
		ServerPlayer player = MockConnection.survival(helper);
		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			BlockPos relative = new BlockPos(2, 2, 2);
			helper.setBlock(relative, Blocks.CHEST);
			var blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(relative));
			helper.assertTrue(blockEntity instanceof RandomizableContainerBlockEntity,
					"chest must have a randomizable container block entity");
			RandomizableContainerBlockEntity chest = (RandomizableContainerBlockEntity) blockEntity;
			ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
					G2xmc.id("chests/field_site"));
			int hits = 0;
			for (long seed = 1L; seed <= 200L && hits == 0; seed++) {
				hits += unpackChest(helper, chest, key, seed, player, "default survival");
			}
			helper.assertTrue(hits > 0,
					"an ordinary survival opener must receive the attachment bonus by default");
			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "false");
			for (long seed = 1L; seed <= 32L; seed++) {
				helper.assertTrue(unpackChest(helper, chest, key, seed, player, "explicit opt-out") == 0,
						"explicit opt-out must not append an attachment for seed " + seed);
			}
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
			player.disconnect();
			helper.getLevel().getServer().getPlayerList().remove(player);
		}
		helper.succeed();
	}

	private static int unpackChest(GameTestHelper helper, RandomizableContainerBlockEntity chest,
			ResourceKey<LootTable> key, long seed, ServerPlayer player, String what) {
		chest.clearContent();
		chest.setLootTable(key, seed);
		chest.unpackLootTable(player);

		int count = 0;
		int equipment = 0;
		int attachments = 0;
		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			ItemStack stack = chest.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			if (AttachmentItems.of(stack) != null) {
				helper.assertTrue(stack.getCount() == 1,
						what + ": the attachment bonus must be one item, got " + stack);
				attachments++;
				continue;
			}
			// D178 adds up to two rolled pieces independently of the attachment gate.
			if (stack.has(G2Components.GEAR_ROLL)) {
				helper.assertTrue(stack.getCount() == 1 && EquipmentQuality.of(stack).isPresent()
								&& equipment < 2,
						what + ": only complete D178 equipment rolls may accompany vanilla loot, got " + stack);
				equipment++;
				continue;
			}
			count += stack.getCount();
			helper.assertTrue(isVanillaFieldSiteDrop(stack),
					what + ": original field-site loot must remain untouched, got " + stack);
		}
		helper.assertTrue(attachments <= 1,
				what + ": at most one attachment bonus per chest, got " + attachments);
		helper.assertTrue(count >= 2 && count <= 4,
				what + ": vanilla 2..4 field-site drops must still be present, got " + count);
		return attachments;
	}

	private static boolean isVanillaFieldSiteDrop(ItemStack stack) {
		return stack.is(Items.IRON_INGOT) || stack.is(Items.BREAD)
				|| stack.is(Items.TORCH) || stack.is(Items.GOLD_INGOT);
	}
}
