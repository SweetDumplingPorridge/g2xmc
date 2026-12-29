package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.RecallRules.Window;
import dev.g2xmc.player.RecallLoss;
import dev.g2xmc.world.camp.CampRecall;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import dev.g2xmc.config.ServerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The downed state: at 0 HP in combat mode the player is not dead yet.
 *
 * <p>A nearby standing teammate resets the timer. On expiry the player goes
 * to the nearest usable camp with one HP. Real death is the fallback.
 *
 * <h2>Why health is set to 1 instead of 0</h2>
 * Vanilla treats {@code health <= 0} as dead and retries the death every tick, so
 * "0 HP but alive" cannot be represented by the health value. The downed flag is
 * the authority; health is pinned to {@link #FLOOR_HEALTH} so vanilla has nothing
 * to kill. Invulnerability then makes the remaining HP cosmetic.
 *
 * <p>The server counts ticks. The synced attachment changes only on transitions.
 * The original location and deadline survive a same-build save and reload.
 */
public final class Downed {
	public static final Identifier SLOW_ID = G2xmc.id("downed/slow");
	/** Default timeout in ticks (10 s); overridden by {@code combat.downed.timeoutTicks}. */
	public static final int TIMEOUT_TICKS = 200;
	/** Health value used while downed; see the class comment. */
	public static final float FLOOR_HEALTH = 1.0f;
	/** Default revive fraction; overridden by {@code combat.downed.reviveHealthFraction}. */
	public static final double REVIVE_HEALTH_FRACTION = 0.20;
	/** Default ally radius in blocks; overridden by {@code combat.downed.allyRadius}. */
	public static final double ALLY_RADIUS = 8.0;
	/** Movement penalty while downed (additive-multiplied total); overridden by config. */
	public static final double SLOW_AMOUNT = -0.85;

	private static final Map<UUID, Timer> DOWNED = new HashMap<>();

	private static final class Timer {
		int elapsed;
		CampRecall search;

		Timer(int elapsed) {
			this.elapsed = elapsed;
		}
	}

	private static final AttachmentType<GlobalPos> ORIGIN = AttachmentRegistry.<GlobalPos>builder()
			.persistent(GlobalPos.CODEC).buildAndRegister(G2xmc.id("downed_origin"));
	/** Transient: only a live rescuer can maintain contact. Two updates per attempt. */
	public static final AttachmentType<Long> RESCUE_START = AttachmentRegistry.<Long>builder()
			.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(G2xmc.id("companion_rescue"));
	public static final AttachmentType<Window> WINDOW = AttachmentRegistry.<Window>builder()
			.persistent(RecordCodecBuilder.create(i -> i.group(
					Codec.LONG.fieldOf("start").forGetter(Window::start),
					Codec.intRange(1, 1200).fieldOf("total").forGetter(Window::total),
					Codec.BOOL.fieldOf("held").forGetter(Window::held),
					Codec.LONG.fieldOf("fallen").forGetter(Window::fallen)).apply(i, Window::new)))
			.syncWith(StreamCodec.composite(ByteBufCodecs.VAR_LONG, Window::start,
					ByteBufCodecs.VAR_INT, Window::total, ByteBufCodecs.BOOL, Window::held,
					ByteBufCodecs.VAR_LONG, Window::fallen, Window::new), AttachmentSyncPredicate.all())
			.buildAndRegister(G2xmc.id("downed_clock"));

	public static void init() {
		// Register both attachments before world load, including the client registry.
	}

	private Downed() {
	}

	public static boolean isDowned(UUID player) {
		return DOWNED.containsKey(player);
	}

	public static boolean isDowned(ServerPlayer player) {
		return isDowned(player.getUUID());
	}

	/** Puts a player into the downed state. Returns false when already downed. */
	public static boolean enter(ServerPlayer player) {
		if (isDowned(player)) {
			return false;
		}
		var companion = dev.g2xmc.entity.FieldCompanion.active(player);
		DOWNED.put(player.getUUID(), new Timer(0));
		if (companion != null) companion.onOwnerDowned();
		player.setAttached(ORIGIN, GlobalPos.of(player.level().dimension(), player.blockPosition()));
		player.setAttached(WINDOW, new Window(player.level().getGameTime(),
				ServerConfig.current().combat().downed().timeoutTicks(), hasNearbyAlly(player)));
		dev.g2xmc.talent.TalentActions.onDowned(player);
		restrict(player);
		return true;
	}

	public static boolean resume(ServerPlayer player) {
		Window window = player.getAttached(WINDOW);
		if (window == null) return false;
		if (!player.isAlive() || player.isSpectator() || !player.hasAttached(ORIGIN)
				|| !WeaponSlots.setCombat(player, true)) {
			unrestrict(player);
			return false;
		}
		DOWNED.put(player.getUUID(), new Timer(window.total() - window.remaining(player.level().getGameTime())));
		restrict(player);
		return true;
	}

	private static void restrict(ServerPlayer player) {
		SlideState.clear(player.getUUID());
		TacticalVault.clear(player.getUUID());
		QuickMelee.clear(player.getUUID());
		SlidePose.enterLowPose(player);
		dev.g2xmc.skill.KitRuntime.clear(player);
		// S3: going down is an immediate cancel, not a condition the next eating
		// tick will notice. A same-tick down -> revive must not let the old request
		// resume and consume/heal once the player stands up again.
		CombatBackpack.close(player);
		ServerConfig.Combat.Downed downed = ServerConfig.current().combat().downed();
		player.setHealth((float) downed.floorHealth());
		player.setInvulnerable(true);
		// Going down drops the sights immediately (plan v5 §4.4: 倒地禁开镜).
		AimState.clear(player);
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(
					SLOW_ID, downed.slowAmount(),
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** Returns true when the end-of-tick rescue decision is due. */
	public static boolean tick(ServerPlayer player) {
		return tick(player, hasNearbyAlly(player));
	}

	public static boolean tick(ServerPlayer player, boolean allyNearby) {
		Timer timer = DOWNED.get(player.getUUID());
		Window clock = player.getAttached(WINDOW);
		if (timer == null || clock == null) return false;
		if (clock.held() != allyNearby) {
			player.setAttached(WINDOW, new Window(player.level().getGameTime(), clock.total(), allyNearby, clock.fallen()));
		}
		if (allyNearby) {
			timer.elapsed = 0;
			timer.search = null;
			return false;
		}
		return ++timer.elapsed >= clock.total();
	}

	/** Called after iterating level players, since a recall may change dimensions. */
	public static void expire(ServerPlayer player) {
		var window = player.getAttached(WINDOW);
		var origin = player.getAttached(ORIGIN);
		if (!player.isAlive() || player.isRemoved() || window == null || origin == null) return;
		Timer timer = DOWNED.get(player.getUUID());
		if (timer == null) return;
		int waiting = timer.elapsed - window.total();
		if (waiting < 0 || waiting % 5 != 0) return;
		ServerLevel source = player.level().getServer().getLevel(origin.dimension());
		if (source == null) {
			kill(player);
			return;
		}
		double rate = RecallLoss.rate(player);
		if (timer.search == null) timer.search = new CampRecall();
		switch (timer.search.travel(player, source, origin.pos(), waiting)) {
			case LOADING -> { return; }
			case UNAVAILABLE -> { kill(player); return; }
			case ARRIVED -> {
				dev.g2xmc.entity.FieldCompanion.recall(player);
				clear(player.getUUID());
				unrestrict(player);
				player.setHealth(1);
				player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
				player.resetFallDistance();
				player.clearFire();
				CombatSession.acceptHealth(player);
				CombatLifecycle.exit(player, CombatLifecycle.Reason.MANUAL);
				int lost = RecallLoss.apply(player, source, origin.pos(), rate);
				String report = "营地召回 · 生命 1" + (lost == 0 ? " · 未损失物品"
						: " · " + lost + " 组物品留在 " + origin.dimension().identifier() + " " + origin.pos().toShortString());
				player.sendSystemMessage(Component.literal(report));
			}
		}
	}

	/** Teams use the vanilla alliance. Without teams nearby survivors cooperate. */
	public static boolean hasNearbyAlly(ServerPlayer player) {
		var unit = dev.g2xmc.entity.FieldCompanion.active(player);
		if (unit != null && unit.rescuing()) return true;
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		double allyRadius = ServerConfig.current().combat().downed().allyRadius();
		double radiusSquared = allyRadius * allyRadius;
		for (ServerPlayer other : level.players()) {
			if (!canHelp(player, other)) continue;
			if (other.distanceToSqr(player) <= radiusSquared) {
				return true;
			}
		}
		return false;
	}

	static boolean canHelp(ServerPlayer player, ServerPlayer other) {
		return other != player && other.isAlive() && !other.isSpectator() && !isDowned(other)
				&& ((player.getTeam() == null && other.getTeam() == null) || player.isAlliedTo(other));
	}

	/**
	 * Revives a downed player.
	 *
	 * @return {@code true} when a revive actually happened
	 */
	public static boolean revive(ServerPlayer player, ServerPlayer reviver) {
		return isDowned(player) && reviveNamed(player, reviver.getName().getString());
	}

	public static boolean reviveByCompanion(ServerPlayer player, dev.g2xmc.entity.FieldCompanion unit) {
		return unit != null && unit.leader() == player && unit.readyToRevive()
				&& reviveNamed(player, dev.g2xmc.character.Characters.of(unit.character()).display());
	}

	private static boolean reviveNamed(ServerPlayer player, String name) {
		if (!isDowned(player)) {
			return false;
		}
		// Another rescuer can win during the last tick of a bandage. Do not let
		// that pending use finish as a second, normal heal after the revival.
		if (EmergencyTreatment.remaining(player) > 0) EmergencyTreatment.cancel(player);
		clear(player.getUUID());
		unrestrict(player);
		ServerConfig.Combat.Downed downed = ServerConfig.current().combat().downed();
		float restored = (float) Math.max(downed.floorHealth(),
				player.getMaxHealth() * downed.reviveHealthFraction());
		player.setHealth(Math.min(player.getMaxHealth(), restored));
		// The revive is a deliberate increase: without this the combat session's
		// per-tick regen rollback would force the player straight back to 1 HP.
		CombatSession.acceptHealth(player);
		player.sendOverlayMessage(Component.literal("被 " + name + " 救起"));
		return true;
	}

	/** Ends the downed state and performs a real death (timeout). */
	public static void kill(ServerPlayer player) {
		clear(player.getUUID());
		unrestrict(player);
		if (player.isAlive() && player.level() instanceof ServerLevel level) {
			// ServerPlayer.die() sends the death packet/drops but does not set health
			// itself. Without this the client showed DeathScreen while the server
			// player stayed alive (issue #45: downed -> combat off).
			player.setHealth(0.0F);
			player.die(level.damageSources().generic());
		}
	}

	/** Drops the state without killing, for respawn and disconnect. */
	public static int clear(UUID player) {
		Timer removed = DOWNED.remove(player);
		return removed == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = DOWNED.size();
		DOWNED.clear();
		return dropped;
	}

	/** Removes the movement penalty and invulnerability; safe to call twice. */
	public static void unrestrict(ServerPlayer player) {
		player.removeAttached(RESCUE_START);
		player.removeAttached(WINDOW);
		player.removeAttached(ORIGIN);
		releasePose(player);
	}

	static void releasePose(ServerPlayer player) {
		SlidePose.release(player);
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(SLOW_ID);
		}
		player.setInvulnerable(false);
	}
}
