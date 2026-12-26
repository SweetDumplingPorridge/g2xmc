package dev.g2xmc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.g2xmc.G2xmc;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CombatHands {
	public static final RenderStateDataKey<MotionView.Frame> POSE = RenderStateDataKey.create(() -> "g2xmc:combat_pose");
	private static final Set<String> MODELS = Set.of("light_pistol", "pistol_heavy", "smg", "ar", "shotgun",
			"lmg", "rf", "revolve", "camera");
	private static final Map<String, ItemStack> MODELS_BY_ID = new HashMap<>();

	private CombatHands() {}

	/** Only passed to the vanilla renderer. Never changes player equipment or the inventory. */
	public static ItemStack model(String weapon) {
		if (!MODELS.contains(weapon)) return ItemStack.EMPTY;
		return MODELS_BY_ID.computeIfAbsent(weapon, id -> {
			var stack = new ItemStack(Items.STICK);
			stack.set(DataComponents.ITEM_MODEL, G2xmc.id("view/" + id));
			return stack;
		});
	}

	public static void submit(ItemInHandRenderer renderer, MotionView.Frame frame, LocalPlayer player,
			PoseStack pose, SubmitNodeCollector collector, int light) {
		ItemStack weapon = model(frame.weapon());
		if (weapon.isEmpty() || player.isSpectator()) return;
		if (frame.weapon().equals("revolve")) {
			// Ten carries a pair, backed by a single magazine and a single server action.
			for (int side = -1; side <= 1; side += 2) {
				pose.pushPose();
				pose.translate(side * .174, -.26 - .18 * Math.sin(Math.PI * frame.roll()),
						-.68 + frame.kick() * .075);
				pose.mulPose(Axis.YP.rotationDegrees(side * 6));
				pose.mulPose(Axis.XP.rotationDegrees(5 + frame.kick() * 13 - frame.slide() * 13));
				pose.scale(.62f, .62f, .62f);
				renderer.renderItem(player, weapon, ItemDisplayContext.NONE, pose, collector, light);
				if (!player.isInvisible()) {
					arm(pose, collector, light, player, side > 0, false, 0, true);
				}
				pose.popPose();
			}
			return;
		}
		float kick = frame.kick(), reload = frame.reload();
		float roll = (float) Math.sin(Math.PI * frame.roll());
		boolean camera = "camera".equals(frame.weapon());
		boolean aim = ClientCombat.isAiming();
		// Keep the reticle above the highest sight, including the rifle scope.
		double sight = switch (frame.weapon()) {
			case "rf" -> .31;
			case "ar", "lmg" -> .258;
			case "shotgun", "camera" -> .235;
			case "light_pistol" -> .17;
			default -> .205;
		};
		pose.pushPose();
		pose.translate(aim ? 0 : .27, (aim ? -sight : -.27) - .25 * roll - .06 * frame.slide(),
				-.67 + kick * .078 - reload * .08);
		pose.mulPose(Axis.YP.rotationDegrees((aim ? 0 : 10) + reload * 33));
		pose.mulPose(Axis.ZP.rotationDegrees(-reload * 38 + roll * 52 - frame.slide() * 16));
		pose.mulPose(Axis.XP.rotationDegrees((aim ? 0 : 4) + kick * (camera ? 3 : 11) + reload * 17 - roll * 32));
		pose.scale(.62f, .62f, .62f);
		renderer.renderItem(player, weapon, ItemDisplayContext.NONE, pose, collector, light);
		if (!player.isInvisible()) {
			arm(pose, collector, light, player, true, camera, reload, false);
			arm(pose, collector, light, player, false, camera, reload, false);
		}
		pose.popPose();
	}

	private static void arm(PoseStack pose, SubmitNodeCollector collector, int light, LocalPlayer player,
			boolean right, boolean camera, float reload, boolean paired) {
		var avatar = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
		var skin = player.getSkin().body().texturePath();
		pose.pushPose();
		double side = right ? 1 : -1;
		pose.translate(side * (camera ? .39 : .107), (camera ? -.12 : -.21) - (right ? 0 : reload * .36),
				right || paired ? .19 : (camera ? 0 : -.18) + reload * .32);
		pose.mulPose(Axis.YP.rotationDegrees(paired ? (right ? 22 : -22) : (right ? 22 : -42)));
		pose.mulPose(Axis.XP.rotationDegrees(right || paired ? -58 : -62));
		pose.translate(side * .375, -.66, 0);
		if (right) avatar.renderRightHand(pose, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
		else avatar.renderLeftHand(pose, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
		pose.popPose();
	}
}
