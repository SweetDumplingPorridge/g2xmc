package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.G2Armor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Fabric ALLOW_DAMAGE cannot replace the amount. Apply raw 29 to the server
 * player's input once so environmental hits retain their source and all
 * vanilla shields, resistances and invulnerability checks. Entity attacks
 * continue through CombatDamage. Both integrated and dedicated servers run it.
 */
@Mixin(ServerPlayer.class)
public abstract class EnvironmentDamageMixin {
	@ModifyVariable(method = "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float g2xmc$scaleHazard(float amount, ServerLevel level, DamageSource source, float original) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		if (source.getEntity() != null || source.getDirectEntity() != null
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || DamageKind.isOwnDamage(source)
				|| !CombatState.isActive(player.getUUID())) {
			return amount;
		}
		return (float) (amount * G2Armor.environmentalMultiplier(player));
	}
}
