package dev.g2xmc.combat;

import static dev.g2xmc.talent.TalentActions.rank;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.talent.TalentActions;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Split trigger, impact and kill effects so misses still cost ammunition, but never grant hit bonuses. */
final class GunTalents {
	private GunTalents() {}
	private record Chain(String actor, long until, int kills) {}
	private static final AttachmentType<Chain> CHAIN = AttachmentRegistry.create(G2xmc.id("gun_chain"));
	static void init() {}

	static GunState active(ServerPlayer p) {
		return WeaponSlots.loadout(p).get(WeaponSwap.activeSlot(p));
	}

	static boolean twins(ServerPlayer p) {
		if (rank(p, 98) == 0) return false;
		var rack = WeaponSlots.loadout(p);
		return !rack.get(0).isEmpty() && rack.get(0).model().equals(rack.get(1).model());
	}

	static double magazine(ServerPlayer p, GunState gun) {
		if (p == null || gun == null || gun.isEmpty() || !WeaponLoadout.isMain(WeaponSlots.loadout(p).slotOf(gun.id()))) return 0;
		return rank(p, 89) * .08 + (twins(p) ? .20 : 0);
	}

	static double shared(ServerPlayer p, String model) {
		if (model == null || rank(p, 54) == 0) return 0;
		var unit = dev.g2xmc.entity.FieldCompanion.active(p);
		if (unit != null && !unit.downed() && unit.weapon() != null && model.equals(unit.weapon().model())) {
			var own = WeaponSlots.loadout(p);
			for (int slot = 0; slot < WeaponLoadout.MAIN_COUNT; slot++) {
				if (model.equals(own.get(slot).model()) && !unit.weapon().id().equals(own.get(slot).id()))
					return rank(p, 54) * .075;
			}
		}
		for (var other : p.level().players()) {
			if (!TalentActions.ally(p, other) || Downed.isDowned(other)) continue;
			var rack = WeaponSlots.loadout(other);
			for (int slot = 0; slot < WeaponLoadout.MAIN_COUNT; slot++) {
				if (model.equals(rack.get(slot).model())) return rank(p, 54) * .075;
			}
		}
		return 0;
	}

	private static int grade(ItemStack s) {
		var id = G2Items.catalogueId(s.getItem());
		if (s.isEmpty() || id < 1 || id > 666) return 0;
		return GameplayData.items().get(id).quality();
	}

	static double uniform(ServerPlayer p) {
		int r = rank(p, 113);
		if (r == 0) return 0;
		int rarity = grade(p.getItemBySlot(EquipmentSlot.HEAD));
		if (rarity == 0 || rarity != grade(p.getItemBySlot(EquipmentSlot.CHEST))
				|| rarity != grade(p.getItemBySlot(EquipmentSlot.LEGS))
				|| rarity != grade(p.getItemBySlot(EquipmentSlot.FEET))) return 0;
		for (var stack : GearSlots.get(p).slots()) if (grade(stack) != rarity) return 0;
		return .03 * r;
	}

	static double teamSupport(ServerPlayer p) {
		return rank(p, 84) > 0 && TalentActions.supported(p, 10) ? rank(p, 84) * .03 : 0;
	}

	static double rate(ServerPlayer p) {
		if (p == null) return 0;
		return (twins(p) ? .05 : 0) + (TalentActions.desperate(p) ? .15 : 0) + uniform(p) + teamSupport(p)
				+ (rank(p, 16) > 0 && TalentActions.supported(p, Double.MAX_VALUE) ? .02 * rank(p, 16) : 0);
	}

	static double reload(ServerPlayer p, GunState gun, int capacity) {
		return (p.isShiftKeyDown() ? rank(p, 58) * .10 : 0) + (gun.magazine() > 0 ? rank(p, 29) * .03 : 0)
				+ capacity * .001 * rank(p, 102);
	}

	static double openSky(ServerPlayer p) {
		return rank(p, 18) > 0 && p.level().dimensionType().hasSkyLight() && p.level().canSeeSky(p.blockPosition())
				? .03 * rank(p, 18) : 0;
	}

	static int rounds(ServerPlayer p, int left) {
		return left >= 2 && rank(p, 109) > 0 ? 2 : 1;
	}

	private static boolean complete(GunState gun) {
		if (gun.attachments().isEmpty()) return false;
		for (var part : AttachmentRules.entries()) {
			if (part.weapons().contains(gun.model()) && gun.attachments().get(part.slot()).isEmpty()) return false;
		}
		return true;
	}

	static double shot(ServerPlayer p, GunState gun, int before, int capacity, int rounds) {
		double boost = uniform(p) + TalentActions.vengeance(p);
		if (TalentActions.desperate(p)) boost += .15;
		if (TalentActions.active(p, 90, "valkyrie")) boost += .30;
		if (rank(p, 28) > 0 && p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7) boost += .03 * rank(p, 28);
		if (before > 0 && before * 5 <= capacity) boost += .05 * rank(p, 30);
		var input = p.getLastClientInput();
		if (input.backward() && !input.forward() && !input.left() && !input.right()) boost += .04 * rank(p, 41);
		if (rank(p, 88) > 0 && complete(gun)) boost += .03 * rank(p, 88);
		if (rank(p, 99) > 0 && CombatResources.shield(p) > 0) {
			CombatResources.divertShield(p, gun.definition().mc().damage() * .03 * rounds);
			boost += .12;
		}
		if (rank(p, 52) > 0) boost += .01 * rank(p, 52) * chain(p);
		return (1 + boost) * (rounds == 2 ? 1.60 : 1);
	}

	private static int chain(ServerPlayer p) {
		var chain = p.getAttached(CHAIN);
		return chain != null && chain.until > KitTools.now(p) && Profiles.get(p).active.equals(chain.actor) ? chain.kills : 0;
	}

	static double closeDamage(ServerPlayer p, double distance) {
		if (distance > 3 || rank(p, 40) == 0) return 1;
		var gun = active(p);
		if (gun.isEmpty() || gun.attachments().muzzle().filter(id ->
				AttachmentEffects.isSuppressor(gun.model(), AttachmentSlot.MUZZLE, id)).isPresent()) return 1;
		return 1 + .05 * rank(p, 40);
	}

	static void landed(ServerPlayer p, LivingEntity target, double distance, float damage, AmmoKind ammo) {
		if (target instanceof ServerPlayer) {
			if (!KitTools.canHit(p, target)) return;
		} else if (!(target instanceof Mob) || p.isAlliedTo(target)) return;
		if (rank(p, 97) > 0) TalentActions.blast(p, target.position(), 1, damage * .05, target);
		TalentActions.pointBlank(p, target, distance);
		if (target.isAlive()) {
			double magic = ammo == AmmoKind.DEF || ammo == AmmoKind.NS ? 0 : .03 * rank(p, 112) * damage;
			if (rank(p, 61) > 0 && p.getRandom().nextDouble() < .0777) magic += 777 * KitTools.tune("damageScale", .01);
			if (magic > 0) KitTools.hit(p, target, (float) magic, DamageKind.MAGIC);
		}
		if (target.isDeadOrDying() && rank(p, 52) > 0 && QuickMelee.hostile(target))
			p.setAttached(CHAIN, new Chain(Profiles.get(p).active, KitTools.now(p) + 100, chain(p) + 1));
	}
}
