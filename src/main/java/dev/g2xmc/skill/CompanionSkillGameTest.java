package dev.g2xmc.skill;

import java.util.List;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.hearing.HearingController;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import dev.g2xmc.entity.FieldCompanion;
import dev.g2xmc.gametest.CompanionGameTest;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.MemberStationMenu;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;

/** Fixed selector rolls exercise actual combat against a server-side target. */
public final class CompanionSkillGameTest {
	@GameTest public void guardAndSlash(GameTestHelper h) { check(h, "mmj"); }
	@GameTest public void escapeAndRocket(GameTestHelper h) { check(h, "res"); }

	// Enter the real rescue path during a cast, without a second actor's aim or cooldown.
	private static void interruptForOwner(GameTestHelper h, FieldCompanion unit, net.minecraft.world.entity.Mob mob,
			String key) {
		var p = unit.leader();
		var actor = unit.character();
		var ai = unit.skills();
		boolean q = key.endsWith("_active");
		ai.interrupt();
		SkillTimers.begin(p,actor,key,0);
		h.assertTrue(ai.decide(mob,List.of(mob),q?0:1,q?1:0) && key.equals(ai.action()), "begin " + key);
		var start = unit.position();
		long cd = SkillTimers.remaining(p,actor,key);
		h.assertTrue(key.equals("yuk_active") ? cd==0 : cd>0, "configured cooldown " + key);
		float hp = mob.getHealth();
		h.assertTrue(Downed.enter(p) && unit.rescuing() && !ai.busy() && !unit.isInvisible(), "preempt " + key);
		for (int i=0;i<20;i++) h.getLevel().tickNonPassenger(unit);
		h.assertTrue(!Downed.isDowned(p) && !ai.busy() && mob.getHealth()==hp
				&& SkillTimers.remaining(p,actor,key)==cd && SkillTimers.remaining(p,key)==0,
				"no late damage or cooldown refund " + key);
		unit.setPos(start);
		unit.setOnGround(true);
		if (mob instanceof dev.g2xmc.entity.NecromorphMob) {
			HearingController.retaliate(mob,p);
			if (q && actor.equals("nue")) HearingController.retaliate(mob,unit);
		}
		FieldCompanion.alert(p,mob);
		if (cd>0) {
			h.assertFalse(ai.decide(mob,List.of(mob),q?0:1,q?1:0), "reject on cooldown " + key);
		} else {
			// Yuka Q spends stamina instead of a cooldown. Breaking line of fire must stop her channel.
			h.assertTrue(ai.decide(mob,List.of(mob),0,1), "resume clear beam");
			var friend = h.spawn(EntityTypes.COW, 5,2,4);
			friend.setNoAi(true);
			friend.setPos(mob.position().add(0,.35,-2));
			try {
				ai.tick(mob,List.of(mob));
				h.assertTrue(!ai.busy() && friend.getHealth()==friend.getMaxHealth() && hp==mob.getHealth(),
						"stop on friendly obstruction");
				ai.interrupt();
				h.assertFalse(ai.decide(mob,List.of(mob),0,1), "do not restart through friendly");
			} finally {
				friend.discard();
			}
		}
	}

	private static void check(GameTestHelper h, String id) {
		CompanionGameTest.station(h,"AI" + id, (p,pos,menu) -> {
			var profile = Profiles.get(p);
			h.assertTrue(menu.clickMenuButton(p,MemberStationMenu.button(id,0)), "dispatch");
			var unit = FieldCompanion.active(p);
			var ai = unit.skills();
			var mob = h.spawn(EntityTypes.ZOMBIE, 5,2,6);
			mob.setNoAi(true);
			mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
			mob.setHealth(1000);
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-2);
			FieldCompanion.alert(p,mob);
			var state = profile.of(id);
			String q = id + "_active", g = id + "_ultimate";
			profile.campVisited = false;
			state.skills.put(q,1);
			h.assertFalse(ai.decide(mob,List.of(mob),0,0), "camp gate");
			profile.campVisited = true;
			interruptForOwner(h,unit,mob,q);
			SkillTimers.begin(p,id,q,0);
			h.assertTrue(ai.decide(mob,List.of(mob),0,1) && ai.action().equals(q), "Q selected");
			h.assertFalse(ai.decide(mob,List.of(mob),0,0), "busy");
			if (id.equals("mmj")) {
				float hp = unit.getHealth();
				unit.hurtServer(h.getLevel(), p.damageSources().generic(), 3);
				double pain = ai.pain();
				h.assertTrue(pain > 0 && unit.getHealth() == hp && unit.heldModel().equals("guard"), "guard");
				unit.setPos(mob.getX(),mob.getY(),mob.getZ()-3);
				for (int i=0;i<20;i++) ai.tick(mob,List.of(mob));
				h.assertTrue(ai.pain() == pain, "delay");
				ai.tick(mob,List.of(mob));
				h.assertTrue(ai.pain() < pain, "decay during guard");
				unit.setPos(mob.getX(),mob.getY(),mob.getZ()-1);
				ai.tick(mob,List.of(mob));
				h.assertTrue(!ai.busy() && mob.getHealth() < 1000, "counter");
				h.assertTrue(DamageKind.of(mob.getLastDamageSource()) == DamageKind.MELEE, "shield burst is melee");
			} else h.assertTrue(mob.getEffect(MobEffects.BLINDNESS) != null, "flash");
			ai.interrupt();
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-5);
			h.assertFalse(ai.decide(mob,List.of(mob),1,0), "locked G");
			for (int rank = 1; rank <= 3; rank++) {
				state.skills.put(g,rank);
				interruptForOwner(h,unit,mob,g);
				SkillTimers.begin(p,id,g,0);
				float before = mob.getHealth();
				h.assertTrue(ai.decide(mob,List.of(mob),1,0) && ai.action().equals(g), "G rank " + rank);
				int duration = id.equals("mmj") ? MmjKit.chargeTicks(rank) : ResKit.castDuration(true);
				for (int i=0; i<duration; i++) {
					h.assertTrue(ai.busy(), "early finish " + i + "/" + duration);
					ai.tick(mob,List.of(mob));
				}
				h.assertTrue(mob.getHealth() < before && !ai.busy(), "hit and finish " + rank);
				var kind = id.equals("mmj") && rank < 3 ? DamageKind.MELEE : DamageKind.MAGIC;
				h.assertTrue(DamageKind.of(mob.getLastDamageSource()) == kind, "G damage type " + rank);
				h.assertTrue(!ai.decide(mob,List.of(mob),1,0) && SkillTimers.remaining(p,g) == 0
						&& SkillTimers.remaining(p,id,g) > 0, "caster cooldown");
			}
		});
	}

	@GameTest public void windAndCamera(GameTestHelper h) { sustained(h,"aya"); }
	@GameTest public void hideAndAbyss(GameTestHelper h) { sustained(h,"nue"); }
	@GameTest public void pulseAndRevolver(GameTestHelper h) { sustained(h,"ten"); }
	@GameTest public void laserAndCannon(GameTestHelper h) { sustained(h,"yuk"); }

	private static void sustained(GameTestHelper h, String id) {
		CompanionGameTest.station(h,"Cast" + id,(p,pos,menu) -> {
			var profile = Profiles.get(p);
			if (!id.equals(profile.active)) CharacterSwitch.switchTo(p,id,false);
			var gun = GunState.create("ar",GunState.Origin.SEARCH);
			profile.loadout.armory().add(gun);
			profile.loadout.equip(0,gun);
			CharacterSwitch.switchTo(p,"mmj",false);
			h.assertTrue(MemberStationMenu.open(p,pos) && p.containerMenu.clickMenuButton(p,
					MemberStationMenu.button(id,1)), "armed " + id);
			var unit = FieldCompanion.active(p);
			var ai = unit.skills();
			var level = h.getLevel();
			var mob = dev.g2xmc.world.NecromorphSpawner.spawn(level,h.absolutePos(new BlockPos(5,2,6)),
					dev.g2xmc.entity.Variant.MELEE,true,false);
			mob.setNoAi(true);
			mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
			mob.setHealth(1000);
			var start = mob.position().add(0,0,-4);
			unit.setPos(start);
			unit.setOnGround(true);
			profile.campVisited = true;
			var state = profile.of(id);
			String q=id+"_active", g=id+"_ultimate";
			state.skills.put(q,1);
			state.skills.remove(g);
			h.assertFalse(ai.decide(mob,List.of(mob),0,0),"not engaged");
			HearingController.retaliate(mob,p);
			if (id.equals("nue")) HearingController.retaliate(mob,unit);
			var saved = new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
			try {
				if (id.equals("aya")) {
					// The station fixture has a wall just outside its eight-block floor.
					// Isolate both the launch and the landing instead of relying on neighboring tests.
					for (int z=-1;z<=13;z++) for (int y=0;y<=3;y++) {
						var spot = h.absolutePos(new BlockPos(5,22+y,z));
						saved.put(spot,level.getBlockState(spot));
						level.setBlockAndUpdate(spot,y==0 && z!=10 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
					}
					var floor = h.absolutePos(new BlockPos(5,22,6));
					mob.setPos(floor.getX()+.5,floor.getY()+1,floor.getZ()+.5);
					unit.setPos(mob.position().add(0,0,-4));
					unit.setOnGround(true);
					h.assertFalse(ai.decide(mob,List.of(mob),0,1), "refuse ledge");
					level.setBlockAndUpdate(floor.south(4),Blocks.STONE.defaultBlockState());
				}
				interruptForOwner(h,unit,mob,q);
				SkillTimers.begin(p,id,q,0);
				h.assertTrue(ai.decide(mob,List.of(mob),0,1) && q.equals(ai.action()),"Q " + id);
				if (id.equals("nue")) {
					h.assertTrue(ai.firstStrike() && unit.isInvisible() && !mob.canAttack(unit), "hide");
					HearingController.retaliate(mob,p);
					h.assertTrue(unit.weapon().fire(level,unit,mob) && !unit.isInvisible() && !ai.firstStrike(),"first shot");
				} else {
					for (int i=0;i<200 && ai.busy();i++) ai.tick(mob,List.of(mob));
					h.assertTrue(!ai.busy() && mob.getHealth() < 1000, "Q deals damage and stops " + id);
					if (id.equals("ten")) h.assertTrue(mob.getLastDamageSource().is(DamageKind.BULLET), "open sky is ranged");
				}
			} finally {
				saved.forEach(level::setBlockAndUpdate);
				mob.setPos(start.add(0,0,4));
			}
			unit.setPos(start);
			ai.interrupt();
			for (int rank=1; rank<=3;rank++) {
				mob.setHealth(1000);
				state.skills.put(g,rank);
				interruptForOwner(h,unit,mob,g);
				SkillTimers.begin(p,id,g,0);
				h.assertTrue(ai.decide(mob,List.of(mob),1,0) && g.equals(ai.action()), "tier " + rank);
				for (int i=0;i<900 && ai.busy();i++) ai.tick(mob,List.of(mob));
				h.assertTrue(!ai.busy() && mob.getHealth()<1000 && unit.weapon().model().equals(unit.heldModel()),
						"normal finish " + rank);
				if (id.equals("yuk") || id.equals("ten")) {
					var type = id.equals("yuk") && rank == 3 ? DamageKind.BALLISTIC : DamageKind.BULLET;
					h.assertTrue(mob.getLastDamageSource().is(type), id + " G armour policy " + rank);
				}
				h.assertFalse(ai.decide(mob,List.of(mob),1,0),"cooldown");
			}
		});
	}

	@GameTest
	public void sameCharacterDoesNotShareEnemiesCooldownOrRescue(GameTestHelper h) {
		CompanionGameTest.station(h, "FirstGuard", (p, pos, menu) -> {
			var other = dev.g2xmc.gametest.MockConnection.named(h, "OtherGuard");
			try {
				other.setPos(p.getX()+1, p.getY(), p.getZ());
				int guard = MemberStationMenu.button("mmj", 0);
				h.assertTrue(menu.clickMenuButton(p, guard) && MemberStationMenu.open(other, pos)
						&& other.containerMenu.clickMenuButton(other, guard), "both owners deploy guards");
				var first = FieldCompanion.active(p);
				var second = FieldCompanion.active(other);
				String q = "mmj_active";
				for (var owner : List.of(p, other)) {
					Profiles.get(owner).campVisited = true;
					Profiles.get(owner).of("mmj").skills.put(q, 1);
				}
				var enemy = dev.g2xmc.world.NecromorphSpawner.spawn(h.getLevel(), h.absolutePos(new BlockPos(4,2,6)),
						dev.g2xmc.entity.Variant.MELEE, false, false);
				var distant = dev.g2xmc.world.NecromorphSpawner.spawn(h.getLevel(), h.absolutePos(new BlockPos(6,2,6)),
						dev.g2xmc.entity.Variant.MELEE, false, false);
				first.setPos(enemy.getX(), enemy.getY(), enemy.getZ()-2);
				second.setPos(distant.getX(), distant.getY(), distant.getZ()-2);
				HearingController.retaliate(enemy, p);
				HearingController.retaliate(distant, other);
				h.assertTrue(first.mayHarm(enemy) && !first.mayHarm(distant) && second.mayHarm(distant)
						&& !second.mayHarm(enemy) && !second.mayHarm(first) && !second.mayHarm(p), "independent threats");
				h.assertTrue(first.skills().decide(enemy, List.of(enemy), 0, 1), "first guard");
				h.assertTrue(SkillTimers.remaining(p, "mmj", q) > 0 && SkillTimers.remaining(other, "mmj", q) == 0
						&& !second.skills().busy(), "independent timers");
				h.assertTrue(second.skills().decide(distant, List.of(distant), 0, 1), "second guard");
				Downed.enter(p);
				h.assertTrue(first.rescuing() && !second.rescuing() && second.skills().busy(), "only first interrupts");
				for (int i=0; i<20; i++) h.getLevel().tickNonPassenger(first);
				h.assertTrue(!Downed.isDowned(p) && second.skills().busy(), "only owner revived");
			} finally {
				Downed.clear(other.getUUID());
				FieldCompanion.recall(other);
				other.closeContainer();
				other.disconnect();
				h.getLevel().getServer().getPlayerList().remove(other);
			}
		});
	}

	@GameTest
	public void rocketHitsNearSurfaceAndLimitsSelfDamage(GameTestHelper h) {
		CompanionGameTest.station(h, "BlastEdge", (p, pos, menu) -> {
			h.assertTrue(menu.clickMenuButton(p, MemberStationMenu.button("res", 0)), "dispatch");
			var unit = FieldCompanion.active(p);
			var ai = unit.skills();
			var profile = Profiles.get(p);
			profile.campVisited = true;
			var skills = profile.of("res").skills;
			var target = h.spawn(EntityTypes.ZOMBIE, 5, 2, 6);
			var near = h.spawn(EntityTypes.ZOMBIE, 5, 2, 6);
			var far = h.spawn(EntityTypes.ZOMBIE, 5, 2, 6);
			var friend = h.spawn(EntityTypes.COW, 5, 2, 6);
			var origin = target.position().add(0, 28, 0);
			for (var mob : List.of(target, near, far)) {
				mob.setBaby(false);
				mob.setNoAi(true);
				mob.setTarget(p);
				mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
				mob.setHealth(1000);
			}
			target.setPos(origin);
			unit.setPos(origin.add(0, 0, -5));
			// Move the sphere back by half a zombie width. The two flanks switch sides of its edge.
			near.setPos(origin.add(1, 0, -2.95));
			far.setPos(origin.add(1, 0, 2.70));
			friend.setPos(origin.add(-1, 0, 0));
			var velocity = friend.getDeltaMovement();
			skills.put("res_ultimate", 2);
			h.assertTrue(ai.decide(target, List.of(target, near, far, friend), 1, 0), "fire");
			h.assertTrue(target.getHealth() < 1000 && near.getHealth() < 1000 && far.getHealth() == 1000,
					"blast originates at first contact");
			h.assertTrue(friend.getHealth() == friend.getMaxHealth() && velocity.equals(friend.getDeltaMovement()),
					"no friendly blast damage or push");
			ai.interrupt();
			SkillTimers.begin(p, "res", "res_ultimate", 0);
			unit.setPos(origin.add(0, 0, -2));
			skills.put("res_ultimate", 1);
			h.assertFalse(ai.decide(target, List.of(target), 1, 0), "avoid unsafe rank I shot");
			skills.put("res_ultimate", 3);
			float hp = unit.getHealth(), before = target.getHealth();
			h.assertTrue(ai.decide(target, List.of(target), 1, 0), "point blank double shot");
			float first = target.getHealth();
			for (int t = 0; t < ResKit.castDuration(true); t++) ai.tick(target, List.of(target));
			h.assertTrue(first < before && target.getHealth() < first, "both rockets hit");
			h.assertTrue(Math.abs(hp - unit.getHealth() - .5f) < .001, "cap self damage once per cast");
			SkillTimers.begin(p, "res", "res_ultimate", 0);
			unit.setPos(origin.add(0, 0, -5));
			h.assertTrue(ai.decide(target, List.of(target), 1, 0), "start another double shot");
			float afterOne = target.getHealth();
			friend.setPos(origin.add(0, .4, -2));
			for (int t = 0; t < ResKit.castDuration(true); t++) ai.tick(target, List.of(target, friend));
			h.assertTrue(target.getHealth() == afterOne && friend.getHealth() == friend.getMaxHealth(),
					"recheck the firing line before the second rocket");
			friend.discard();
			for (var mob : List.of(target, near, far)) mob.discard();
		});
	}
}
