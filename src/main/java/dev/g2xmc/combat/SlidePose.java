package dev.g2xmc.combat;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;

/**
 * Low-posture hitbox and eye height through the vanilla {@link Pose#SWIMMING}
 * profile. The state owns when the pose is wanted; this class only applies it.
 */
public final class SlidePose {
	// LocalPlayer recomputes its pose each tick. Other observers use vanilla entity data.
	public static final AttachmentType<Boolean> LOW = AttachmentRegistry.<Boolean>builder()
			.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(G2xmc.id("sliding"));

	public static void init() {
		// Register the transient attachment before registries freeze.
	}

	private SlidePose() {
	}

	static void enterLowPose(ServerPlayer player) {
		if (player.isRemoved() || !(player.level() instanceof ServerLevel)) {
			return;
		}
		if (!player.hasAttached(LOW)) {
			player.setAttached(LOW, true);
		}
		if (player.getPose() == Pose.SWIMMING) {
			return;
		}
		if (fits(player, Pose.SWIMMING)) {
			player.setPose(Pose.SWIMMING);
			player.refreshDimensions();
		}
	}

	/** Called from the tick hook and the pose mixin to keep low posture applied. */
	public static void enforce(ServerPlayer player) {
		if (!SlideState.holdsLowPose(player)) {
			return;
		}
		enterLowPose(player);
	}

	/** True when the player would fit standing (or crouched when crouching). */
	static boolean canRelease(ServerPlayer player) {
		return fits(player, desiredPose(player));
	}

	static void release(ServerPlayer player) {
		if (player == null || player.removeAttached(LOW) == null) {
			return;
		}
		if (player.isRemoved() || !(player.level() instanceof ServerLevel) || player.isInWater()) {
			return;
		}
		Pose target = desiredPose(player);
		if (player.getPose() != target && fits(player, target)) {
			player.setPose(target);
			player.refreshDimensions();
		}
	}

	private static Pose desiredPose(ServerPlayer player) {
		return player.isShiftKeyDown() ? Pose.CROUCHING : Pose.STANDING;
	}

	private static boolean fits(ServerPlayer player, Pose pose) {
		if (!(player.level() instanceof ServerLevel level)) {
			return true;
		}
		AABB box = player.getDimensions(pose).makeBoundingBox(player.position());
		return level.noCollision(player, box);
	}
}
