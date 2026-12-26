package dev.g2xmc.mixin.client;

import dev.g2xmc.client.Flashlight;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockLightEngine.class)
abstract class FlashlightEmissionMixin {
	// Fabric has no per-position virtual light source event. Vanilla calls getEmission
	// both when checking a changed node and when restoring nearby sources after removal.
	@Inject(method = "getEmission(JLnet/minecraft/world/level/block/state/BlockState;)I",
			at = @At("HEAD"), cancellable = true)
	private void g2xmc$lamp(long pos, BlockState state, CallbackInfoReturnable<Integer> ci) {
		int light = Flashlight.emission(this, pos);
		if (light > state.getLightEmission() && !state.isSolidRender()) ci.setReturnValue(light);
	}
}
