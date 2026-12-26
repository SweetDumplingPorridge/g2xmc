package dev.g2xmc.combat;

import dev.g2xmc.event.G2Events;
import dev.g2xmc.loot.S08FoodService;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.talent.TalentModifiers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;

/** Check first-row effects against live weapons, enemy deaths and combat pools. */
public final class FirstLayerGameTest {
	private static ServerPlayer player(GameTestHelper helper) {
		var p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Profiles.get(p).active = "res";
		Profiles.get(p).loadout = WeaponLoadout.empty();
		return p;
	}

	@GameTest
	public void unprotectedDamageRechargeAndCapacity(GameTestHelper helper) {
		var p = player(helper);
		var ranks = Profiles.get(p).current().talents;
		double base = DamagePipeline.resolve(p, DamageKind.RANGED, 4, 1).healthDamage();
		double regen = CombatResources.shieldRegenPerSecond(p);
		long delay = CombatResources.shieldDelayTicks(p, 4.0);
		double stamina = CombatResources.staminaCapacity(p), pain = CombatResources.painCapacity(p);
		ranks.put("survival_007", 3);
		ranks.put("survival_009", 3);
		ranks.put("support_010", 3);
		double trained = DamagePipeline.resolve(p, DamageKind.RANGED, 4, 1).healthDamage();
		helper.assertTrue(base > 0 && close(trained, base * .925), "unshielded damage " + base + " / " + trained);
		helper.assertTrue(CombatResources.shieldDelayTicks(p, 4.0) == delay - 12, "universal delay reduction");
		boolean sky = p.level().dimensionType().hasSkyLight() && p.level().canSeeSky(p.blockPosition());
		helper.assertTrue(close(CombatResources.shieldRegenPerSecond(p), regen * (sky ? 1.6 : 1)), "sky only");
		helper.assertTrue(close(CombatResources.staminaCapacity(p), stamina * 1.225)
				&& close(CombatResources.painCapacity(p), pain * 1.225), "stamina and pain each scale once");
		helper.succeed();
	}

	@GameTest
	public void emptyDrawAndWeaponBonuses(GameTestHelper helper) {
		var p = player(helper);
		var state = Profiles.get(p).current();
		helper.assertTrue(WeaponSlots.assign(p, 0, GunState.create("ar"))
				&& WeaponSlots.assign(p, 1, GunState.create("smg")), "two weapons");
		var gun = WeaponSlots.loadout(p).get(0);
		gun.setMagazine(0);
		int normal = WeaponSwap.swapTicks(p, 0, 1);
		double range = WeaponActions.ballistics(p, gun, 0).maxRange();
		state.talents.put("special_002", 1);
		helper.assertTrue(WeaponSwap.swapTicks(p, 0, 1) < normal, "empty draw");
		gun.setMagazine(1);
		helper.assertTrue(WeaponSwap.swapTicks(p, 0, 1) == normal, "one in chamber disables bonus");
		state.talents.put("battle_004", 3);
		state.talents.put("battle_005", 3);
		state.talents.put("support_011", 3);
		state.talents.put("support_012", 3);
		helper.assertTrue(close(TalentModifiers.effect(p, "s13_melee_cost_gain%"), -.15)
				&& close(TalentModifiers.effect(p, "S13_melee_anim_rate%"), .15), "melee training");
		helper.assertTrue(close(WeaponActions.ballistics(p, gun, 0).maxRange(), range * 1.15), "effective range");
		helper.assertTrue(close(TalentModifiers.value(state, StatChannel.RECOIL_PERCENT), -.06), "recoil");
		helper.assertTrue(AttachmentEffects.reserveCapacity(p, 100) == 112, "reserve capacity");
		WeaponSwap.equip(p, 0);
		int elbow = QuickMelee.cooldownTicks(p);
		double force = QuickMelee.knockback(p);
		WeaponSwap.toggleHolster(p);
		helper.assertTrue(QuickMelee.cooldownTicks(p) < elbow && QuickMelee.knockback(p) < force,
				"unarmed punches must be faster and lighter");
		helper.succeed();
	}

	@GameTest
	public void radarAndVanillaHostileRewards(GameTestHelper helper) {
		var p = player(helper);
		var profile = Profiles.get(p);
		var state = profile.current();
		helper.assertTrue(G2Events.threatBand(p) == -1, "radar off");
		state.talents.put("special_001", 1);
		state.talents.put("battle_006", 3);
		state.talents.put("survival_008", 3);
		var level = helper.getLevel();
		var first = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 2);
		p.setPos(first.position());
		for (int i = 1; i < 8; i++) helper.spawn(EntityTypes.ZOMBIE, 2, 2, 2);
		helper.assertTrue(G2Events.threatBand(p) == 2, "eight hostiles must report high danger");
		long tech = profile.tech;
		int initialKills = Profiles.s08FoodTalent(p).cacheValue();
		first.hurtServer(level, level.damageSources().playerAttack(p), 1000f);
		helper.assertTrue(profile.tech == tech + 3 && Profiles.s08FoodTalent(p).cacheValue() == initialKills + 1
				&& S08FoodService.threshold(p) == 10, "a vanilla hostile pays and counts exactly once");
		helper.spawn(EntityTypes.COW, 2, 2, 3).hurtServer(level, level.damageSources().playerAttack(p), 1000f);
		helper.assertTrue(profile.tech == tech + 3 && Profiles.s08FoodTalent(p).cacheValue() == initialKills + 1,
				"no passive mob farming");
		helper.succeed();
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < 1e-5;
	}
}
