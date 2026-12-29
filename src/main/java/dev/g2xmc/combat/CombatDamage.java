package dev.g2xmc.combat;

import dev.g2xmc.talent.TalentActions;
import dev.g2xmc.G2xmc;
import dev.g2xmc.skill.KitRuntime;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.MmjKit;
import dev.g2xmc.skill.ResKit;
import dev.g2xmc.skill.TenKit;
import dev.g2xmc.skill.YukKit;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Takes damage over for combat-mode players and wires the downed state.
 *
 * <h2>Why a takeover instead of a modifier</h2>
 * Fabric's {@code ALLOW_DAMAGE} fires before vanilla armour, so it can cancel the
 * hit but cannot rewrite its number. The pipeline therefore runs here, the
 * vanilla hit is cancelled, and the surviving HP damage is re-applied with a
 * {@code g2_*} damage type that is in {@code #minecraft:bypasses_armor} (no
 * double mitigation) and {@code #minecraft:bypasses_cooldown} (every round
 * counts instead of being swallowed by the 10-tick invulnerability window).
 *
 * <p>{@link DamageKind#isOwnDamage} is the recursion guard: the re-applied source
 * returns {@code true} immediately, so the event cannot loop.
 *
 * <p>Only damage that has an attacker is taken over. Fall, fire, drowning and
 * other environmental sources stay on the vanilla path after the channel 29
 * multiplier at ServerPlayer.hurtServer. They never drain the armour plate.
 */
public final class CombatDamage {
	private CombatDamage() {
	}

	public static void init() {
		GunTalents.init();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(CombatDamage::onAllowDamage);
		ServerLivingEntityEvents.ALLOW_DEATH.register(CombatDamage::onAllowDeath);
		UseEntityCallback.EVENT.register(CombatDamage::onUseEntity);
	}

	/** ALLOW_DAMAGE cancels the incoming hit after applying G2 mitigation and
	 * nested damage. A real loss must still count for the attacker's on-hit
	 * effects. A PvP veto, guard or dodge alone must not count. */
	public static boolean hurt(ServerLevel level, LivingEntity target, DamageSource source, float amount) {
		if (!(target instanceof ServerPlayer p) || !CombatState.isActive(p.getUUID())) {
			return target.hurtServer(level, source, amount);
		}
		float hp = p.getHealth();
		float absorption = p.getAbsorptionAmount();
		return p.hurtServer(level, source, amount) || p.getHealth() < hp || p.getAbsorptionAmount() < absorption;
	}

	private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player)) {
			return true;
		}
		if (!CombatState.isActive(player.getUUID())) {
			return true;
		}
		// Our own re-application, or a hit that is already downed/invulnerable.
		if (DamageKind.isOwnDamage(source)) {
			return true;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		boolean hazard = source.getEntity() == null && source.getDirectEntity() == null;
		// Hazards have already been scaled in ServerPlayer.hurtServer.
		if (KitTools.is(player, "mmj") && MmjKit.guarding(player)) {
			MmjKit.guardDamage(player, hazard ? amount : (float) (amount * DamagePipeline.incomingDamageMultiplier(player)));
			return false;
		}
		if (hazard) return true;
		if (KitRuntime.invulnerable(player, source)) {
			return false;
		}
		if (KitTools.is(player, "res") && ResKit.smoke(player)) {
			return false;
		}

		if (amount > 0 && TalentActions.intercept(player, DamageKind.of(source))) return false;
		boolean bypassArmour = source.is(DamageTypeTags.BYPASSES_ARMOR);
		var result = DamagePipeline.resolveFrom(player, source, amount,
				player.getRandom().nextDouble(), bypassArmour);
		if (result.healthDamage() <= 0) {
			return false;
		}
		if (player.isAlive() && result.healthDamage() >= player.getHealth() - 1.0e-6
				&& KitTools.is(player, "ten") && TenKit.onLethal(player)) {
			return false;
		}

		ServerLevel level = (ServerLevel) player.level();
		Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
		DamageSource own = level.damageSources().source(
				DamageKind.of(source).damageType(), attacker, attacker);
		// Zero the vanilla window so the plate-owned damage is not halved by i-frames.
		player.invulnerableTime = 0;
		player.hurtServer(level, own, (float) result.healthDamage());
		if (!Downed.isDowned(player)) TalentActions.checkHealth(player);
		if (KitTools.is(player, "yuk") && player.isAlive() && !Downed.isDowned(player)) {
			YukKit.onHurt(player);
		}
		G2xmc.LOGGER.debug("g2 damage {} kind={} amount={} shield={} armour={} pain={} hp={}",
				player.getName().getString(), DamageKind.of(source), amount,
				result.absorbedByShield(), result.armourConsumed(), result.painAdded(),
				result.healthDamage());
		return false;
	}

	private static boolean onAllowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player)) {
			return true;
		}
		if (!CombatState.isActive(player.getUUID())) {
			return true;
		}
		// Void, /kill and anything else that is meant to be unavoidable must not
		// become a 10-second downed state; those deaths keep their vanilla meaning.
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		Downed.enter(player);
		return false;
	}

	private static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand, Entity entity,
			EntityHitResult hitResult) {
		if (!(player instanceof ServerPlayer reviver) || !(entity instanceof ServerPlayer target)) {
			return InteractionResult.PASS;
		}
		if (!Downed.isDowned(target)) {
			return InteractionResult.PASS;
		}
		if (dev.g2xmc.skill.YukKit.restricted(reviver)) return InteractionResult.FAIL;
		if (!CombatState.isActive(reviver.getUUID()) || !Downed.canHelp(target, reviver)) {
			reviver.sendOverlayMessage(Component.literal("只有战斗态的队友能救起"));
			return InteractionResult.SUCCESS;
		}
		Downed.revive(target, reviver);
		return InteractionResult.SUCCESS;
	}
}
