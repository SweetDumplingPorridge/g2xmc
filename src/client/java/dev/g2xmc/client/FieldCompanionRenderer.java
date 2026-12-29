package dev.g2xmc.client;

import dev.g2xmc.entity.FieldCompanion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

/** A plain vanilla model until the roster has individual appearances. */
final class FieldCompanionRenderer extends HumanoidMobRenderer<FieldCompanion, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
	FieldCompanionRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), .45f);
	}

	@Override public void extractRenderState(FieldCompanion unit, HumanoidRenderState state, float partialTick) {
		super.extractRenderState(unit, state, partialTick);
		state.isVisuallySwimming = unit.getPose() == net.minecraft.world.entity.Pose.SWIMMING;
		if (state.isVisuallySwimming) state.swimAmount = 1;
		String model = unit.heldModel();
		if ("down".equals(model)) {
			state.isCrouching = true;
			return;
		}
		var prop = CombatHands.model(model);
		if (prop.isEmpty()) return;
		itemModelResolver.updateForLiving(state.rightHandItemState, prop,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, unit);
		state.rightHandItemStack = prop;
		state.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
	}

	@Override protected void setupRotations(HumanoidRenderState state, PoseStack pose, float yaw, float scale) {
		super.setupRotations(state, pose, yaw, scale);
		if (state.isVisuallySwimming) {
			pose.translate(0, .30f, .85f);
			pose.mulPose(Axis.XP.rotationDegrees(-90));
		}
	}

	@Override public HumanoidRenderState createRenderState() { return new HumanoidRenderState(); }
	@Override public Identifier getTextureLocation(HumanoidRenderState state) { return DefaultPlayerSkin.getDefaultTexture(); }
}
