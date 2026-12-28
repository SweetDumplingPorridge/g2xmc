package dev.g2xmc.skill;

import java.util.List;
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
			} else h.assertTrue(mob.getEffect(MobEffects.BLINDNESS) != null, "flash");
			ai.interrupt();
			unit.setPos(mob.getX(), mob.getY(), mob.getZ()-5);
			h.assertFalse(ai.decide(mob,List.of(mob),1,0), "locked G");
			for (int rank = 1; rank <= 3; rank++) {
				state.skills.put(g,rank);
				SkillTimers.begin(p,id,g,0);
				float before = mob.getHealth();
				h.assertTrue(ai.decide(mob,List.of(mob),1,0) && ai.action().equals(g), "G rank " + rank);
				for (int i=0;i<60 && ai.busy();i++) ai.tick(mob,List.of(mob));
				h.assertTrue(mob.getHealth() < before && !ai.busy(), "hit and finish " + rank);
				h.assertTrue(!ai.decide(mob,List.of(mob),1,0) && SkillTimers.remaining(p,g) == 0
						&& SkillTimers.remaining(p,id,g) > 0, "caster cooldown");
			}
			SkillTimers.begin(p,id,g,0);
			h.assertTrue(ai.decide(mob,List.of(mob),1,0), "before rescue");
			Downed.enter(p);
			float hp = mob.getHealth();
			for (int i=0;i<20;i++) h.getLevel().tickNonPassenger(unit);
			h.assertTrue(!Downed.isDowned(p) && !ai.busy() && mob.getHealth() == hp
					&& SkillTimers.remaining(p,id,g) > 0, "rescue interrupts without refund");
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
				h.assertTrue(ai.decide(mob,List.of(mob),0,1) && q.equals(ai.action()),"Q " + id);
				if (id.equals("nue")) {
					h.assertTrue(ai.firstStrike() && unit.isInvisible() && !mob.canAttack(unit), "hide");
					HearingController.retaliate(mob,p);
					h.assertTrue(unit.weapon().fire(level,unit,mob) && !unit.isInvisible() && !ai.firstStrike(),"first shot");
				} else {
					for (int i=0;i<200 && ai.busy();i++) ai.tick(mob,List.of(mob));
					h.assertTrue(!ai.busy() && mob.getHealth() < 1000, "Q deals damage and stops " + id);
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
				SkillTimers.begin(p,id,g,0);
				h.assertTrue(ai.decide(mob,List.of(mob),1,0) && g.equals(ai.action()), "tier " + rank);
				for (int i=0;i<900 && ai.busy();i++) ai.tick(mob,List.of(mob));
				h.assertTrue(!ai.busy() && mob.getHealth()<1000 && unit.weapon().model().equals(unit.heldModel()),
						"normal finish " + rank);
				h.assertFalse(ai.decide(mob,List.of(mob),1,0),"cooldown");
			}
			SkillTimers.begin(p,id,g,0);
			h.assertTrue(ai.decide(mob,List.of(mob),1,0), "G before interrupt");
			float hp = mob.getHealth();
			Downed.enter(p);
			for (int i=0;i<20;i++) level.tickNonPassenger(unit);
			h.assertTrue(!ai.busy() && !Downed.isDowned(p) && mob.getHealth() == hp && SkillTimers.remaining(p,id,g)>0,
					"rescue preempts long cast");
		});
	}
}
