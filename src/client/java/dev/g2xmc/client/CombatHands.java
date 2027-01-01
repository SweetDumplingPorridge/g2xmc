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
	public static final RenderStateDataKey<Float> DOWNED = RenderStateDataKey.create(() -> "g2xmc:downed");
	public static final RenderStateDataKey<MotionView.Frame> POSE = RenderStateDataKey.create(() -> "g2xmc:combat_pose");
	private static final Set<String> MODELS = Set.of("light_pistol_open", "light_pistol", "pistol_heavy", "smg", "ar", "shotgun",
			"lmg", "rf", "revolve", "camera", "sword", "trident", "melee", "exosuit", "guard", "shell");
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
		if (player.isSpectator()) return;
		if (frame.vault() < 1) {
			if (player.isInvisible()) return;
			for (int side = -1; side <= 1; side += 2) {
				double t = Math.clamp((frame.vault() - (side < 0 ? .06 : 0)) / (side < 0 ? .61 : .82), 0, 1);
				double extend = Math.sin(Math.PI * Math.sqrt(t));
				double push = Math.sin(Math.PI * t);
				pose.pushPose();
				pose.translate(side * (.17 + .05 * push) - .09 * push,
						-.65 + .54 * extend - .09 * push, -.43 - .39 * extend + .15 * push);
				pose.mulPose(Axis.XP.rotationDegrees((float) (26 * extend - 48 * push)));
				pose.mulPose(Axis.ZP.rotationDegrees((float) (side * 14 * extend)));
				arm(pose, collector, light, player, side > 0, false, 0, true);
				pose.popPose();
			}
			return;
		}
		if (frame.plant()) {
			pose.pushPose();
			pose.translate(0, -.18 + .21 * frame.windup() - .12 * frame.cut(), -.56 - .32 * frame.weight());
			pose.mulPose(Axis.XP.rotationDegrees(30 * frame.windup() - 48 * frame.cut()));
			if (!player.isInvisible()) {
				arm(pose, collector, light, player, true, false, 0, true);
				arm(pose, collector, light, player, false, false, 0, true);
			}
			pose.popPose();
			return;
		}
		if (frame.jab() || frame.elbow()) {
			for (int side = -1; side <= 1; side += 2) {
				boolean lead = side == (frame.elbow() ? 1 : frame.direction());
				float pull = lead ? frame.windup() : 0;
				float hit = lead ? frame.weight() * (1 - .76f * pull) : 0;
				pose.pushPose();
				if (frame.elbow() && lead) {
					pose.translate(.24 + .11 * pull - .55 * frame.cut(), -.34 + .14 * hit, -.61 + .10 * pull - .16 * hit);
					pose.mulPose(Axis.YP.rotationDegrees(8 - 21 * pull + 78 * hit));
					pose.mulPose(Axis.ZP.rotationDegrees(-65 * hit));
					pose.scale(.58f, .58f, .58f);
					renderer.renderItem(player, weapon, ItemDisplayContext.NONE, pose, collector, light);
				} else {
					pose.translate(side * (.17 - .13 * hit), -.14 + .10 * hit, -.52 + .12 * pull - .45 * hit);
					pose.mulPose(Axis.XP.rotationDegrees(-20 + 29 * hit));
					pose.scale(.76f, .76f, .76f);
				}
				if (!player.isInvisible()) arm(pose, collector, light, player, side > 0, false, 0, true);
				pose.popPose();
			}
			return;
		}
		if (frame.cleaving()) {
			float up = frame.overhead();
			pose.pushPose();
			pose.translate(.22, -.38 + up * .82, -.84 + .42 * up);
			pose.mulPose(Axis.XP.rotationDegrees(18 + 130 * up));
			pose.scale(.86f, .86f, .86f);
			renderer.renderItem(player, weapon, ItemDisplayContext.NONE, pose, collector, light);
			if (!player.isInvisible()) arm(pose, collector, light, player, true, false, 0, false);
			pose.popPose();
			return;
		}
		if (frame.guard() || frame.counter()) {
			// A wall can force the skill camera back to first person. Keep the view
			// stable and bring the blade across the shield without rotating the camera.
			float up = frame.guard() ? Math.clamp(frame.age() / 5, 0f, 1f) : 1 - frame.stow();
			pose.pushPose();
			pose.translate(-.04 - .33 * frame.bladeReach(), -.31 - .75 * (1 - up), -.68);
			pose.mulPose(Axis.XP.rotationDegrees(-32 * (1 - up)));
			pose.scale(.86f, .86f, .86f);
			renderer.renderItem(player, model(frame.offhandModel()), ItemDisplayContext.NONE, pose, collector, light);
			if (!player.isInvisible()) arm(pose, collector, light, player, false, true, 0, false);
			pose.popPose();
			if (frame.counter()) {
				float across = frame.counterTurn() / 180 - 1;
				pose.pushPose();
				pose.translate(.28 - .52 * across, -.88 + .64 * frame.bladeReach(), -.55);
				pose.mulPose(Axis.YP.rotationDegrees(72 * across));
				pose.mulPose(Axis.XP.rotationDegrees(19));
				pose.scale(.72f, .72f, .72f);
				renderer.renderItem(player, weapon, ItemDisplayContext.NONE, pose, collector, light);
				if (!player.isInvisible()) arm(pose, collector, light, player, true, false, 0, false);
				pose.popPose();
			}
			return;
		}
		if (weapon.isEmpty()) return;
		if (!frame.strike().isEmpty() && !frame.paired()) {
			swing(renderer, frame, player, weapon, pose, collector, light);
			return;
		}
		if (frame.paired()) {
			// Ten carries a pair, backed by a single magazine and a single server action.
			for (int side = -1; side <= 1; side += 2) {
				pose.pushPose();
				float recoil = side > 0 ? frame.rightKick() : frame.leftKick();
				float lead = frame.kata() && side == frame.direction() ? frame.extension() : 0;
				float trail = frame.kata() && side != frame.direction() ? frame.weight() : 0;
				if (lead > 0) recoil += frame.discharge();
				raise(pose, frame.draw(), side);
				follow(pose, frame.muzzle(), side < 0);
				pose.translate(side * (dev.g2xmc.combat.HandheldAim.offset("revolve") * .6 - .17 * lead + .4 * trail),
						-.26 - .18 * Math.sin(Math.PI * frame.roll()) + .16 * lead - .42 * trail - .21 * frame.windup(),
						-.68 + recoil * .12 - .25 * lead + .25 * trail);
				pose.mulPose(Axis.YP.rotationDegrees(side * (6 - 6 * lead - 52 * frame.windup() + 50 * trail)));
				pose.mulPose(Axis.XP.rotationDegrees(5 + recoil * 22 - frame.slide() * 13));
				pose.mulPose(Axis.ZP.rotationDegrees(side * (-62 * frame.windup() + 18 * lead)));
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
		raise(pose, frame.draw(), 1);
		follow(pose, frame.muzzle(), false);
		pose.translate(dev.g2xmc.combat.HandheldAim.offset(frame.weapon()) * (1 - aim) - rack * .09 - reload * .061, -.27 + (.27 - sight) * aim - .25 * roll - .06 * frame.slide() + rack * .045,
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
			float pull = Math.clamp((frame.reloadProgress() - .80f) / .11f, 0f, 1f);
			float insert = frame.weapon().equals("shotgun") ? reload : 0;
			pose.translate(rack * .09 + .14 * insert, rack * .49 + .24 * insert,
					rack * (.11 + pull * .45) + frame.pump() * .39);
			pose.mulPose(Axis.YP.rotationDegrees(29 * insert));
			if (insert > .1f) {
				pose.pushPose();
				pose.translate(-.31 + .18 * insert, -.60 + .38 * insert, .23 - .25 * insert);
				pose.mulPose(Axis.XP.rotationDegrees(26 * (1 - insert)));
				renderer.renderItem(player, model("shell"), ItemDisplayContext.NONE, pose, collector, light);
				pose.popPose();
			}
			pose.mulPose(Axis.ZP.rotationDegrees(-47 * rack));
			arm(pose, collector, light, player, false, camera, reload, false);
			pose.popPose();
		}
		pose.popPose();
	}

	private static void raise(PoseStack pose, float draw, int side) {
		if (draw <= 0) return;
		pose.translate(side * .12 * draw, -.52 * draw, .19 * draw);
		pose.mulPose(Axis.XP.rotationDegrees(-48 * draw));
		pose.mulPose(Axis.ZP.rotationDegrees(side * -27 * draw));
	}

	private static void swing(ItemInHandRenderer renderer, MotionView.Frame frame, LocalPlayer player,
			ItemStack item, PoseStack pose, SubmitNodeCollector collector, int light) {
		boolean thrust = frame.strike().equals("trident");
		float hit = frame.weight(), across = (2 * frame.cut() - 1) * frame.direction();
		boolean heavy = frame.strike().equals("sword");
		float pitch = frame.combo() == 2 ? 0 : across;
		float prep = frame.windup();
		pose.pushPose();
		float entry = frame.drawBlade();
		pose.translate(.27 * entry, (heavy ? .47 : -.34) * entry, .44 * entry);
		pose.mulPose(Axis.XP.rotationDegrees((heavy ? 104 : -40) * entry));
		pose.translate(.35 * (1 - hit) - across * hit * .45, -.38 + .13 * prep + hit * (.24 - .22 * pitch),
				-.54 + .18 * prep - (thrust ? .48 : .23) * hit);
		pose.mulPose(Axis.ZP.rotationDegrees(-32 * prep * frame.direction()));
		pose.mulPose(Axis.YP.rotationDegrees(across * (thrust ? 83 : 64)));
		pose.mulPose(Axis.XP.rotationDegrees((heavy ? 55 : 26) - 42 * pitch));
		pose.mulPose(Axis.ZP.rotationDegrees(across * (thrust ? -32 : 66)));
		pose.scale(.73f, .73f, .73f);
		renderer.renderItem(player, item, ItemDisplayContext.NONE, pose, collector, light);
		if (!player.isInvisible()) {
			arm(pose, collector, light, player, true, false, 0, false);
			if (heavy || thrust) arm(pose, collector, light, player, false, false, 0, false);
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

	/** The hand pass uses hudFov, even during ADS. Map the world impact into that projection. */
	private static void follow(PoseStack pose, ClientAim.Frame frame, boolean left) {
		if (frame == null || frame.hit() == null) return;
		var renderer = net.minecraft.client.Minecraft.getInstance().gameRenderer;
		var camera = renderer.mainCamera();
		var barrel = left ? frame.left() : frame.right();
		var hit = barrel == frame.next() ? frame.hit().point() : barrel.tip().add(barrel.forward().scale(20));
		var d = hit.subtract(camera.position());
		if (d.lengthSqr() < .01) d = barrel.forward();
		double hand = renderer.gameRenderState().levelRenderState.cameraRenderState.hudFov;
		double scale = Math.tan(Math.toRadians(hand > 0 ? hand : 70)*.5)
				/ Math.tan(Math.toRadians(Math.clamp(camera.getFov(), 1, 175))*.5);
		double x = d.dot(new net.minecraft.world.phys.Vec3(camera.leftVector())) * scale;
		double y = d.dot(new net.minecraft.world.phys.Vec3(camera.upVector())) * scale;
		double z = d.dot(new net.minecraft.world.phys.Vec3(camera.forwardVector()));
		// Once the gun goes off screen keep it out of the near clip plane.
		pose.mulPose(Axis.YP.rotation((float)Math.clamp(Math.atan2(x,z), -1.38, 1.38)));
		pose.mulPose(Axis.XP.rotation((float)Math.clamp(Math.atan2(y, Math.hypot(x,z)), -1.25, 1.25)));
	}
}
