package dev.g2xmc.mixin.server;

import dev.g2xmc.block.CommissionSites;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class FieldTargetMixin {
	// Fabric's player break event misses explosions and pistons. Level.setBlock calls this
	// once after a successful change, with both states. Never award a kill here.
	@Inject(method = "updatePOIOnBlockStateChange(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V",
			at = @At("HEAD"))
	private void g2xmc$retireTarget(BlockPos pos, BlockState old, BlockState current, CallbackInfo ci) {
		CommissionSites.removed((ServerLevel) (Object) this, pos, old, current);
	}
}
