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
	private static final Set<String> MODELS = Set.of("light_pistol_open", "light_pistol", "pistol_heavy", "smg", "ar", "shotgun",
			"lmg", "rf", "revolve", "camera", "sword", "trident", "melee", "exosuit");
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
		ItemStack weapon = model(frame.heldModel());
		if (weapon.isEmpty() || player.isSpectator()) return;
		if (!frame.strike().isEmpty() && !frame.paired()) {
			swing(renderer, frame, player, weapon, pose, collector, light);
			return;
		}
		if (frame.paired()) {
			// Ten carries a pair, backed by a single magazine and a single server action.
			for (int side = -1; side <= 1; side += 2) {
				pose.pushPose();
				float recoil = side > 0 ? frame.rightKick() : frame.leftKick();
				float strike = (float) Math.sin(Math.PI * Math.clamp(frame.swing() * 1.65 + (side > 0 ? 0 : -.65), 0, 1));
				pose.translate(side * (.174 - .21 * strike), -.26 - .18 * Math.sin(Math.PI * frame.roll()) + .17 * strike,
						-.68 + recoil * .12 - .32 * strike);
				pose.mulPose(Axis.YP.rotationDegrees(side * (6 + strike * 66)));
				pose.mulPose(Axis.XP.rotationDegrees(5 + recoil * 22 - frame.slide() * 13));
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
		float aim = frame.aim(), rack = frame.rack();
		// Keep the reticle above the highest sight, including the rifle scope.
		double sight = switch (frame.weapon()) {
			case "rf" -> .31;
			case "ar", "lmg" -> .258;
			case "shotgun", "camera" -> .235;
			case "light_pistol", "light_pistol_open" -> .17;
			default -> .205;
		};
		pose.pushPose();
		boolean compact = frame.weapon().equals("light_pistol") || frame.weapon().equals("light_pistol_open") || camera;
		pose.translate((compact ? .15 : .24) * (1 - aim) - rack * .09 - reload * .061, -.27 + (.27 - sight) * aim - .25 * roll - .06 * frame.slide() + rack * .045,
				-.67 + aim * .03 + kick * .09 - reload * .08 + rack * .12);
		pose.mulPose(Axis.YP.rotationDegrees((compact ? 6 : 10) * (1 - aim) + reload * 33 + rack * 17));
		pose.mulPose(Axis.ZP.rotationDegrees(-reload * 38 + roll * 52 - frame.slide() * 16));
		pose.mulPose(Axis.XP.rotationDegrees(4 * (1 - aim) + rack * 9 + kick * (camera ? 3 : 11) + reload * 17 - roll * 32));
		float size = compact ? .51f + .11f * aim : .62f;
		pose.scale(size, size, size);
		renderer.renderItem(player, weapon, ItemDisplayContext.NONE, pose, collector, light);
		if (!player.isInvisible()) {
			arm(pose, collector, light, player, true, camera, reload, false);
			pose.pushPose();
			pose.translate(0, rack * .25, rack * .32);
			arm(pose, collector, light, player, false, camera, reload, false);
			pose.popPose();
		}
		pose.popPose();
	}

	private static void swing(ItemInHandRenderer renderer, MotionView.Frame frame, LocalPlayer player,
			ItemStack item, PoseStack pose, SubmitNodeCollector collector, int light) {
		boolean thrust = frame.strike().equals("trident");
		float p = frame.swing();
		float impact = (float) Math.sin(p * Math.PI);
		float arc = (float) Math.sin(Math.PI * Math.clamp((p - .14f) / .86f, 0f, 1f));
		pose.pushPose();
		pose.translate(.33 - (thrust ? .27 : .62) * arc, -.32 + impact * .16,
				-.58 - (thrust ? .61 : .14) * arc + Math.max(0, .2 - p) * .6);
		pose.mulPose(Axis.YP.rotationDegrees(thrust ? 3 : -42 + 100 * arc));
		pose.mulPose(Axis.XP.rotationDegrees(thrust ? 7 : 52 - 37 * arc));
		pose.mulPose(Axis.ZP.rotationDegrees(thrust ? 0 : -54 + 109 * arc));
		pose.scale(.73f, .73f, .73f);
		renderer.renderItem(player, item, ItemDisplayContext.NONE, pose, collector, light);
		if (!player.isInvisible()) arm(pose, collector, light, player, true, false, 0, false);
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
