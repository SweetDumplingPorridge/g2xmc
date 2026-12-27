package dev.g2xmc.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.g2xmc.G2xmc;
import dev.g2xmc.client.CombatHands;
import dev.g2xmc.client.MotionView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class CombatAvatarMixin {
	private static boolean g2xmc$hidden(ItemStack stack) {
		return !stack.isEmpty() && G2xmc.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
	}

	// Vanilla prepares both held layers here. Keep the snapshot on the render state, never the entity.
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void g2xmc$weapon(Avatar player, AvatarRenderState state, float partial, CallbackInfo ci) {
		// A slot-5 coat has an inventory sprite but no wearable model. Vanilla
		// falls back to rendering that sprite on the forehead. Hide only our
		// worn layers, even outside combat, without touching actual equipment.
		if (g2xmc$hidden(player.getItemBySlot(EquipmentSlot.HEAD))) {
			state.headItem.clear();
			state.headEquipment = ItemStack.EMPTY;
		}
		if (g2xmc$hidden(state.chestEquipment)) state.chestEquipment = ItemStack.EMPTY;
		if (g2xmc$hidden(state.legsEquipment)) state.legsEquipment = ItemStack.EMPTY;
		if (g2xmc$hidden(state.feetEquipment)) state.feetEquipment = ItemStack.EMPTY;
		var rescue = player.getAttached(dev.g2xmc.combat.Downed.WINDOW);
		state.setData(CombatHands.DOWNED, rescue == null ? null :
				(float) (player.level().getGameTime() - rescue.fallen()) + partial);
		if (rescue != null) {
			state.swimAmount = 0;
			state.isVisuallySwimming = false;
			state.isCrouching = false;
		}
		var frame = MotionView.frame(player.getId(), partial);
		state.setData(CombatHands.POSE, frame);
		if (frame == null) return;
		if (rescue == null && frame.vault() < 1) {
			var offset = MotionView.vaultOffset(player, partial);
			state.x += offset.x;
			state.y += offset.y;
			state.z += offset.z;
		}
		state.attackTime = 0;
		state.leftArmPose = state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
		state.leftHandItemState.clear();
		state.rightHandItemState.clear();
		state.leftHandItemStack = CombatHands.model(frame.offhandModel());
		state.rightHandItemStack = CombatHands.model(frame.heldModel());
		Minecraft.getInstance().getItemModelResolver().updateForLiving(state.rightHandItemState,
				state.rightHandItemStack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, player);
		if (!state.leftHandItemStack.isEmpty()) {
			Minecraft.getInstance().getItemModelResolver().updateForLiving(state.leftHandItemState,
					state.leftHandItemStack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, player);
		}
		if (frame.slide() > 0 || frame.roll() < 1 || frame.vault() < 1) {
			state.swimAmount = 0;
			state.isVisuallySwimming = false;
		}
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
	private void g2xmc$body(AvatarRenderState state, PoseStack pose, float yaw, float scale, CallbackInfo ci) {
		Float elapsed = state.getData(CombatHands.DOWNED);
		if (elapsed != null) {
			float drop = Math.clamp(elapsed / 9, 0f, 1f);
			drop = drop * drop * (3 - 2 * drop);
			float brace = (float) Math.sin(Math.PI * drop);
			pose.translate(0, -.49 * drop - .07 * brace, .08 * drop);
			pose.mulPose(Axis.ZP.rotationDegrees(-11 * drop - 12 * brace));
			return;
		}
		var frame = state.getData(CombatHands.POSE);
		if (frame == null) return;
		if (frame.vault() < 1) {
			float phase = frame.vault();
			float lift = (float) Math.sin(phase * Math.PI);
			float turn = (float) Math.sin(Math.PI * Math.min(1, phase / .88));
			// Pivot about the hips: the right palm stays low as the legs sweep left.
			pose.translate(0, .84 - .13 * lift, 0);
			pose.mulPose(Axis.YP.rotationDegrees(68 * turn));
			pose.mulPose(Axis.ZP.rotationDegrees(39 * turn));
			pose.mulPose(Axis.XP.rotationDegrees(-26 * lift));
			pose.translate(0, -.84, 0);
			return;
		}
		if (frame.counter()) {
			pose.translate(0, -.10 * frame.bladeReach(), 0);
			pose.mulPose(Axis.YP.rotationDegrees(frame.counterTurn()));
			return;
		}
		if (frame.kata() && frame.roll() >= 1) {
			float reach = frame.extension();
			pose.translate(0, -.19 * reach, -.36 * reach);
			pose.mulPose(Axis.YP.rotationDegrees(frame.direction() * (78 * frame.windup() - 32 * reach)));
			return;
		}
		if (!frame.strike().isEmpty() && frame.roll() >= 1) {
			float drive = frame.weight() * (frame.jab() ? .45f : frame.cut());
			pose.translate(0, -.14 * drive, -.32 * drive);
			pose.mulPose(Axis.YP.rotationDegrees((frame.cut() - .5f) * frame.direction()
					* frame.weight() * (frame.strike().equals("trident") ? 158 : 98)));
		}
		if (frame.sweep()) {
			pose.mulPose(Axis.YP.rotationDegrees(frame.turn()));
			return;
		}
		if (frame.spinning()) {
			// LivingEntityRenderer already applied 180 - body yaw. Align local Z with the
			// accepted horizontal dash vector, even if the player turns to look sideways.
			pose.translate(0, .92, 0);
			pose.mulPose(Axis.YP.rotationDegrees(yaw - frame.dashYaw()));
			pose.mulPose(Axis.ZP.rotationDegrees(frame.spin()));
			pose.translate(0, -.92, 0);
			return;
		}
		if (frame.intro() < 1) {
			float lift = (float) Math.sin(frame.intro() * Math.PI);
			pose.translate(0, .24 * lift, 0);
			pose.mulPose(Axis.YP.rotationDegrees(-32 * lift));
		}
		float roll = frame.escape() ? frame.castPhase() : frame.roll();
		if (roll < 1) {
			pose.translate(0, .87 - .16 * Math.sin(roll * Math.PI), 0);
			pose.mulPose(Axis.XP.rotationDegrees((frame.escape() ? 360 : -360) * roll));
			pose.translate(0, -.87, 0);
		}
		pose.translate(0, -.59 * frame.slide(), 0);
	}
}
