package dev.g2xmc.world.camp;

import dev.g2xmc.combat.CombatLifecycle;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.BackpackStorage;
import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecallLoss;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;

public final class CampRecallGameTest {
	private static CampSavedData.Camp place(ServerLevel level, BlockPos pos) {
		level.setBlockAndUpdate(pos, G2Blocks.CAMP_TERMINAL.defaultBlockState());
		level.setBlockAndUpdate(pos.east().below(), Blocks.STONE.defaultBlockState());
		return CampPurchases.data(level.getServer()).registerCamp(level.dimension(), pos.getX(), pos.getY(), pos.getZ());
	}

	private static void remove(ServerLevel level, BlockPos pos) {
		CampPurchases.data(level.getServer()).setCampActive(FacilityBindings.campAt(level, pos), false);
		level.removeBlock(pos, false);
		level.removeBlock(pos.east().below(), false);
	}

	@GameTest(maxTicks = 60)
	public void terminalSetsButDoesNotForceRespawn(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var level = h.getLevel();
		var pos = h.absolutePos(new BlockPos(2, 73, 2));
		var camp = place(level, pos);
		try {
			p.snapTo(pos.getX() + 1.5, pos.getY(), pos.getZ() + .5, 0, 0);
			h.assertTrue(CampMenu.openFor(p, pos, camp.campId()), "terminal refused");
			var menu = (CampMenu) p.containerMenu;
			h.assertTrue(menu.clickMenuButton(p, CampMenu.SET_SPAWN), "set spawn button refused");
			var spawn = p.getRespawnConfig();
			h.assertTrue(spawn != null && !spawn.forced() && spawn.respawnData().pos().equals(pos), "bad respawn config");
			var point = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
			h.assertTrue(BlockPos.containing(point.position()).equals(pos.east()), "did not resolve a safe landing");
			p.closeContainer();
			h.assertFalse(menu.clickMenuButton(p, CampMenu.SET_SPAWN), "stale menu");
			level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(pos.east().above(), Blocks.STONE.defaultBlockState());
			h.assertTrue(CampRecall.respawn(p, TeleportTransition.DO_NOTHING) == null, "blocked terminal accepted");
			level.removeBlock(pos.east().above(), false);
			level.removeBlock(pos.east(), false);
			CampPurchases.data(level.getServer()).setCampActive(camp.campId(), false);
			h.assertTrue(CampRecall.respawn(p, TeleportTransition.DO_NOTHING) == null, "disabled terminal accepted");
		} finally {
			p.closeContainer();
			remove(level, pos);
		}
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void standingAllyResetsClockAndReviveCancelsExpiry(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var friend = h.makeMockServerPlayerInLevel();
		// Keep both away from the shared test-world login area and its other survivors.
		var alcove = h.absolutePos(new BlockPos(1, 110, 2));
		p.setPos(alcove.getX() + .5, alcove.getY(), alcove.getZ() + .5);
		friend.setPos(p.position());
		WeaponSlots.setCombat(p, true);
		WeaponSlots.setCombat(friend, true);
		h.assertTrue(Downed.enter(p) && Downed.hasNearbyAlly(p), "nearby survivor");
		h.assertTrue(p.getPose() == Pose.SWIMMING, "low viewpoint missing");
		Downed.enter(friend);
		h.assertFalse(Downed.hasNearbyAlly(p), "downed helper must not hold the timer");
		for (int n = 0; n < 199; n++) h.assertFalse(Downed.tick(p, false), "expired early");
		h.assertTrue(Downed.revive(friend, friend), "helper could not get up");
		h.assertFalse(Downed.tick(p), "revived helper did not reset");
		h.assertTrue(p.getAttached(Downed.WINDOW).held(), "HUD should wait for help");
		friend.setPos(p.position().add(10, 0, 0));
		for (int n = 0; n < 199; n++) h.assertFalse(Downed.tick(p), "reset did not last 10 s");
		h.assertTrue(Downed.tick(p, false), "deadline");
		h.assertTrue(Downed.revive(p, friend), "last tick rescue");
		Downed.expire(p);
		h.assertTrue(p.getHealth() > 1 && !p.hasAttached(Downed.WINDOW)
				&& p.getPose() != Pose.SWIMMING, "late recall after rescue");
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void reconnectRestoresPendingHelpWithoutDoubleRevive(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		WeaponSlots.setCombat(p, true);
		Downed.enter(p);
		var before = p.getAttached(Downed.WINDOW);
		CombatLifecycle.exit(p, CombatLifecycle.Reason.DISCONNECT);
		h.assertFalse(Downed.isDowned(p), "session retained");
		h.assertTrue(Downed.resume(p) && p.getAttached(Downed.WINDOW).equals(before)
				&& Downed.isDowned(p) && CombatState.isActive(p.getUUID()), "pending rescue lost");
		Downed.revive(p, p);
		h.assertFalse(Downed.resume(p), "revived twice");
		h.succeed();
	}

	@GameTest(maxTicks = 240)
	public void distantCampGetsItsOwnLoadingWindow(GameTestHelper h) {
		var level = h.getLevel();
		var data = CampPurchases.data(level.getServer());
		var p = h.makeMockServerPlayerInLevel();
		var here = h.absolutePos(new BlockPos(0, 102, 0));
		// Test the search independently, without moving a real player into the
		// unloaded chunk (which would give it a player ticket).
		int direction = here.getX() < 0 ? 1 : -1;
		var first = new BlockPos((here.getX() & ~15) + 2304 * direction + 8,
				here.getY(), (here.getZ() & ~15) + 8);
		var next = first.offset(96 * direction, 0, 0);
		var stale = data.registerCamp(level.dimension(), first.getX(), first.getY(), first.getZ());
		data.registerCamp(level.dimension(), next.getX(), next.getY(), next.getZ());
		var search = new CampRecall();
		h.assertFalse(level.hasChunkAt(first) || level.hasChunkAt(next), "expected distant unloaded camps");
		h.assertTrue(search.travel(p, level, first, 0) == CampRecall.Result.LOADING, "no load request");
		h.assertTrue(search.travel(p, level, first, 100) == CampRecall.Result.LOADING,
				"a stale entry used up the next camp's wait");
		h.startSequence().thenWaitUntil(() -> h.assertTrue(level.hasChunkAt(next), "no second ticket"))
				.thenExecute(() -> {
					place(level, next);
					try {
						h.assertTrue(search.travel(p, level, first, 105) == CampRecall.Result.ARRIVED
								&& p.blockPosition().equals(next.east()), "distant recall failed");
					} finally {
						data.setCampActive(stale.campId(), false);
						remove(level, next);
					}
					h.succeed();
				});
	}

	@GameTest(maxTicks = 240)
	public void netherRecallLeavesDropsAcrossThePortal(GameTestHelper h) {
		var level = h.getLevel();
		var nether = level.getServer().getLevel(Level.NETHER);
		var origin = h.absolutePos(new BlockPos(2, 138, 2));
		var site = new BlockPos(Math.floorDiv(origin.getX(), 8), origin.getY(), Math.floorDiv(origin.getZ(), 8));
		// The headless test server has no Nether players. Wait until its entity
		// section is observable, just as it is for a player already fighting there.
		var chunk = ChunkPos.containing(site);
		nether.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
		nether.getChunkAt(site);
		h.startSequence().thenWaitUntil(() -> h.assertTrue(nether.areEntitiesActuallyLoadedAndTicking(chunk),
				"Nether drop area not live")).thenExecute(() -> checkNetherDrops(h, level, nether, site));
	}

	private static void checkNetherDrops(GameTestHelper h, ServerLevel level, ServerLevel nether, BlockPos site) {
		var p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		var dest = new BlockPos(site.getX() * 8, site.getY(), site.getZ() * 8);
		var rules = nether.getGameRules();
		boolean keep = rules.get(GameRules.KEEP_INVENTORY);
		place(level, dest);
		try {
			rules.set(GameRules.KEEP_INVENTORY, false, nether.getServer());
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"itemLossRate":1.0,"timeoutTicks":1}}}
					"""));
			h.assertTrue(p.teleportTo(nether, site.getX() + .5, site.getY(), site.getZ() + .5,
					java.util.Set.of(), 0, 0, true), "nether unavailable");
			WeaponSlots.setCombat(p, true);
			p.getInventory().clearContent();
			p.getInventory().setItem(14, new ItemStack(Items.QUARTZ, 6));
			Downed.enter(p);
			Downed.tick(p, false);
			Downed.expire(p);
			h.assertTrue(p.level() == level && p.blockPosition().equals(dest.east())
					&& p.getHealth() == 1, "wrong return destination " + p.blockPosition());
			var drops = nether.getEntitiesOfClass(ItemEntity.class, new AABB(site).inflate(.5));
			h.assertTrue(drops.stream().anyMatch(d -> d.getItem().is(Items.QUARTZ) && d.getItem().getCount() == 6)
					&& p.getInventory().getItem(14).isEmpty(), "Nether drops " + drops.size()
							+ " inventory " + p.getInventory().getItem(14) + " at " + site);
			for (var drop : drops) drop.discard();
		} finally {
			ServerConfig.reset();
			rules.set(GameRules.KEEP_INVENTORY, keep, nether.getServer());
			remove(level, dest);
		}
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void recallLeavesTheOriginalStacksAtTheFallSiteOnce(GameTestHelper h) {
		var level = h.getLevel();
		var p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		var origin = h.absolutePos(new BlockPos(3, 81, 4));
		var blocked = origin.west(2);
		var safe = origin.east(5);
		var farther = origin.south(8);
		place(level, blocked);
		level.removeBlock(blocked.east().below(), false);
		place(level, safe);
		place(level, farther);
		var rules = level.getGameRules();
		boolean keep = rules.get(GameRules.KEEP_INVENTORY);
		try {
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"itemLossRate":1.0,"timeoutTicks":2}}}
					"""));
			p.snapTo(origin.getX() + .5, origin.getY(), origin.getZ() + .5, 0, 0);
			WeaponSlots.setCombat(p, true);
			var inventory = p.getInventory();
			inventory.clearContent();
			var named = new ItemStack(Items.DIAMOND_PICKAXE);
			named.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
			named.setDamageValue(27);
			var expected = named.copy();
			inventory.setItem(0, named);
			inventory.setItem(9, new ItemStack(Items.DIAMOND, 4));
			var unique = new ItemStack(Items.WRITTEN_BOOK);
			var tag = new net.minecraft.nbt.CompoundTag();
			tag.putBoolean("g2xmc:unique", true);
			unique.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
			inventory.setItem(10, unique);
			inventory.setItem(11, new ItemStack(Items.GOLD_INGOT, 3));
			inventory.setItem(Inventory.SLOT_OFFHAND, new ItemStack(Items.STICK, 7));
			inventory.setItem(12, new ItemStack(Items.APPLE, 2));
			var extra = BackpackStorage.empty().deposit(inventory, 1, 12);
			p.setAttached(BackpackStorage.ATTACHMENT, extra.storage());
			h.assertTrue(EmergencySlot.replace(p, ItemStack.EMPTY, new ItemStack(G2Items.catalogueItem(667))), "aid");
			Profiles.get(p).current().talents.put("support_047", 1);
			rules.set(GameRules.KEEP_INVENTORY, true, level.getServer());
			h.assertTrue(RecallLoss.apply(p, level, origin, 1) == 0 && RecallLoss.rate(p) == 0, "keepInventory");
			rules.set(GameRules.KEEP_INVENTORY, false, level.getServer());
			Downed.enter(p);
			p.setPos(p.position().add(0, 0, 3));
			h.assertFalse(Downed.tick(p, false), "early expiry");
			Downed.expire(p);
			h.assertTrue(Downed.tick(p, false), "missing expiry");
			Downed.expire(p);
			Downed.expire(p);
			h.assertTrue(p.blockPosition().equals(safe.east()) && p.isAlive() && p.getHealth() == 1,
					"nearest valid camp expected, got " + p.blockPosition());
			h.assertFalse(Downed.isDowned(p) || p.hasAttached(Downed.WINDOW)
					|| CombatState.isActive(p.getUUID()) || p.isInvulnerable(), "stale combat state");
			h.assertTrue(inventory.getItem(9).getCount() == 4 && ItemStack.matches(inventory.getItem(10), unique) && RecallLoss.unique(inventory.getItem(10)), "protected");
			h.assertTrue(inventory.getItem(0).isEmpty() && inventory.getItem(11).isEmpty()
					&& inventory.getItem(Inventory.SLOT_OFFHAND).isEmpty() && BackpackStorage.of(p).isEmpty()
					&& EmergencySlot.get(p).isEmpty(), "lost stacks still in inventory");
			var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(.5));
			h.assertTrue(drops.size() == 5 && drops.stream().anyMatch(d -> ItemStack.matches(d.getItem(), expected))
					&& drops.stream().anyMatch(d -> d.getItem().is(Items.STICK) && d.getItem().getCount() == 7),
					"dropped stacks must retain name, damage and count: " + drops.size());
			for (var drop : drops) drop.discard();
		} finally {
			ServerConfig.reset();
			rules.set(GameRules.KEEP_INVENTORY, keep, level.getServer());
			remove(level, blocked);
			remove(level, safe);
			remove(level, farther);
		}
		h.succeed();
	}
}
