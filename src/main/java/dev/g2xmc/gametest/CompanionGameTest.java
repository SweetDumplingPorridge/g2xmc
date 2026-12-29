package dev.g2xmc.gametest;

import dev.g2xmc.attachment.AttachmentInstall;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.EmergencyTreatment;
import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.skill.EmergencyBonuses;
import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.equipment.ArmorPlates;
import dev.g2xmc.skill.SkillTimers;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.talent.TalentActions;
import net.minecraft.world.entity.EntityTypes;
import dev.g2xmc.entity.FieldCompanion;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import dev.g2xmc.world.camp.MemberStationMenu;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;

public final class CompanionGameTest {
	public interface Scenario {
		void run(ServerPlayer player, BlockPos station, MemberStationMenu menu);
	}

	public static void station(GameTestHelper h, String name, Scenario scenario) {
		var level = h.getLevel();
		var server = level.getServer();
		var original = CampPurchases.data(server);
		var ledger = new CampSavedData();
		var p = MockConnection.named(h, name);
		try {
			server.getDataStorage().set(CampSavedData.TYPE, ledger);
			for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
				for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
			}
			BlockPos terminal = new BlockPos(1, 2, 1), station = new BlockPos(2, 2, 1);
			h.setBlock(terminal, G2Blocks.CAMP_TERMINAL);
			h.setBlock(station, G2Blocks.MEMBER_STATION);
			var id = FacilityBindings.activate(level, h.absolutePos(terminal));
			ledger.authorize(id, Facility.EXPEDITION_MEMBER_STATION);
			var pos = h.absolutePos(station);
			h.assertTrue(FacilityBindings.bind(level, pos, Facility.EXPEDITION_MEMBER_STATION), "station bound");
			var feet = h.absolutePos(new BlockPos(3, 2, 3));
			p.setPos(feet.getX()+.5, feet.getY(), feet.getZ()+.5);
			h.assertTrue(MemberStationMenu.open(p, pos), "authorized session");
			scenario.run(p, pos, (MemberStationMenu)p.containerMenu);
		} finally {
			Downed.clear(p.getUUID());
			FieldCompanion.recall(p);
			p.closeContainer();
			p.disconnect();
			server.getPlayerList().remove(p);
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		h.succeed();
	}

	@GameTest
	public void stationCommandsBoundToOneOwnerAndSession(GameTestHelper h) {
		station(h, "FieldStation", (p, pos, menu) -> {
			int action = MemberStationMenu.button("mmj", 0);
			var other = MockConnection.named(h, "FieldOther");
			try {
				h.assertFalse(menu.clickMenuButton(other, action), "foreign station click");
				h.assertFalse(menu.clickMenuButton(p, -1) || menu.clickMenuButton(p, 1000)
						|| menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "illegal roster entry");
				h.assertTrue(menu.clickMenuButton(p, action), "deploy reserve");
				var unit = FieldCompanion.active(p);
				h.assertTrue(unit != null && !unit.isPushable() && "mmj".equals(unit.character())
						&& "aya".equals(Profiles.get(p).active), "active character unchanged");
				h.assertFalse(menu.clickMenuButton(p, action) || FieldCompanion.recall(other), "stale action");
				unit.command(other, InteractionHand.MAIN_HAND);
				h.assertFalse(unit.holding(), "other player cannot command");
				unit.command(p, InteractionHand.MAIN_HAND);
				h.assertTrue(unit.holding(), "owner toggles hold");
				h.assertTrue(MemberStationMenu.open(p, pos), "reopen");
				h.assertFalse(p.containerMenu.clickMenuButton(p, action), "cannot spawn a second companion");
				h.assertTrue(p.containerMenu.clickMenuButton(p, MemberStationMenu.button("mmj", 4)), "recall");
				h.assertTrue(unit.isRemoved() && unit.leader() == null && !FieldCompanion.recall(p), "release once");
				h.assertTrue(MemberStationMenu.open(p, pos), "fresh session");
				h.assertFalse(menu.clickMenuButton(p, action), "old menu cannot replay");
				p.setPos(p.getX()+15, p.getY(), p.getZ());
				h.assertFalse(p.containerMenu.clickMenuButton(p, action), "invalid station distance");
			} finally {
				other.disconnect();
				h.getLevel().getServer().getPlayerList().remove(other);
			}
		});
	}

	@GameTest
	public void allSixReservesRetainItemsAndRewards(GameTestHelper h) {
		station(h, "FieldRoster", (p, pos, menu) -> {
			var profile = Profiles.get(p);
			var ops = p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
			for (var id : dev.g2xmc.character.Characters.ids()) {
				if (!profile.active.equals(id)) CharacterSwitch.switchTo(p, id, false);
				var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
				item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(id));
				item.setDamageValue(17);
				p.getInventory().setItem(0, item);
				CharacterSwitch.switchTo(p, id.equals("mmj") ? "aya" : "mmj", false);
				h.assertTrue(net.minecraft.world.item.ItemStack.matches(item, profile.of(id).storedInventory()
						.orElseThrow().items().getFirst()), "retained components for " + id);
				h.assertTrue(MemberStationMenu.open(p, pos), "session for " + id);
				var before = dev.g2xmc.player.PlayerProfile.CODEC.encodeStart(ops, profile).getOrThrow();
				h.assertTrue(p.containerMenu.clickMenuButton(p, MemberStationMenu.button(id, 0)), "deploy " + id);
				var actor = FieldCompanion.active(p);
				h.assertTrue(actor != null && id.equals(actor.character()) && actor.weapon() == null, id);
				h.assertTrue(FieldCompanion.recall(p), "withdraw " + id);
				var after = dev.g2xmc.player.PlayerProfile.CODEC.encodeStart(ops, profile).getOrThrow();
				h.assertTrue(before.equals(after), "deploying " + id + " must not change character saves or gifts");
			}
		});
	}

	@GameTest
	public void noSafePlacementDoesNotLockGear(GameTestHelper h) {
		station(h, "FieldSafety", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 8);
			var level = h.getLevel();
			for (int x=-3; x<=3; x++) for (int z=-3; z<=3; z++) {
				if (x==0 && z==0) continue;
				for (int y=0; y<3; y++) {
					var spot = p.blockPosition().offset(x,y,z);
					if (level.getBlockState(spot).isAir()) level.setBlockAndUpdate(spot, Blocks.STONE.defaultBlockState());
				}
			}
			h.assertTrue(MemberStationMenu.validSession(p), "valid station with no safe floor");
			h.assertFalse(menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "do not entomb reserve");
			h.assertTrue(WeaponReserve.of(rifle) == 8 && !Profiles.get(p).loadout.onLoan(rifle.id())
					&& FieldCompanion.active(p) == null, "no debit and no orphan unit");
			level.removeBlock(pos, false);
			h.assertFalse(menu.clickMenuButton(p, MemberStationMenu.button("aya", 0)), "removed station rejected");
		});
	}

	@GameTest
	public void fallenCompanionDoesNotBlockActualCampRecall(GameTestHelper h) {
		station(h, "FieldCamp", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 7);
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "armed");
			var actor = FieldCompanion.active(p);
			actor.setPos(p.getX()+2, p.getY(), p.getZ());
			for (int y=0; y<3; y++)
				h.getLevel().setBlockAndUpdate(p.blockPosition().offset(1,y,0), Blocks.STONE.defaultBlockState());
			actor.hurtServer(h.getLevel(), p.damageSources().generic(), 99);
			Downed.enter(p);
			h.assertFalse(Downed.hasNearbyAlly(p), "fallen cannot rescue");
			int timeout = p.getAttached(Downed.WINDOW).total();
			for (int t=1; t<timeout; t++) h.assertFalse(Downed.tick(p), "early timeout");
			h.assertTrue(Downed.isDowned(p) && WeaponReserve.of(rifle)==7 && Downed.tick(p), "last tick");
			Downed.expire(p);
			h.assertTrue(!Downed.isDowned(p) && p.getHealth()==1 && actor.isRemoved()
					&& WeaponReserve.of(rifle)==7, "camp receives the player and unspent ammunition once");
			Downed.expire(p);
			h.assertTrue(WeaponReserve.of(rifle)==7 && !FieldCompanion.recall(p), "idempotent after arrival");
		});
	}

	@GameTest
	public void contactRescueAndTimeout(GameTestHelper h) {
		station(h, "FieldRescue", (p, pos, menu) -> {
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("mmj", 0)), "deploy");
			var unit = FieldCompanion.active(p);
			h.assertFalse(unit.hurtServer(h.getLevel(), unit.damageSources().indirectMagic(unit,unit), 99), "no AI friendly fire");
			unit.command(p, InteractionHand.MAIN_HAND);
			for (int n=0; n<2; n++) {
				unit.setPos(p.getX()+14, p.getY(), p.getZ());
				for (int y=0; y<3; y++) h.getLevel().setBlockAndUpdate(p.blockPosition().offset(3,y,0), Blocks.STONE.defaultBlockState());
				p.setHealth(1);
				Downed.enter(p);
				h.assertTrue(unit.holding() && unit.rescuing() && unit.distanceToSqr(p) <= 4, "hold override through wall");
				for (int i=0; i<19; i++) h.getLevel().tickNonPassenger(unit);
				h.assertTrue(Downed.isDowned(p) && p.hasAttached(Downed.RESCUE_START), "19 ticks cannot revive");
				h.getLevel().tickNonPassenger(unit);
				h.assertTrue(!Downed.isDowned(p) && p.getHealth()>1 && !unit.rescuing() && !p.hasAttached(Downed.RESCUE_START), "20 ticks revive");
			}
			Downed.enter(p);
			h.assertTrue(unit.hurtServer(h.getLevel(), p.damageSources().playerAttack(p), 99), "owner can down a rescuer");
			h.assertTrue(unit.downed() && !unit.rescuing() && !Downed.hasNearbyAlly(p) && !unit.canBeSeenAsEnemy(), "fallen ally untargetable");
			for (int i = 0; i < 200; i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(FieldCompanion.active(p) == null && unit.isRemoved() && Downed.isDowned(p),
					"unit timeout only withdraws the unit");
		});
	}

	private static GunState stowRifle(GameTestHelper h, ServerPlayer p, int reserve) {
		var profile = Profiles.get(p);
		var rack = profile.loadout;
		var rifle = GunState.create("ar", GunState.Origin.SEARCH);
		rack.armory().add(rifle);
		rack.equip(0, rifle);
		h.assertTrue(AttachmentInstall.install(p, rack.get(0), AttachmentItems.stackOf(Attachments.SUPPRESSOR),
				AttachmentSlot.MUZZLE).changed(), "stowed rifle carries a suppressor");
		WeaponReserve.set(rack.get(0), reserve);
		CharacterSwitch.switchTo(p, "mmj", false);
		p.containerMenu.broadcastChanges();
		h.assertTrue("mmj".equals(profile.active) && rack.slotOf(rifle.id()) < 0, "rifle returned on switch");
		return rack.armory().find(rifle.id());
	}

	private static void learn(ServerPlayer p, String actor, int number, int level) {
		var talent = dev.g2xmc.data.GameplayData.talents().values().stream()
				.filter(n -> n.number() == number).findFirst().orElseThrow();
		Profiles.get(p).of(actor).talents.put(talent.id(), level);
	}

	@GameTest
	public void emptyStockStillAllowsDeployment(GameTestHelper h) {
		station(h, "FieldZero", (p,pos,menu) -> {
			var rifle = stowRifle(h,p,0);
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button("aya",1)), "deploy free");
			h.assertTrue(FieldCompanion.active(p).weapon().magazine()>0 && WeaponReserve.of(rifle)==0, "virtual supply");
		});
	}

	@GameTest
	public void onlyDiscoveredHostilesCanChangeTarget(GameTestHelper h) {
		station(h, "FieldHidden", (p,pos,menu) -> {
			stowRifle(h,p,0);
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button("aya",1)), "armed");
			var unit = FieldCompanion.active(p);
			var a = dev.g2xmc.world.NecromorphSpawner.spawn(h.getLevel(), h.absolutePos(new BlockPos(1,2,6)),
					dev.g2xmc.entity.Variant.MELEE, false, false);
			var b = dev.g2xmc.world.NecromorphSpawner.spawn(h.getLevel(), h.absolutePos(new BlockPos(3,2,6)),
					dev.g2xmc.entity.Variant.MELEE, false, false);
			FieldCompanion.alert(p, null);
			a.setTarget(unit);
			h.assertTrue(!a.canAttack(unit) && a.getTargetUnchecked() == null && !unit.mayHarm(a), "unseen owner");
			dev.g2xmc.hearing.HearingController.retaliate(a, p);
			h.assertTrue(a.canAttack(unit) && unit.mayHarm(a) && !unit.mayHarm(b) && !b.canAttack(unit), "per mob");
			dev.g2xmc.hearing.HearingController.retaliate(a, unit);
			h.assertTrue(a.getTargetUnchecked() == unit && unit.mayHarm(a) && !unit.mayHarm(p), "shared threat");
			a.setTarget(null);
			h.assertFalse(unit.mayHarm(a), "lost contact");
		});
	}

	@GameTest
	public void borrowedIncendiaryShotConsumesNoPlayerStock(GameTestHelper h) {
		station(h, "FieldFire", (p,pos,menu) -> {
			var loan = stowRifle(h,p,0);
			var profile = Profiles.get(p);
			var rack = profile.loadout;
			var carried = GunState.create("ar", GunState.Origin.SEARCH);
			var other = GunState.create("smg", GunState.Origin.SEARCH);
			rack.armory().add(carried);
			rack.armory().add(other);
			rack.equip(1, carried);
			rack.equip(0, other);
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button("aya",1)), "armed");
			var unit = FieldCompanion.active(p);
			var gun = unit.weapon();
			h.assertTrue(gun.id().equals(loan.id()) && !gun.id().equals(carried.id()), "distinct rifles");
			var victim = h.spawn(EntityTypes.ZOMBIE, 1, 2, 6);
			victim.setNoAi(true);
			victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
			unit.setPos(victim.getX(), victim.getY(), victim.getZ()-2);
			var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
			long scrap = profile.scrap;
			WeaponSwap.equip(p,1);
			try {
				for (var kind : new AmmoKind[]{AmmoKind.DEF, AmmoKind.AP, AmmoKind.AP, AmmoKind.FIRE, AmmoKind.DEF}) {
					if (kind == AmmoKind.AP && gun.ammo() == kind) {
						h.assertTrue(WeaponSwap.select(p,0) && WeaponSwap.activeSlot(p)==0, "switch away to SMG");
					}
					h.assertTrue(WeaponReserve.select(rack.get(1),kind) && gun.ammo()==kind, "mirror " + kind);
					var saved = WeaponLoadout.CODEC.encodeStart(ops, rack).getOrThrow();
					unit.tickCount += 100;
					victim.clearFire();
					victim.setHealth(500);
					FieldCompanion.alert(p, victim);
					h.assertTrue(gun.fire(h.getLevel(),unit,victim) && victim.getHealth()<500
							&& victim.isOnFire()==(kind==AmmoKind.FIRE), "hit with empty stock " + kind);
					h.assertTrue(scrap==profile.scrap && saved.equals(WeaponLoadout.CODEC.encodeStart(ops, rack).getOrThrow()),
							"no changes to supplies, magazines, loans or attachments " + kind);
				}
			} finally {
				WeaponSwap.clear(p.getUUID());
			}
			h.assertTrue(WeaponReserve.select(rack.get(1),AmmoKind.FIRE), "fire before storage");
			rack.store(1);
			h.assertTrue(gun.ammo() == AmmoKind.DEF, "no mirror from storage");
		});
	}

	@GameTest
	public void staleAndUnavailableGunsCannotBeIssued(GameTestHelper h) {
		station(h, "FieldQuote", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 5);
			int action = MemberStationMenu.button("aya", 1);
			h.assertTrue(menu.armed("aya"), "configured primary");
			h.assertFalse(menu.clickMenuButton(p, MemberStationMenu.button("aya", 3)), "retired action rejected");
			var rack = Profiles.get(p).loadout;
			rack.equip(0, rifle);
			h.assertFalse(menu.clickMenuButton(p, action), "cannot lend a held gun");
			h.assertTrue(!menu.armed("aya") && FieldCompanion.active(p) == null,
					"occupied gun not offered");
			h.assertFalse(menu.clickMenuButton(p, MemberStationMenu.button("res", 1)),
					"no invented gun for an unconfigured character");
		});
	}

	@GameTest
	public void interruptedReloadAndWorldChangePreserveOneBalance(GameTestHelper h) {
		station(h, "FieldTransit", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 60);
			h.assertTrue(menu.armed("aya") && menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "deploy");
			var unit = FieldCompanion.active(p);
			var gun = unit.weapon();
			int spent = gun.magazine();
			var mob = h.spawn(EntityTypes.ZOMBIE, 1, 2, 6);
			mob.setNoAi(true);
			mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
			mob.setHealth(1000);
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-4);
			for (int i = 0; i < 1600 && !(gun.reloading() && gun.shots() == spent * 3); i++) {
				mob.setHealth(1000);
				if (i % 50 == 0) FieldCompanion.alert(p, mob);
				h.getLevel().tickNonPassenger(unit);
			}
			h.assertTrue(gun.reloading() && gun.magazine() == 0 && gun.shots() == spent * 3 && WeaponReserve.of(rifle) == 60,
					"empty reload never creates ammunition");
			Downed.enter(p);
			h.assertTrue(!gun.reloading() && gun.magazine() == 0, "rescue interrupts a reload");
			Downed.revive(p, p);
			FieldCompanion.alert(p, mob);
			h.getLevel().tickNonPassenger(unit);
			h.assertTrue(gun.reloading() && gun.magazine() == 0, "reload restarts from empty");
			var other = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
			h.assertTrue(p.teleportTo(other, 0, 100, 0, java.util.Set.of(), 0, 0, true), "dimension changed");
			h.assertTrue(unit.isRemoved() && !FieldCompanion.recall(p) && WeaponReserve.of(rifle) == 60,
					"transfer releases only the firearm");
			gun.release();
			h.assertTrue(WeaponReserve.of(rifle) == 60 && !gun.fire(h.getLevel(), unit, mob),
					"old deployment cannot fire or return twice");
		});
	}

	@GameTest
	public void realLoanLeavesReserveUntouched(GameTestHelper h) {
		station(h, "FieldRifle", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 30);
			var rack = Profiles.get(p).loadout;
			var own = GunState.create("ar", GunState.Origin.SEARCH);
			rack.armory().add(own);
			rack.equip(0, own);
			learn(p, "aya", 75, 1);
			learn(p, "mmj", 75, 1);
			learn(p, "mmj", 54, 2);
			int oldCap = WeaponReserve.capacity(p, rifle.definition(), rifle);
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "armed deploy");
			var unit = FieldCompanion.active(p);
			var gun = unit.weapon();
			h.assertTrue(gun != null && gun.id().equals(rifle.id()) && gun.magazine() > 0, "right UUID");
			h.assertTrue(TalentActions.rearRanks(p) == 2 && TalentActions.supported(p, 10), "combined flanking");
			h.assertTrue(WeaponReserve.capacity(p, rifle.definition(), rifle) > oldCap,
					"two real rifles apply the shared capacity bonus");
			h.assertTrue(WeaponReserve.of(rifle) == 30, "issue once");
			for (var kind : new AmmoKind[]{AmmoKind.AP, AmmoKind.FIRE, AmmoKind.DEF}) {
				h.assertTrue(WeaponReserve.select(rack.get(0), kind) && gun.ammo() == kind, "mirror " + kind);
			}
			rack.equip(0, rifle);
			rack.armory().remove(rifle.id());
			h.assertFalse(AttachmentInstall.remove(p, rifle, AttachmentSlot.MUZZLE).changed(),
					"loan cannot be stripped of its suppressor");
			h.assertTrue(rack.get(0).id().equals(own.id()) && rack.onLoan(rifle.id())
					&& !rack.armory().find(rifle.id()).isEmpty(), "cannot equip or remove a loan");
			var mob = h.spawn(EntityTypes.ZOMBIE, 1, 2, 6);
			mob.setNoAi(true);
			mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
			mob.setHealth(500);
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-4);
			unit.command(p, InteractionHand.MAIN_HAND);
			for (int i = 0; i < 20; i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(mob.getHealth() == 500 && unit.scanCount() == 0, "quiet until the owner attacks");
			var blocker = h.spawn(EntityTypes.COW, 1, 2, 4);
			blocker.setNoAi(true);
			h.assertFalse(unit.canCover(blocker) || unit.canCover(p), "neutral and owner are never targets");
			blocker.setPos(mob.getX(), mob.getY()+.4, mob.getZ()-2);
			FieldCompanion.alert(p, mob);
			for (int i = 0; i < 12; i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(mob.getHealth() == 500 && gun.shots() == 0 && WeaponReserve.of(rifle) == 30,
					"do not shoot through a friendly body");
			blocker.discard();
			h.setBlock(new BlockPos(1, 3, 4), Blocks.STONE);
			h.setBlock(new BlockPos(1, 2, 4), Blocks.STONE);
			for (int i = 0; i < 12; i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(gun.shots() == 0 && WeaponReserve.of(rifle) == 30, "wall blocks shooting");
			h.setBlock(new BlockPos(1, 3, 4), Blocks.AIR);
			h.setBlock(new BlockPos(1, 2, 4), Blocks.AIR);
			FieldCompanion.alert(p, mob);
			var beforeNoise = dev.g2xmc.noise.NoiseBus.last();
			for (int i = 0; i < 70 && gun.shots() < 3; i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(mob.getHealth() < 500 && gun.shots() == 3 && WeaponReserve.of(rifle) == 30,
					"three shots leave reserve untouched");
			h.assertTrue(beforeNoise.equals(dev.g2xmc.noise.NoiseBus.last()), "no player noise");
			var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
			var saved = WeaponLoadout.CODEC.encodeStart(ops, rack).getOrThrow();
			var loaded = WeaponLoadout.CODEC.parse(ops, saved).getOrThrow();
			h.assertTrue(!loaded.onLoan(rifle.id()) && WeaponReserve.of(loaded.armory().find(rifle.id())) == 30
					&& loaded.armory().find(rifle.id()).attachments().equals(rifle.attachments()), "relogin reconciles exactly once");
			h.assertTrue(rack.onLoan(rifle.id()) && WeaponReserve.of(rifle) == 30,
					"autosave did not mutate the live loan");
			CharacterSwitch.switchTo(p, "aya", false);
			h.assertTrue(FieldCompanion.active(p) == null && rack.get(0).id().equals(rifle.id())
					&& WeaponReserve.of(rack.get(0)) == 30, "switch releases before restoring character");
			gun.release();
			h.assertTrue(WeaponReserve.of(rack.get(0)) == 30, "stale release has no effect");
		});
	}

	@GameTest
	public void finishingShotPaysOneHuntAndNoPersonalTechnology(GameTestHelper h) {
		station(h, "FieldCredit", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 10);
			var profile = Profiles.get(p);
			profile.current().talents.put("battle_006", 3);
			learn(p,"aya",35,3);
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "armed");
			var unit = FieldCompanion.active(p);
			var level = h.getLevel();
			var mob = dev.g2xmc.world.NecromorphSpawner.spawn(level, h.absolutePos(new BlockPos(1, 2, 6)),
					dev.g2xmc.entity.Variant.MELEE, false, false);
			mob.setNoAi(true);
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-2);
			// Login paid the base daily allowance before dispatch. The companion cannot top it up.
			long beforeDaily = profile.tech;
			CommissionBoard.onDaily(p);
			h.assertTrue(CommissionBoard.limit(p)==3 && profile.tech==beforeDaily, "do not borrow companion #35");
			var hunt = dev.g2xmc.block.CommissionTalentGameTest.trackBladeHunt(p);
			long credits = profile.credits;
			long tech = profile.tech;
			double xp = profile.current().exp;
			long amount = dev.g2xmc.loot.CreditDrops.killCredits(dev.g2xmc.loot.NecromorphLoot.tierOf(mob));
			h.assertTrue(mob.hurtServer(level, p.damageSources().playerAttack(p), 1), "earlier personal hit");
			mob.setHealth(1);
			FieldCompanion.alert(p, mob);
			dev.g2xmc.world.NoiseRaidGameTest.checkOneDeath(h, mob.blockPosition(), () -> {
				level.tickNonPassenger(unit);
				h.assertFalse(mob.isAlive(), "companion must land the finishing shot");
				mob.discard();
			});
			h.assertTrue(hunt.getAsInt() == 1 && profile.current().exp == xp + 60
					&& profile.credits == credits + amount && profile.tech == tech,
					"one hunt, base XP and credits; no personal kill perk");
			h.assertTrue(FieldCompanion.recall(p) && WeaponReserve.of(rifle) == 10, "one free shot");
		});
	}

	@GameTest
	public void companionKillUsesOneExperienceAndOneFoodCounter(GameTestHelper h) {
		station(h, "FieldKill", (p, pos, menu) -> {
			var rifle = stowRifle(h, p, 4);
			var profile = Profiles.get(p);
			profile.of("aya").talents.put("survival_008", 1);
			profile.current().talents.put("survival_008", 1);
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("aya", 1)), "deploy limited reserves");
			var unit = FieldCompanion.active(p);
			h.assertTrue(unit.weapon().magazine() > 4 && WeaponReserve.of(rifle) == 4, "no spare ammunition minted");
			var mob = h.spawn(EntityTypes.ZOMBIE, 1, 2, 6);
			mob.setNoAi(true);
			mob.setHealth(1);
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-2);
			double before = profile.current().exp;
			int reserveCounter = Profiles.s08CharacterCounts(p).slot("aya").cacheValue();
			int ownerCounter = Profiles.s08FoodTalent(p).cacheValue();
			FieldCompanion.alert(p, mob);
			for (int i = 0; i < 20 && mob.isAlive(); i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(!mob.isAlive() && profile.current().exp == before + 60,
					"AI gives one base XP award, got " + profile.current().exp);
			h.assertTrue(Profiles.s08CharacterCounts(p).slot("aya").cacheValue() == reserveCounter + 1
					&& Profiles.s08FoodTalent(p).cacheValue() == ownerCounter, "only the actual shooter increments S08");
			h.assertTrue(FieldCompanion.recall(p) && WeaponReserve.of(rifle) == 4, "reserve unchanged");
		});
	}

	@GameTest
	public void supportDependsOnHealthDistanceAndTimers(GameTestHelper h) {
		station(h, "FieldTeam", (p, pos, menu) -> {
			for (int n : new int[]{16, 84, 96, 101}) learn(p, "aya", n, 3);
			learn(p, "aya", 39, 1);
			learn(p, "aya", 120, 2);
			learn(p, "mmj", 120, 2);
			h.assertTrue(AttachmentEffects.NONE.fireRateWithGear(p) == 1, "no support before deploy");
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("mmj", 0)), "deploy");
			var unit = FieldCompanion.active(p);
			h.assertTrue(dev.g2xmc.loot.GearLoot.extraDrops(p, "small") == 0
					&& dev.g2xmc.loot.GearLoot.extraDrops(p, "normal") == 3, "shared bonus caps at 3, excludes small");
			unit.setPos(p.getX()+10, p.getY(), p.getZ());
			h.assertTrue(Math.abs(AttachmentEffects.NONE.fireRateWithGear(p)-1.15) < 1e-6, "both perks at 10m");
			unit.setPos(p.getX()+10.01, p.getY(), p.getZ());
			h.assertTrue(Math.abs(AttachmentEffects.NONE.fireRateWithGear(p)-1.06) < 1e-6, "only long-range perk");
			unit.setPos(p.getX()+1, p.getY(), p.getZ());
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, dev.g2xmc.equipment.GearFactory.create(302, 17L));
			double max = ArmorPlates.maximum(p);
			ArmorPlates.consume(p, max * .6);
			TalentActions.second(p, 20);
			h.assertTrue(max > 0 && Math.abs(ArmorPlates.remaining(p)-max*.9) < .01, "field repair restores half");
			ArmorPlates.consume(p, max * .6);
			TalentActions.second(p, 40);
			h.assertTrue(Math.abs(ArmorPlates.remaining(p)-max*.3) < .01, "repair cannot loop");
			float hp = p.getHealth();
			unit.hurtServer(h.getLevel(), p.damageSources().generic(), 100);
			h.assertTrue(unit.downed() && AttachmentEffects.NONE.fireRateWithGear(p) == 1
					&& dev.g2xmc.loot.GearLoot.extraDrops(p, "normal") == 2, "lost support immediately");
			h.assertTrue(Math.abs(TalentActions.vengeance(p)-.30) < 1e-6 && SkillTimers.remaining(p, "mine_cd") == 2400,
					"owner's revenge and mine armed once");
			unit.command(p, InteractionHand.MAIN_HAND);
			h.assertTrue(!unit.downed() && unit.getHealth() > 1 && p.getHealth() == hp, "real owner can revive");
			SkillTimers.reduce(p, "vengeance", 200);
			FieldCompanion.recall(p);
			h.assertTrue(MemberStationMenu.open(p, pos) && p.containerMenu.clickMenuButton(p,
					MemberStationMenu.button("mmj", 0)), "redeploy");
			FieldCompanion.active(p).hurtServer(h.getLevel(), p.damageSources().generic(), 100);
			h.assertTrue(TalentActions.vengeance(p) == 0, "redeploy cannot bypass revenge cooldown");
		});
	}

	@GameTest
	public void oneBlockTunnelAndWaterRescuesKeepTheSameUnit(GameTestHelper h) {
		station(h,"FieldTunnel",(p,pos,menu) -> {
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("mmj",0)), "deploy");
			var unit = FieldCompanion.active(p);
			var level = h.getLevel();
			var feet = p.blockPosition();
			for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++) {
				level.setBlockAndUpdate(feet.offset(dx,1,dz), Blocks.STONE.defaultBlockState());
				if (dx != 0) level.setBlockAndUpdate(feet.offset(dx,0,dz), Blocks.STONE.defaultBlockState());
			}
			// Low, one-wide passage, then a flooded passage. Neither allows a standing rescue.
			for (var floor : new net.minecraft.world.level.block.Block[]{Blocks.AIR, Blocks.WATER}) {
				level.setBlockAndUpdate(feet, floor.defaultBlockState());
				unit.setPos(p.getX()+3, p.getY(), p.getZ());
				h.assertTrue(Downed.enter(p), "down");
				for (int tick=0; tick<20; tick++) {
					h.assertTrue(unit.rescuing() && unit.distanceToSqr(p)<=4 && level.noBlockCollision(unit,unit.getBoundingBox()),
							"rescue overlaps tunnel " + floor + " on tick " + tick);
					level.tickNonPassenger(unit);
				}
				h.assertTrue(!Downed.isDowned(p) && FieldCompanion.active(p)==unit, "rescue in confined space");
			}
			level.setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(feet.above(), Blocks.AIR.defaultBlockState());
			for (int i=0; i<12; i++) level.tickNonPassenger(unit);
			h.assertTrue(unit.getBbHeight()>1.7 && level.noBlockCollision(unit,unit.getBoundingBox()), "restore height");
		});
	}

	@GameTest
	public void assistedReviveCancelsAPendingSelfRescue(GameTestHelper h) {
		station(h,"FieldAid",(p,pos,menu) -> {
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button("mmj",0)), "deploy");
			var unit = FieldCompanion.active(p);
			var helper = MockConnection.named(h,"FieldMedic");
			try {
				p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
				CombatState.set(p.getUUID(), true);
				Profiles.get(p).current().talents.put("special_087", 1);
				var bandage = new net.minecraft.world.item.ItemStack(
						dev.g2xmc.registry.G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID), 2);
				p.getInventory().setItem(8,bandage.copy());
				h.assertTrue(EmergencySlot.swap(p,8), "equip bandages");
				for (int winner=0;winner<3;winner++) {
					h.assertTrue(Downed.enter(p) && EmergencyTreatment.start(p), "self rescue begins " + winner);
					while (EmergencyTreatment.remaining(p)>1) CombatEating.tick(p);
					for (int i=0;i<19;i++) h.getLevel().tickNonPassenger(unit);
					if (winner==0) h.assertTrue(Downed.revive(p,helper), "human wins");
					if (winner==2) CombatEating.tick(p);
					h.getLevel().tickNonPassenger(unit);
					h.assertFalse(Downed.revive(p,helper) || Downed.reviveByCompanion(p,unit), "already rescued");
					float hp = p.getHealth();
					CombatEating.tick(p);
					h.assertTrue(!Downed.isDowned(p) && hp==p.getHealth() && !EmergencyTreatment.busy(p),
							"one stand-up, no extra healing");
					h.assertTrue(EmergencySlot.get(p).getCount()==(winner==2?1:2)
							&& EmergencyTreatment.cooldown(p)==(winner==2?EmergencyBonuses.SELF_RESCUE_COOLDOWN_TICKS:0),
							"only a successful self rescue may spend the item or cooldown, winner " + winner);
				}
			} finally {
				EmergencyTreatment.cancel(p);
				CombatState.clear(p.getUUID());
				helper.disconnect();
				h.getLevel().getServer().getPlayerList().remove(helper);
			}
		});
	}

	@GameTest
	public void cliffAndLavaEdgesKeepRescueOnSolidGround(GameTestHelper h) {
		station(h,"FieldLedge",(p,pos,menu) -> {
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button("mmj",0)), "deploy");
			var unit = FieldCompanion.active(p);
			var level = h.getLevel();
			var feet = p.blockPosition().above(14);
			level.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
			p.setPos(feet.getX()+.5,feet.getY(),feet.getZ()+.5);
			for (var edge : new net.minecraft.world.level.block.Block[]{Blocks.AIR,Blocks.LAVA}) {
				for (int dx=-1;dx<=1;dx++) for (int dz=-1;dz<=1;dz++) {
					if (dx!=0 || dz!=0) level.setBlockAndUpdate(feet.offset(dx,-1,dz),edge.defaultBlockState());
				}
				h.assertTrue(Downed.enter(p), "down on pillar " + edge);
				for (int i=0;i<20;i++) {
					h.assertTrue(unit.blockPosition().equals(feet) && !level.containsAnyLiquid(unit.getBoundingBox()),
							"stay on sole dry block " + edge);
					level.tickNonPassenger(unit);
				}
				h.assertTrue(!Downed.isDowned(p) && !unit.downed() && !unit.isOnFire(),"rescue " + edge);
			}
		});
	}

	@GameTest
	public void friendlyFireCanDownCompanionWithoutCreatingAggro(GameTestHelper h) {
		station(h,"FieldHit",(p,pos,menu) -> {
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button("mmj",0)), "deploy");
			var unit = FieldCompanion.active(p);
			unit.setPos(p.position().add(0,.5,2));
			p.setYRot(0);
			p.setXRot(0);
			float hp = unit.getHealth();
			dev.g2xmc.combat.Hitscan.fire(p,4,10,0,1,0,0,AmmoKind.AP,-1,0);
			float base = hp-unit.getHealth();
			h.assertTrue(base>0, "ordinary bullet should injure a companion");
			unit.setHealth(hp);
			unit.invulnerableTime = 0;
			learn(p,"aya",112,3);
			dev.g2xmc.combat.Hitscan.fire(p,4,10,0,1,0,0,AmmoKind.AP,-1,0);
			h.assertTrue(Math.abs(hp-unit.getHealth()-base*1.09)<.001, "special ammo talent applies once");
			h.assertFalse(unit.mayHarm(p) || unit.strike(p,50), "no retaliation");
			h.assertTrue(dev.g2xmc.skill.KitTools.hit(p,unit,100,dev.g2xmc.combat.DamageKind.MAGIC)
					&& unit.downed() && !unit.isRemoved(), "lethal player skill downs instead of killing");
		});
	}
}
