package dev.g2xmc.combat;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.WornGear;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.AyaKit;
import dev.g2xmc.skill.KitRuntime;
import dev.g2xmc.skill.MmjKit;
import dev.g2xmc.skill.NueKit;
import dev.g2xmc.skill.ResKit;
import dev.g2xmc.skill.TenKit;
import dev.g2xmc.skill.YukKit;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Server-side wiring for character defence and hurt reactions (plan §4). */
public final class KitDefenseGameTest {
	private static final long SEED = 0x5EED_0A11L;
	private static final double EPS = 1.0e-6;

	@GameTest(maxTicks = 80)
	public void mmjConvertsDodgeAndReducesFrontalHits(GameTestHelper helper) {
		ServerPlayer probeFront = fixture(helper, "nue");
		ServerPlayer probeSide = fixture(helper, "nue");
		ServerPlayer mmjFront = fixture(helper, "mmj");
		ServerPlayer mmjSide = fixture(helper, "mmj");
		try {
			for (ServerPlayer player : new ServerPlayer[] { probeFront, probeSide, mmjFront, mmjSide }) {
				Profiles.get(player).current().stats.put("dex", 282);
				player.setYRot(0.0f);
				player.setYHeadRot(0.0f);
				player.setHealth(player.getMaxHealth());
			}
			double dodge = DamagePipeline.dodgeChance(mmjFront);
			helper.assertTrue(dodge > 0.0 && dodge < 0.90,
					"fixture needs a positive dodge chance below the front reduction cap");

			double raw = 10.0;
			var baselineFront = DamagePipeline.resolve(probeFront, DamageKind.MELEE, raw, 1.0,
					fromAngle(probeFront, 0.0, 5.0));
			var baselineSide = DamagePipeline.resolve(probeSide, DamageKind.MELEE, raw, 1.0,
					fromAngle(probeSide, 120.0, 5.0));
			helper.assertTrue(Math.abs(baselineFront.healthDamage() - baselineSide.healthDamage()) < EPS,
					"probe front and side hits must have the same baseline");

			var front = DamagePipeline.resolve(mmjFront, DamageKind.MELEE, raw, 0.0,
					fromAngle(mmjFront, 0.0, 5.0));
			helper.assertFalse(front.dodged(), "Momiji must convert dodge instead of rolling it");
			double expectedFront = baselineFront.healthDamage() * (1.0 - dodge - 0.10);
			helper.assertTrue(Math.abs(front.healthDamage() - expectedFront) < EPS,
					"front hit should lose 10% plus the converted dodge value");

			var side = DamagePipeline.resolve(mmjSide, DamageKind.MELEE, raw, 0.0,
					fromAngle(mmjSide, 120.0, 5.0));
			helper.assertFalse(side.dodged(), "Momiji must not roll dodge outside the front arc");
			double expectedSide = baselineSide.healthDamage() * (1.0 - dodge);
			helper.assertTrue(Math.abs(side.healthDamage() - expectedSide) < EPS,
					"outside the front arc only the converted dodge reduction remains");
		} finally {
			cleanup(probeFront, probeSide, mmjFront, mmjSide);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void mmjEachWornArmorPieceAddsTwoPercentEfficiencyAndCoverage(GameTestHelper helper) {
		ServerPlayer mmj = fixture(helper, "mmj");
		ServerPlayer probe = fixture(helper, "nue");
		EquipmentSlot[] slots = {
				EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
		};
		String[] kinds = {
				"NewEnumerator6", "NewEnumerator9", "NewEnumerator12", "NewEnumerator7"
		};
		try {
			for (int i = 0; i < slots.length; i++) {
				int id = firstOfKind(helper, kinds[i]);
				ItemStack stack = GearFactory.create(id, SEED + i);
				mmj.setItemSlot(slots[i], stack);
				probe.setItemSlot(slots[i], stack.copy());

				int count = WornGear.armorPieceCount(mmj);
				helper.assertTrue(count == i + 1,
						"expected " + (i + 1) + " worn armour pieces, got " + count);

				double base = ArmorMath.efficiency(GameplayData.armorRules(), DamageLayer.ARMOR,
						DamageKind.MELEE, G2Armor.toughness(mmj));
				double mmjEfficiency = G2Armor.efficiency(mmj, DamageKind.MELEE);
				double probeEfficiency = G2Armor.efficiency(probe, DamageKind.MELEE);
				helper.assertTrue(Math.abs(mmjEfficiency - probeEfficiency - base * 0.02 * count) < EPS,
						"each armour piece must add 2% armour efficiency");
				helper.assertTrue(Math.abs(G2Armor.toughness(mmj) - G2Armor.toughness(probe)) < EPS,
						"the two fixtures must wear identical gear");

				double probeCoverage = G2Armor.coverage(probe);
				double maxCoverage = Math.min(1.0, GameplayData.armorRules().coverageMax());
				double expectedCoverage = Math.min(maxCoverage, probeCoverage + 0.02 * count);
				helper.assertTrue(Math.abs(G2Armor.coverage(mmj) - expectedCoverage) < EPS,
						"each armour piece must add 2% coverage");
			}
		} finally {
			cleanup(mmj, probe);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void mmjGuardConvertsIncomingHitToPain(GameTestHelper helper) {
		ServerPlayer mmj = fixture(helper, "mmj");
		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		try {
			helper.assertTrue(MmjKit.cast(mmj, false), "Q must raise the guard");
			helper.assertTrue(MmjKit.guarding(mmj), "Q must report guarding");
			float healthBefore = mmj.getHealth();
			double painBefore = CombatResources.pain(mmj);
			DamageSource source = helper.getLevel().damageSources().mobAttack(attacker);
			boolean allowed = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker()
					.allowDamage(mmj, source, 10.0f);
			helper.assertFalse(allowed, "the guard hit must be taken over");
			helper.assertTrue(Math.abs(mmj.getHealth() - healthBefore) < 1.0e-4,
					"guarding must not reduce health");
			helper.assertTrue(Math.abs((CombatResources.pain(mmj) - painBefore) - 10.0 / 6.0) < EPS,
					"guarding must convert damage to pain with divisor 6 at zero stats");
			helper.assertTrue(MmjKit.guarding(mmj), "a small guarded hit must not release the guard");
		} finally {
			cleanup(mmj);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void tenFleshEfficiencyPainSuppressionAndLethalAreWired(GameTestHelper helper) {
		ServerPlayer ten = fixture(helper, "ten");
		ServerPlayer probe = fixture(helper, "nue");
		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		try {
			double base = ArmorMath.efficiency(GameplayData.armorRules(), DamageLayer.FLESH,
					DamageKind.MAGIC, 0.0);
			double normal = G2Armor.fleshEfficiency(probe, DamageKind.MAGIC);
			double tenValue = G2Armor.fleshEfficiency(ten, DamageKind.MAGIC);
			helper.assertTrue(Math.abs(normal - base) < EPS,
					"probe flesh efficiency should be the unmodified base");
			helper.assertTrue(Math.abs(tenValue - base * 1.40) < EPS,
					"Tenshi must gain 40% flesh efficiency");

			var input = new DamagePipeline.Input(
					0.0, 1.0, false,
					0.0, 0.0, false,
					0.0, 0.0, 1.0, 1.0,
					0.0, 100.0);
			var noPain = DamagePipeline.apply(input, 10.0, 0.0, false, 0.0);
			helper.assertTrue(Math.abs(noPain.painAdded()) < EPS,
					"zero pain fraction must add no pain");
			helper.assertTrue(Math.abs(noPain.healthDamage() - 10.0) < EPS,
					"zero pain fraction must leave all damage on health");

			helper.assertFalse(TenKit.ignoresPain(ten), "fixture must not start in G state");
			helper.assertTrue(TenKit.cast(ten, true), "Tenshi G must start");
			helper.assertTrue(TenKit.ignoresPain(ten), "G must suppress pain accrual");
			double painBefore = CombatResources.pain(ten);
			Vec3 attackerPosition = fromAngle(ten, 0.0, 5.0);
			var result = DamagePipeline.resolve(ten, DamageKind.MELEE, 10.0, 1.0, attackerPosition);
			helper.assertTrue(Math.abs(result.painAdded()) < EPS,
					"G must zero the pipeline pain fraction");
			helper.assertTrue(Math.abs(CombatResources.pain(ten) - painBefore) < EPS,
					"the pain pool must not move while G is active");

			TenKit.clear(ten);
			ten.setHealth(1.0f);
			DamageSource source = helper.getLevel().damageSources().mobAttack(attacker);
			boolean allowed = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker()
					.allowDamage(ten, source, 500.0f);
			helper.assertFalse(allowed, "the lethal hit must be taken over by TenKit.onLethal");
			helper.assertTrue(TenKit.invulnerable(ten),
					"a lethal hit must arm TenKit invulnerability");
			helper.assertTrue(KitRuntime.invulnerable(ten),
					"KitRuntime must expose the lethal invulnerability window");
		} finally {
			cleanup(ten, probe);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void ayaFallDodgePainDelayAndArmourBreakAreWired(GameTestHelper helper) {
		ServerPlayer aya = fixture(helper, "aya");
		ServerPlayer other = fixture(helper, "mmj");
		try {
			helper.assertTrue(Math.abs(AyaKit.fallDamage(aya, 10.0f) - 6.0f) < 1.0e-4f,
					"Aya fall damage must be reduced by 40%");
			helper.assertTrue(Math.abs(G2Armor.fallDamageMultiplier(aya) - 0.60) < EPS,
					"combat Aya must take 40% less fall damage");
			CombatState.set(aya.getUUID(), false);
			helper.assertTrue(Math.abs(G2Armor.fallDamageMultiplier(aya) - 1.0) < EPS,
					"Aya fall reduction must not leak outside combat");
			CombatState.set(aya.getUUID(), true);
			helper.assertTrue(Math.abs(G2Armor.fallDamageMultiplier(other) - 1.0) < EPS,
					"other characters must keep the normal fall multiplier");

			double baseDodge = DamagePipeline.dodgeChance(other);
			double ayaDodge = DamagePipeline.dodgeChance(aya);
			double cap = GameplayData.statCaps().dodgeChance();
			helper.assertTrue(Math.abs(ayaDodge - Math.min(cap, baseDodge + 0.05)) < EPS,
					"Aya must add +5% dodge in the shared dodge calculation");

			CombatResources.clear(aya.getUUID());
			CombatResources.clear(other.getUUID());
			CombatResources.refillFresh(aya);
			CombatResources.refillFresh(other);
			double ayaMax = CombatResources.painMax(aya);
			double otherMax = CombatResources.painMax(other);
			helper.assertTrue(ayaMax > 0.0 && otherMax > 0.0, "fixture needs pain capacity");
			CombatResources.addPain(aya, ayaMax * 0.25);
			CombatResources.addPain(other, otherMax * 0.25);
			double ayaBefore = CombatResources.pain(aya);
			double otherBefore = CombatResources.pain(other);

			// The control is Momiji: compare decay rates after her on-hit delay.
			for (int tick = 0; tick < 20; tick++) CombatResources.tick(other);
			helper.assertTrue(CombatResources.pain(other) == otherBefore, "impact must delay Momiji's recovery");
			CombatResources.tick(aya);
			CombatResources.tick(other);
			double ayaDrain = ayaBefore - CombatResources.pain(aya);
			double otherDrain = otherBefore - CombatResources.pain(other);
			helper.assertTrue(otherDrain > EPS, "control pain drain must be positive");
			helper.assertTrue(Math.abs(ayaDrain / otherDrain - 1.25) < EPS,
					"Aya's 20% shorter pain delay must drain pain 1.25x faster");

			var armor = aya.getAttribute(Attributes.ARMOR);
			helper.assertTrue(armor != null, "fixture needs the armor attribute");
			armor.setBaseValue(20.0);
			G2Armor.refillFresh(aya);
			double capacityBefore = G2Armor.capacity(aya);
			helper.assertTrue(capacityBefore > EPS, "armor points must create plate capacity");
			helper.assertFalse(AyaKit.invulnerable(aya), "break invulnerability must start off");
			var result = DamagePipeline.resolve(aya, DamageKind.MELEE, capacityBefore * 1.5, 1.0,
					fromAngle(aya, 0.0, 5.0));
			helper.assertTrue(result.armourConsumed() > EPS, "the hit must consume the plate");
			helper.assertTrue(G2Armor.capacity(aya) <= EPS, "the hit must break the plate");
			helper.assertTrue(AyaKit.invulnerable(aya),
					"breaking the plate must call AyaKit.onBreak");
			helper.assertTrue(KitRuntime.invulnerable(aya),
					"KitRuntime must expose AyaKit break invulnerability");
		} finally {
			cleanup(aya, other);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void resStunInvulnerabilityCancelsBeforeThePipeline(GameTestHelper helper) {
		ServerPlayer player = fixture(helper, "res");
		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		try {
			double painMax = CombatResources.painMax(player);
			helper.assertTrue(painMax > 0.0, "fixture needs pain capacity");
			CombatResources.addPain(player, painMax);
			CombatResources.tick(player);
			helper.assertTrue(CombatResources.isStunned(player), "full pain must stun the player");

			double painBefore = CombatResources.pain(player);
			double shieldBefore = CombatResources.shield(player);
			float healthBefore = player.getHealth();
			DamageSource source = helper.getLevel().damageSources().mobAttack(attacker);
			helper.assertTrue(KitRuntime.invulnerable(player),
					"KitRuntime must expose Reisen's stun invulnerability");

			boolean allowed = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker()
					.allowDamage(player, source, 50.0f);
			helper.assertFalse(allowed, "combat damage must still be taken over");
			helper.assertTrue(Math.abs(CombatResources.pain(player) - painBefore) < EPS,
					"stun invulnerability must cancel before defence layers");
			helper.assertTrue(Math.abs(CombatResources.shield(player) - shieldBefore) < EPS,
					"stun invulnerability must not spend shield");
			helper.assertTrue(player.getHealth() >= healthBefore - 1.0e-4,
					"stun invulnerability must not reduce health");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void resSmokeCancelsTheTriggeringHitAndGuaranteesDodge(GameTestHelper helper) {
		ServerPlayer player = fixture(helper, "res");
		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		try {
			double painBefore = CombatResources.pain(player);
			DamageSource source = helper.getLevel().damageSources().mobAttack(attacker);
			boolean allowed = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker()
					.allowDamage(player, source, 10.0f);
			helper.assertFalse(allowed, "the triggering hit must still be cancelled to vanilla");
			helper.assertTrue(ResKit.inSmoke(player),
					"Reisen's first hit must deploy smoke through ResKit.smoke");
			helper.assertTrue(Math.abs(CombatResources.pain(player) - painBefore) < EPS,
					"the smoke reaction must cancel before the damage pipeline");

			Vec3 attackerPosition = fromAngle(player, 0.0, 5.0);
			var result = DamagePipeline.resolve(player, DamageKind.MELEE, 10.0, 0.0, attackerPosition);
			helper.assertTrue(result.dodged(), "ResKit.inSmoke must force a 100% dodge");
			helper.assertTrue(result.healthDamage() == 0.0,
					"a smoke dodge must leave no HP damage");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void yukStandingHurtReactionCountersAdjacentAttacker(GameTestHelper helper) {
		ServerPlayer player = fixture(helper, "yuk");
		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		try {
			player.setDeltaMovement(Vec3.ZERO);
			attacker.setNoAi(true);
			attacker.setPos(player.getX() + 1.5, player.getY(), player.getZ());
			YukKit.tick(player);
			float before = attacker.getHealth();
			DamageSource source = helper.getLevel().damageSources().mobAttack(attacker);
			boolean allowed = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker()
					.allowDamage(player, source, 10.0f);
			helper.assertFalse(allowed, "the incoming hit must still be taken over");
			helper.assertTrue(!attacker.isAlive() || attacker.getHealth() < before - 1.0e-4,
					"a standing Yuuka hurt reaction should damage an attacker inside 2m");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	private static ServerPlayer fixture(GameTestHelper helper, String character) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		player.invulnerableTime = 0;
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		player.setDeltaMovement(Vec3.ZERO);
		player.setHealth(player.getMaxHealth());
		Profiles.get(player).active = character;
		var state = Profiles.get(player).current();
		state.stats.clear();
		state.talents.clear();
		var armor = player.getAttribute(Attributes.ARMOR);
		if (armor != null) {
			armor.setBaseValue(0.0);
		}
		CombatState.set(player.getUUID(), true);
		CombatResources.refillFresh(player);
		return player;
	}

	private static Vec3 fromAngle(ServerPlayer player, double degrees, double distance) {
		Vec3 look = player.getLookAngle();
		double yaw = Math.atan2(look.x, look.z) + Math.toRadians(degrees);
		return player.position().add(Math.sin(yaw) * distance, 0.0, Math.cos(yaw) * distance);
	}

	private static int firstOfKind(GameTestHelper helper, String kind) {
		for (int id = 1; id <= 666; id++) {
			var def = GameplayData.items().get(id);
			if (def != null && kind.equals(def.kindEnum())) {
				return id;
			}
		}
		helper.fail("missing catalogue item kind " + kind);
		return 0;
	}

	private static void cleanup(ServerPlayer... players) {
		for (ServerPlayer player : players) {
			var uuid = player.getUUID();
			CombatState.clear(uuid);
			CombatResources.clear(uuid);
			G2Armor.clear(uuid);
			MmjKit.clear(player);
			ResKit.clear(player);
			TenKit.clear(player);
			YukKit.clear(player);
			AyaKit.clear(player);
			NueKit.clear(player);
			Profiles.set(player, new PlayerProfile());
			player.discard();
		}
	}
}
