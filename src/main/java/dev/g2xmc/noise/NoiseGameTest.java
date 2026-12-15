package dev.g2xmc.noise;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.DangerZones;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.WeaponActions;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphCreeper;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.hearing.AlertState;
import dev.g2xmc.hearing.HearingController;
import dev.g2xmc.hearing.HearingState;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.NecromorphSpawner;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * S5 in a real world: a real shot, a real reload and a real explosion each emit
 * exactly one {@link NoiseEvent}, a real suppressor only changes the shot, and an
 * explosion retargets the real necromorph set to the player nearest to the mob.
 *
 * <p>The counting model is the point of the pluggable seam: it is installed
 * through {@link NoiseBus#setModel}, delegates the arithmetic to the shipped
 * model, and counts how many times the bus resolved a radius. "Exactly one event
 * per action" is therefore an observation of the bus, not a restatement of a
 * constant.
 *
 * <p>The last two tests are the D95 follow-up: "a noise was emitted" is not "a
 * body responds to it". They assert the target the retarget loop actually wrote,
 * on a necromorph produced by the shipping spawn path, with a plain zombie as the
 * control and a downed player on the exclusion side.
 *
 * <p>What these tests cannot show: what a player hears, whether the mob then
 * <em>walks</em> to that target (pathfinding, line of sight and the live AI loop
 * are untouched here — asserting a target is not asserting a chase), and any
 * client rendering. See DECISIONS D94 and D95.
 */
public final class NoiseGameTest {
	private static final String GUN = "light_pistol";
	/**
	 * Height the fixture parks foreign mock players at.
	 *
	 * <p>Vertical, so the parked player keeps its block position and no chunk is
	 * loaded on its behalf; the 250-block gap puts it far outside every radius the
	 * bus uses (the largest is 128).
	 */
	private static final double PARKED_Y = 250.0;

	/**
	 * Counts resolved radii so "one action, one event" is assertable.
	 *
	 * <p>{@link NoiseBus#emit} resolves each event once, so the count doubles as the
	 * emission count. All arithmetic is delegated to the shipped model, so the
	 * numbers the other assertions see are the production numbers.
	 */
	private static final class CountingModel implements NoiseModel {
		private final NoiseModel delegate = WeightedNoiseModel.DEFAULT;
		private int emissions;

		@Override
		public double loudness(NoiseEvent event) {
			return delegate.loudness(event);
		}

		@Override
		public double radius(NoiseEvent event) {
			emissions++;
			return delegate.radius(event);
		}
	}

	/** A fresh bus with a counting model installed. */
	private static CountingModel instrument() {
		NoiseBus.clear();
		CountingModel counting = new CountingModel();
		NoiseBus.setModel(counting);
		return counting;
	}

	private static ItemStack gun(WeaponAttachments attachments, int magazine) {
		ItemStack stack = new ItemStack(G2Items.LIGHT_PISTOL);
		stack.set(G2Components.MAGAZINE, magazine);
		if (!attachments.isEmpty()) {
			stack.set(G2Components.ATTACHMENTS, attachments);
		}
		return stack;
	}

	private static WeaponAttachments suppressed() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
	}

	/**
	 * A real shot emits exactly one FIRE event carrying the weapon's own loudness,
	 * the player as its source and the level as its dimension — and, with no
	 * attachment, exactly the radius the placeholder model produced.
	 */
	@GameTest(maxTicks = 60)
	public void aRealShotEmitsOneFireEvent(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponDefinition definition = GameplayData.weapon(GUN);
		WeaponDefinition.Mc mc = definition.mc();

		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, gun(WeaponAttachments.EMPTY,
				mc.magazine()), definition, true), "a loaded gun must fire");
		helper.assertTrue(counting.emissions == 1,
				"one shot must emit exactly one noise event, emitted " + counting.emissions);

		NoiseSnapshot shot = NoiseBus.last().orElseThrow();
		helper.assertTrue(shot.kind() == NoiseKind.FIRE,
				"a shot must emit FIRE, emitted " + shot.kind());
		helper.assertTrue(shot.event().baseLoudness() == mc.noise(),
				"the event must carry the weapon's own loudness " + mc.noise() + ", carried "
						+ shot.event().baseLoudness());
		helper.assertTrue(shot.event().multiplier() == 1.0,
				"an unattached shot must carry exactly 1.0 as its factor, carried "
						+ shot.event().multiplier());
		helper.assertTrue(shot.event().source().equals(Optional.of(player.getUUID())),
				"the shooter must be the source, was " + shot.event().source());
		helper.assertTrue(shot.event().dimension().equals(helper.getLevel().dimension().identifier()),
				"the event must name the level it happened in, was " + shot.event().dimension());
		helper.assertTrue(shot.event().position().equals(player.position()),
				"the event must be at the shooter, was " + shot.event().position() + " vs "
						+ player.position());
		// The pre-S5 placeholder radius for a bare light pistol, unchanged.
		helper.assertTrue(shot.radius() == mc.noise() * 1.4 * 8.0,
				"the no-attachment radius must be the placeholder's " + (mc.noise() * 1.4 * 8.0)
						+ ", was " + shot.radius());
		helper.assertTrue(shot.loudness() == mc.noise(),
				"the resolved loudness must equal the base when the factor is 1.0, was "
						+ shot.loudness());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * The suppressor is a field of the same event, not a different code path: the
	 * base loudness stays the weapon's, the factor is the attachment's, and only the
	 * resolved radius moves.
	 */
	@GameTest(maxTicks = 60)
	public void theSuppressorLowersOnlyTheShotEvent(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponDefinition definition = GameplayData.weapon(GUN);
		WeaponDefinition.Mc mc = definition.mc();

		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, gun(suppressed(), mc.magazine()),
				definition, true), "a suppressed gun must fire");
		helper.assertTrue(counting.emissions == 1,
				"a suppressed shot must emit exactly one event, emitted " + counting.emissions);

		NoiseSnapshot shot = NoiseBus.last().orElseThrow();
		helper.assertTrue(shot.event().baseLoudness() == mc.noise(),
				"the suppressor must not rewrite the weapon's loudness, carried "
						+ shot.event().baseLoudness());
		helper.assertTrue(shot.event().multiplier() == Attachments.SUPPRESSOR.noiseMultiplier(),
				"the event must carry the suppressor's factor "
						+ Attachments.SUPPRESSOR.noiseMultiplier() + ", carried "
						+ shot.event().multiplier());
		helper.assertTrue(shot.loudness() < mc.noise(),
				"the resolved loudness must be lower than the weapon's, was " + shot.loudness());
		helper.assertTrue(shot.radius() < mc.noise() * 1.4 * 8.0,
				"the suppressed radius must be below the bare " + (mc.noise() * 1.4 * 8.0)
						+ ", was " + shot.radius());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * A real reload emits exactly one RELOAD event — and a suppressor does not
	 * change it, because D94 keeps reload noise out of the muzzle's scope. Both
	 * halves are asserted so the DEFERRED decision is a behaviour, not prose.
	 */
	@GameTest(maxTicks = 60)
	public void aRealReloadEmitsOneUnsuppressedEvent(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponDefinition definition = GameplayData.weapon(GUN);
		WeaponDefinition.Mc mc = definition.mc();

		ItemStack bare = gun(WeaponAttachments.EMPTY, mc.magazine() - 1);
		dev.g2xmc.combat.WeaponReserve.set(bare, 9);
		helper.assertTrue(WeaponActions.reload(helper.getLevel(), player, bare, definition),
				"a partly empty gun must reload");
		helper.assertTrue(counting.emissions == 1,
				"one reload must emit exactly one noise event, emitted " + counting.emissions);

		NoiseSnapshot reload = NoiseBus.last().orElseThrow();
		helper.assertTrue(reload.kind() == NoiseKind.RELOAD,
				"a reload must emit RELOAD, emitted " + reload.kind());
		helper.assertTrue(reload.event().source().equals(Optional.of(player.getUUID())),
				"the reloading player must be the source, was " + reload.event().source());
		helper.assertTrue(reload.radius() == 2.4,
				"the reload radius must stay the placeholder's 2.4, was " + reload.radius());
		double bareRadius = reload.radius();

		ItemStack suppressedGun = gun(suppressed(), mc.magazine() - 1);
		dev.g2xmc.combat.WeaponReserve.set(suppressedGun, 9);
		helper.assertTrue(WeaponActions.reload(helper.getLevel(), player, suppressedGun, definition),
				"a suppressed gun must still reload");
		NoiseSnapshot suppressedReload = NoiseBus.last().orElseThrow();
		helper.assertTrue(suppressedReload.event().multiplier() == 1.0,
				"a suppressor must not silence the magazine (D94), carried "
						+ suppressedReload.event().multiplier());
		helper.assertTrue(suppressedReload.radius() == bareRadius,
				"the suppressed and bare reload must resolve the same radius: " + bareRadius
						+ " vs " + suppressedReload.radius());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * A real explosion emits exactly one EXPLOSION event, attributed to the entity
	 * that caused it.
	 *
	 * <p>Driven through the danger-zone slam because it is deterministic: the
	 * telegraph is a tick counter (a GameTest level freezes {@code gameTime}), so
	 * the test can prove no event exists one tick before the strike and exactly one
	 * after it.
	 */
	@GameTest(maxTicks = 120)
	public void aRealExplosionEmitsOneExplosionEvent(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerLevel level = helper.getLevel();
		DangerZones.clear(level);
		var caster = helper.spawn(G2Entities.NECROMORPH, 10, 2, 10);
		Vec3 center = caster.position();

		DangerZones.announce(level, caster, center, DangerZones.DEFAULT_RADIUS);
		for (int i = 0; i < DangerZones.TELEGRAPH_TICKS - 1; i++) {
			DangerZones.tick(level);
		}
		helper.assertTrue(counting.emissions == 0,
				"the slam must not emit noise before it resolves, emitted " + counting.emissions);
		helper.assertTrue(NoiseBus.last().isEmpty(),
				"an unresolved telegraph must not leave a noise record");

		DangerZones.tick(level);
		helper.assertTrue(counting.emissions == 1,
				"one strike must emit exactly one noise event, emitted " + counting.emissions);
		NoiseSnapshot strike = NoiseBus.last().orElseThrow();
		helper.assertTrue(strike.kind() == NoiseKind.EXPLOSION,
				"a slam must emit EXPLOSION, emitted " + strike.kind());
		helper.assertTrue(strike.event().baseLoudness() == NoiseEvent.EXPLOSION_BASE_LOUDNESS,
				"the explosion must carry its authored loudness, carried "
						+ strike.event().baseLoudness());
		helper.assertTrue(strike.event().source().equals(Optional.of(caster.getUUID())),
				"the caster must be the source, was " + strike.event().source());
		helper.assertTrue(strike.event().position().equals(center),
				"the explosion must be at the zone centre, was " + strike.event().position());
		helper.assertTrue(strike.radius() == 20.0,
				"an explosion must resolve to the authored 20-block radius, was " + strike.radius());
		DangerZones.clear(level);
		NoiseBus.clear();
		helper.succeed();
	}

	/** A bomber's own detonation goes through the same entry, with the bomber as source. */
	@GameTest(maxTicks = 80)
	public void aBomberDetonationEmitsOneExplosionEvent(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();

		Mob bomber = NecromorphSpawner.spawnBody(level, player.blockPosition().offset(0, 0, 6),
				G2Entities.NECROMORPH, Variant.BOMBER, false, false);
		helper.assertTrue(bomber != null, "precondition: the bomber spawned");
		helper.assertTrue(NoiseBus.last().isEmpty(), "precondition: spawning is not a noise");

		bomber.hurtServer(level, level.damageSources().generic(), 1000.0f);
		helper.assertTrue(counting.emissions == 1,
				"one detonation must emit exactly one noise event, emitted " + counting.emissions);
		NoiseSnapshot blast = NoiseBus.last().orElseThrow();
		helper.assertTrue(blast.kind() == NoiseKind.EXPLOSION,
				"a bomber must emit EXPLOSION, emitted " + blast.kind());
		helper.assertTrue(blast.event().source().equals(Optional.of(bomber.getUUID())),
				"the bomber must be the source, was " + blast.event().source());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * The read-only snapshot the consumers use cannot be forged by a later reader:
	 * clearing the record is the only way to lose it, and {@code ServerState.reset}
	 * is the caller that does so (the wiring itself is pinned in
	 * {@code SliceGameTest.theServerResetDropsTheNoiseRecord}).
	 */
	@GameTest(maxTicks = 40)
	public void theSnapshotOutlivesTheActionUntilTheReset(GameTestHelper helper) {
		instrument();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponDefinition.Mc mc = GameplayData.weapon(GUN).mc();
		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, gun(WeaponAttachments.EMPTY,
				mc.magazine()), GameplayData.weapon(GUN), true), "the fixture must fire");
		NoiseSnapshot afterShot = NoiseBus.last().orElseThrow();

		helper.assertTrue(WeaponActions.reload(helper.getLevel(), player,
				gun(WeaponAttachments.EMPTY, mc.magazine() - 1), GameplayData.weapon(GUN)),
				"the fixture must reload");
		helper.assertTrue(afterShot.kind() == NoiseKind.FIRE,
				"the earlier snapshot must not be rewritten by a later emission, was "
						+ afterShot.kind());
		helper.assertTrue(NoiseBus.last().orElseThrow().kind() == NoiseKind.RELOAD,
				"the bus must report the latest emission");
		NoiseBus.clear();
		helper.assertTrue(NoiseBus.last().isEmpty(), "clear() must drop the record");
		helper.succeed();
	}

	/**
	 * S6-2 (D101) update of the old D95 retarget test: a noise no longer chooses a
	 * player. The hearing box and {@link NecromorphMob} set are unchanged, but the
	 * response is to investigate the <b>blast position</b>, not to lock onto the
	 * player nearest the mob.
	 *
	 * <p>Both players sit inside the {@code 40 x 20 x 40} box and inside the mob's
	 * 20-block radius, in opposite orders (one nearest the blast, one nearest the
	 * mob). Neither ordering may produce a target now: the state must be
	 * {@code SEARCHING} with the blast as the investigation point and the mob's
	 * target must stay {@code null}, while the plain zombie control is untouched.
	 * The old "nearest to the mob" assertion is replaced by this stronger one per
	 * the owner's S6-2 ruling; the box/radius/bystander assertions are kept.
	 */
	@GameTest(maxTicks = 60)
	public void anExplosionMakesTheNecromorphInvestigateTheBlastWithoutGrantingATarget(
			GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");
		helper.assertTrue(necromorph instanceof NecromorphMob
						&& necromorph.entityTags().contains(Necromorphs.TAG),
				"precondition: a spawned necromorph must be a NecromorphMob carrying "
						+ Necromorphs.TAG + ", tags were " + necromorph.entityTags());

		Vec3 blast = necromorph.position().subtract(6.0, 0.0, 0.0);
		ServerPlayer nearBlast = survivalPlayer(helper);
		ServerPlayer nearMob = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, nearBlast, nearMob);
			nearBlast.setPos(blast.x, blast.y, blast.z);
			nearMob.setPos(blast.x + 10.0, blast.y, blast.z);
			helper.assertTrue(nearMob.distanceToSqr(necromorph) < nearBlast.distanceToSqr(necromorph),
					"precondition: the second player must be the one nearest to the mob ("
							+ nearMob.distanceToSqr(necromorph) + " vs "
							+ nearBlast.distanceToSqr(necromorph) + ")");
			helper.assertTrue(nearBlast.distanceToSqr(blast) < nearMob.distanceToSqr(blast),
					"precondition: the first player must be the one nearest to the blast ("
							+ nearBlast.distanceToSqr(blast) + " vs "
							+ nearMob.distanceToSqr(blast) + ")");
			// Without this the test would silently prove nothing: a creative fixture
			// player is dropped by Mob.setTarget before the target is stored.
			helper.assertTrue(necromorph.canAttack(nearMob),
					"precondition: the fixture player must be attackable, mode is "
							+ nearMob.gameMode());

			// The control: a vanilla zombie in the same box, with no AI of its own so its
			// target can only move if the noise moves it.
			Mob bystander = helper.spawn(EntityTypes.ZOMBIE, 6, 2, 6);
			bystander.setNoAi(true);
			LivingEntity bystanderBefore = bystander.getTargetUnchecked();
			helper.assertTrue(bystanderBefore == null,
					"precondition: the zombie control must start with no target, was "
							+ bystanderBefore);
			helper.assertTrue(necromorph.getTargetUnchecked() == null,
					"precondition: the busy necromorph must start with no target");

			NoiseBus.emit(level, blast, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);
			helper.assertTrue(NoiseBus.lastRadius() == 20.0,
					"the explosion must still resolve to the shipped 20-block radius, was "
							+ NoiseBus.lastRadius());

			HearingState state = HearingController.state(necromorph);
			helper.assertTrue(state != null && state.state() == AlertState.SEARCHING,
					"the explosion loudness must move the body to SEARCHING, was "
							+ (state == null ? "no state" : state.state()));
			helper.assertTrue(state != null && blast.equals(state.investigatePoint()),
					"the investigation point must be the blast position, was "
							+ (state == null ? "no state" : state.investigatePoint()));
			LivingEntity target = necromorph.getTargetUnchecked();
			helper.assertTrue(target == null,
					"a sound must not grant a target (not the player nearest the blast, not the "
							+ "one nearest the mob), targeted " + target);
			helper.assertTrue(bystander.getTargetUnchecked() == bystanderBefore,
					"a plain zombie is not a necromorph, its target must not move, was "
							+ bystander.getTargetUnchecked());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			dropPlayers(nearBlast, nearMob);
		}
	}

	/**
	 * S6-2 (D101) update of the D83 noise-target test: a sound never chooses any
	 * player as a target, downed or standing. The downed flag is still set up so
	 * the fixture proves the new rule holds even when a downed player is nearer,
	 * and the body must still enter {@code SEARCHING} at the blast position.
	 */
	@GameTest(maxTicks = 60)
	public void aNoiseNeverTargetsADownedPlayerOrAnyPlayer(GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		ServerPlayer downed = survivalPlayer(helper);
		ServerPlayer standing = survivalPlayer(helper);
		parkForeignPlayers(level, downed, standing);
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");

		Vec3 blast = necromorph.position().subtract(6.0, 0.0, 0.0);
		try {
			downed.setPos(blast.x + 8.0, blast.y, blast.z);
			standing.setPos(blast.x + 14.0, blast.y, blast.z);
			helper.assertTrue(downed.distanceToSqr(necromorph) <= 20.0 * 20.0
							&& standing.distanceToSqr(necromorph) <= 20.0 * 20.0,
					"precondition: both players must be inside the explosion radius, "
							+ Math.sqrt(downed.distanceToSqr(necromorph)) + " and "
							+ Math.sqrt(standing.distanceToSqr(necromorph)) + " blocks away");
			helper.assertTrue(downed.distanceToSqr(necromorph) < standing.distanceToSqr(necromorph),
					"precondition: the downed player must be the nearer one, otherwise the "
							+ "filter is never exercised");
			// The control that makes the assertion below mean something: both players are
			// valid targets while standing, so the downed flag is what excludes one.
			helper.assertTrue(necromorph.canAttack(downed) && necromorph.canAttack(standing),
					"precondition: while standing, both fixture players must be attackable");
			Downed.enter(downed);
			helper.assertTrue(Downed.isDowned(downed), "precondition: the player must be downed");
			helper.assertTrue(!Necromorphs.canAttack(downed),
					"precondition: the project's attack predicate must refuse a downed player");
			helper.assertTrue(necromorph.getTargetUnchecked() == null,
					"precondition: the necromorph must start with no target");

			NoiseBus.emit(level, blast, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);

			LivingEntity target = necromorph.getTargetUnchecked();
			helper.assertTrue(target != downed,
					"a downed player must not be the chosen noise target");
			helper.assertTrue(target == null,
					"a noise must not choose a target at all now (S6-2), targeted " + target);
			HearingState state = HearingController.state(necromorph);
			helper.assertTrue(state != null && state.state() == AlertState.SEARCHING,
					"the explosion must move the body to SEARCHING, was "
							+ (state == null ? "no state" : state.state()));
			helper.assertTrue(state != null && blast.equals(state.investigatePoint()),
					"the investigation point must be the blast position, was "
							+ (state == null ? "no state" : state.investigatePoint()));
			NoiseBus.clear();
			helper.succeed();
		} finally {
			// The downed flag lives in a static table keyed by UUID, so it has to be
			// undone even when an assertion above already failed.
			Downed.clear(downed.getUUID());
			Downed.unrestrict(downed);
			dropPlayers(downed, standing);
		}
	}

	/**
	 * A real {@link NecromorphCreeper} fuse detonation emits exactly one EXPLOSION
	 * event, attributed to that creeper, at that creeper (S5-2, D96).
	 *
	 * <p>Why this fixture and not the bomb: S5-1 wired the {@code NecromorphEntity}
	 * BOMBER death and the danger-zone slam. A converted creeper is neither — it is a
	 * {@link Creeper}, so it detonates through vanilla's private
	 * {@code explodeCreeper()} and never through {@code die()}. The body therefore
	 * comes from the shipping spawn path with the same type
	 * {@code NecromorphVariants.typeFor(CREEPER)} would pick, and the fuse is driven
	 * the way flint and steel drives it: {@code ignite()} sets the synched ignited
	 * flag and {@code Creeper#tick} advances {@code swell} one step per tick until
	 * {@code maxSwell}, then detonates.
	 *
	 * <p>The tick loop stops when the entity reports it has claimed its noise, so the
	 * position captured on the iteration that detonates is the position the event
	 * must carry. Asserting the position against the entity's <em>current</em>
	 * position after the loop would not: {@code Creeper#tick} keeps going after
	 * {@code explodeCreeper} returns.
	 */
	@GameTest(maxTicks = 120)
	public void aNecromorphCreeperFuseEmitsOneExplosionEvent(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerLevel level = helper.getLevel();
		Mob spawned = NecromorphSpawner.spawnBody(level, helper.absolutePos(new BlockPos(6, 2, 6)),
				G2Entities.NECROMORPH_CREEPER, Variant.BOMBER, false, false);
		helper.assertTrue(spawned instanceof NecromorphCreeper,
				"precondition: the shipped spawn path must produce a NecromorphCreeper, got " + spawned);
		NecromorphCreeper creeper = (NecromorphCreeper) spawned;
		helper.assertTrue(!creeper.fuseNoiseEmitted(),
				"precondition: a spawned creeper must not have claimed a noise yet");
		helper.assertTrue(NoiseBus.last().isEmpty(), "precondition: spawning a body is not a noise");
		helper.assertTrue(NoiseBus.history().isEmpty(), "precondition: the spawn left no history");
		helper.assertTrue(counting.emissions == 0,
				"precondition: nothing was emitted before the fuse, emitted " + counting.emissions);

		creeper.ignite();
		Vec3 positionAtDetonation = null;
		for (int i = 0; i < 60 && !creeper.fuseNoiseEmitted(); i++) {
			// Captured before the tick: Creeper#tick reaches explodeCreeper before it
			// moves the entity, so this is the position the event must report.
			positionAtDetonation = creeper.position();
			creeper.tick();
		}
		helper.assertTrue(creeper.fuseNoiseEmitted(),
				"an ignited necromorph creeper must reach its fuse threshold within 60 ticks");
		helper.assertTrue(counting.emissions == 1,
				"one fuse detonation must emit exactly one noise event, emitted "
						+ counting.emissions);

		NoiseSnapshot blast = NoiseBus.last().orElseThrow();
		helper.assertTrue(blast.kind() == NoiseKind.EXPLOSION,
				"a creeper fuse must emit EXPLOSION, emitted " + blast.kind());
		helper.assertTrue(blast.event().baseLoudness() == NoiseEvent.EXPLOSION_BASE_LOUDNESS,
				"the fuse must carry the shared explosion loudness "
						+ NoiseEvent.EXPLOSION_BASE_LOUDNESS + ", carried "
						+ blast.event().baseLoudness());
		helper.assertTrue(blast.event().multiplier() == NoiseEvent.MAX_MULTIPLIER,
				"no attachment applies to a fuse, carried " + blast.event().multiplier());
		helper.assertTrue(blast.event().source().equals(Optional.of(creeper.getUUID())),
				"the detonating creeper must be the source, was " + blast.event().source());
		helper.assertTrue(blast.event().position().equals(positionAtDetonation),
				"the event must be at the creeper, was " + blast.event().position() + " vs "
						+ positionAtDetonation);
		helper.assertTrue(blast.event().dimension().equals(level.dimension().identifier()),
				"the event must name the level it happened in, was " + blast.event().dimension());
		helper.assertTrue(blast.radius() == 20.0,
				"a fuse explosion must resolve to the shared 20-block radius, was "
						+ blast.radius());
		helper.assertTrue(NoiseBus.history().size() == 1,
				"one detonation must leave exactly one remembered record, kept "
						+ NoiseBus.history().size());
		// "Once" is claimed on our own class, so a second claim must be refused even
		// though the fuse path only reaches the hook once by construction.
		helper.assertTrue(!creeper.claimFuseNoise(),
				"one explosion must be able to claim its noise only once");
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * The control for the hook above: a <b>vanilla</b> creeper's fuse emits nothing.
	 *
	 * <p>Without this test the mixin could emit for every creeper in the world and
	 * every other assertion in this file would still pass — the necromorph test only
	 * says "a necromorph creeper emits", not "only a necromorph creeper emits". The
	 * blast is real here: the control must actually detonate, otherwise "no noise"
	 * would be the trivial result of a fuse that never ran.
	 */
	@GameTest(maxTicks = 120)
	public void aVanillaCreeperFuseEmitsNoG2Noise(GameTestHelper helper) {
		CountingModel counting = instrument();
		ServerLevel level = helper.getLevel();
		Creeper vanilla = helper.spawn(EntityTypes.CREEPER, 6, 2, 6);
		helper.assertTrue(!(vanilla instanceof NecromorphCreeper),
				"precondition: the control must be a plain creeper");
		helper.assertTrue(!vanilla.entityTags().contains(Necromorphs.TAG),
				"precondition: a plain creeper must not carry " + Necromorphs.TAG + ", tags were "
						+ vanilla.entityTags());

		vanilla.ignite();
		boolean detonated = false;
		for (int i = 0; i < 60 && !detonated; i++) {
			vanilla.tick();
			detonated = !vanilla.isAlive();
		}
		helper.assertTrue(detonated,
				"precondition: the vanilla control must actually detonate, otherwise this test "
						+ "proves nothing");
		helper.assertTrue(counting.emissions == 0,
				"a vanilla creeper is not a G2 body and must emit no noise, emitted "
						+ counting.emissions);
		helper.assertTrue(NoiseBus.last().isEmpty(),
				"a vanilla creeper must leave no noise record");
		helper.assertTrue(NoiseBus.history().isEmpty(),
				"a vanilla creeper must leave no history entry, kept "
						+ NoiseBus.history().size());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * The history is a window, not a log: it stops at {@link NoiseBus#HISTORY_LIMIT}
	 * and evicts the <b>oldest</b> entry, so what remains is the newest run of
	 * emissions in the order they happened.
	 *
	 * <p>Eviction is checked by position as well as by sequence. A "keep the loudest"
	 * or a "keep the last N by kind" implementation would satisfy a size assertion
	 * and still lose a quiet reload that followed a loud explosion; the positions here
	 * make the answer unique, and evicting the first eight of forty emissions is what
	 * FIFO means.
	 */
	@GameTest(maxTicks = 60)
	public void theNoiseHistoryKeepsTheNewestEmissionsInOrder(GameTestHelper helper) {
		instrument();
		ServerLevel level = helper.getLevel();
		helper.assertTrue(NoiseBus.history().isEmpty(), "precondition: the bus starts empty");

		int emitted = NoiseBus.HISTORY_LIMIT + 8;
		for (int i = 0; i < emitted; i++) {
			NoiseBus.emit(level, new Vec3(i, 70.0, 0.0), NoiseKind.FIRE, 1.0);
		}

		List<NoiseBus.HistoryEntry> kept = NoiseBus.history();
		helper.assertTrue(kept.size() == NoiseBus.HISTORY_LIMIT,
				"the history must stop at " + NoiseBus.HISTORY_LIMIT + " entries, kept "
						+ kept.size() + " of " + emitted);
		helper.assertTrue(kept.get(0).sequence() == emitted - NoiseBus.HISTORY_LIMIT,
				"the oldest entry must be the first one still inside the window, was #"
						+ kept.get(0).sequence());
		helper.assertTrue(kept.get(kept.size() - 1).sequence() == emitted - 1,
				"the newest entry must be the last emission, was #"
						+ kept.get(kept.size() - 1).sequence());
		for (int i = 1; i < kept.size(); i++) {
			helper.assertTrue(kept.get(i).sequence() == kept.get(i - 1).sequence() + 1,
					"the history must stay in emission order, #" + kept.get(i - 1).sequence()
							+ " then #" + kept.get(i).sequence());
		}
		// FIFO: the eight emissions the window slid past are exactly the ones gone.
		helper.assertTrue(kept.get(0).snapshot().event().position().equals(new Vec3(8.0, 70.0, 0.0)),
				"the first 8 emissions must have been evicted, the oldest kept one was at "
						+ kept.get(0).snapshot().event().position());
		helper.assertTrue(NoiseBus.lastPosition().equals(
						kept.get(kept.size() - 1).snapshot().event().position()),
				"the newest history entry and last() must be the same emission, " + NoiseBus.lastPosition()
						+ " vs " + kept.get(kept.size() - 1).snapshot().event().position());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * {@code clear()} is the one end of life for the whole readout: it empties the
	 * history together with the last record, reports how much it dropped, and
	 * restarts the sequence so a fresh server's numbering does not continue a dead
	 * world's.
	 */
	@GameTest(maxTicks = 60)
	public void clearingTheNoiseRecordDropsTheBoundedHistory(GameTestHelper helper) {
		instrument();
		ServerLevel level = helper.getLevel();
		for (int i = 0; i < 3; i++) {
			NoiseBus.emit(level, new Vec3(i, 70.0, 0.0), NoiseKind.RELOAD, 0.5);
		}
		helper.assertTrue(NoiseBus.history().size() == 3,
				"precondition: three emissions are remembered, kept " + NoiseBus.history().size());

		int dropped = NoiseBus.clear();
		helper.assertTrue(dropped == 3,
				"clear() must report every record it dropped, reported " + dropped);
		helper.assertTrue(NoiseBus.history().isEmpty(),
				"clear() must drop the history, kept " + NoiseBus.history().size());
		helper.assertTrue(NoiseBus.last().isEmpty(), "clear() must drop the last record");
		helper.assertTrue(NoiseBus.clear() == 0,
				"clearing an already empty bus must report nothing dropped");

		NoiseBus.emit(level, Vec3.ZERO, NoiseKind.FIRE, 1.0);
		helper.assertTrue(NoiseBus.history().get(0).sequence() == 0L,
				"the sequence must restart at 0 after clear(), was "
						+ NoiseBus.history().get(0).sequence());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * S6-1 (D100): a body inside the box remembers the noise it heard.
	 *
	 * <p>The memory must carry the six facts the design document's §5.5 sensor
	 * writes — where, when, what kind, how loud, with what radius — plus the bus's
	 * sequence number, which is what lets a reader match a body's memory against the
	 * {@code /g2 noise history} entry for the same emission. A memory that carried
	 * only "a noise happened" would be unassertable and useless to S6-2.
	 */
	@GameTest(maxTicks = 60)
	public void aBodyInTheBoxRemembersTheNoiseItHeard(GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");
		helper.assertTrue(NoiseBus.lastHeard(necromorph).isEmpty(),
				"precondition: a body that has heard nothing must remember nothing");
		Vec3 blast = necromorph.position();

		NoiseBus.emit(level, blast, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);

		helper.assertTrue(NoiseBus.lastHeard(necromorph).isPresent(),
				"a body inside the box must remember the noise it heard");
		HearingMemory heard = NoiseBus.lastHeard(necromorph).orElseThrow();
		helper.assertTrue(heard.position().equals(blast),
				"the memory must carry the position of the noise, was " + heard.position() + " vs "
						+ blast);
		helper.assertTrue(heard.kind() == NoiseKind.EXPLOSION,
				"the memory must carry the kind it heard, was " + heard.kind());
		helper.assertTrue(heard.loudness() == NoiseEvent.EXPLOSION_BASE_LOUDNESS,
				"the memory must carry the resolved loudness "
						+ NoiseEvent.EXPLOSION_BASE_LOUDNESS + ", was " + heard.loudness());
		helper.assertTrue(heard.radius() == 20.0,
				"the memory must carry the radius the bus actually used (20), was " + heard.radius());
		helper.assertTrue(heard.gameTime() == level.getGameTime(),
				"the memory must carry the level tick of the noise, was " + heard.gameTime()
						+ " vs " + level.getGameTime());
		List<NoiseBus.HistoryEntry> history = NoiseBus.history();
		helper.assertTrue(!history.isEmpty(), "precondition: the emission left a history entry");
		helper.assertTrue(heard.sequence() == history.get(history.size() - 1).sequence(),
				"the memory and the history entry for the same emission must share one sequence, was "
						+ heard.sequence() + " vs " + history.get(history.size() - 1).sequence());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * The box decides, not the distance: a body 13 blocks above the blast is
	 * <b>inside</b> the 20-block radius and still remembers nothing, because the
	 * hearing box is the {@code 2r x r x 2r} box the targeting loop already uses
	 * ({@code AABB.ofSize(position, radius * 2, radius, radius * 2)}) and its
	 * vertical half-extent is {@code r / 2 = 10}, not {@code r}.
	 *
	 * <p>A spherical-hearing assumption would make this test fail, which is the
	 * point: a memory that disagreed with the box would be a memory of a noise the
	 * targeting rule never used.
	 *
	 * <p><b>13, not 11, and the precondition is written as an intersection.</b>
	 * {@code Level#getEntitiesOfClass} tests each entity's <em>bounding box</em>
	 * against the area, not its centre point, so a 2-block-tall body whose feet are
	 * 11 blocks up still pokes 1.95 blocks into a box that starts at +10 — an
	 * 11-block fixture fails for a reason that has nothing to do with the rule. The
	 * precondition below therefore asserts the exact condition the query uses
	 * ({@code !getBoundingBox().intersects(box)}) instead of restating the
	 * arithmetic, so a future hitbox or box change shows up as a fixture failure
	 * rather than as a mysterious red test.
	 */
	@GameTest(maxTicks = 60)
	public void aBodyOutsideTheBoxRemembersNothing(GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");
		Vec3 body = necromorph.position();
		Vec3 blast = body.add(0.0, 13.0, 0.0);
		helper.assertTrue(body.distanceTo(blast) < 20.0,
				"precondition: the body must be nearer than the 20-block radius, so only the box "
						+ "can exclude it, distance was " + body.distanceTo(blast));
		AABB box = AABB.ofSize(blast, 20.0 * 2, 20.0, 20.0 * 2);
		helper.assertTrue(!necromorph.getBoundingBox().intersects(box),
				"precondition: the body's bounding box must be outside the hearing box " + box
						+ ", was " + necromorph.getBoundingBox());

		NoiseBus.emit(level, blast, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);

		helper.assertTrue(NoiseBus.lastRadius() == 20.0,
				"precondition: the fixture noise must resolve to the 20-block radius, was "
						+ NoiseBus.lastRadius());
		helper.assertTrue(NoiseBus.lastHeard(necromorph).isEmpty(),
				"a body outside the 2r x r x 2r box must not remember the noise, remembered "
						+ NoiseBus.lastHeard(necromorph));
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * A later noise replaces the earlier one: the memory is "the last thing I
	 * heard", not a list. Both noises are emitted at the body so both reach it, and
	 * the second one is checked field by field — a memory that kept the first
	 * noise's kind, position or loudness would fail one of them.
	 */
	@GameTest(maxTicks = 60)
	public void aSecondNoiseReplacesWhatTheBodyHeard(GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");
		Vec3 first = necromorph.position();
		Vec3 second = first.add(1.0, 0.0, 1.0);

		NoiseBus.emit(level, first, NoiseKind.RELOAD, 0.5);
		helper.assertTrue(NoiseBus.lastHeard(necromorph).isPresent(),
				"precondition: the first noise must reach the body");
		long firstSequence = NoiseBus.lastHeard(necromorph).orElseThrow().sequence();

		NoiseBus.emit(level, second, NoiseKind.MOVE, 0.4);

		HearingMemory heard = NoiseBus.lastHeard(necromorph).orElseThrow();
		helper.assertTrue(heard.kind() == NoiseKind.MOVE,
				"the memory must be the latest noise, kind was " + heard.kind());
		helper.assertTrue(heard.position().equals(second),
				"the memory must be the latest position, was " + heard.position() + " vs " + second);
		helper.assertTrue(heard.loudness() == 0.4,
				"the memory must be the latest loudness, was " + heard.loudness());
		helper.assertTrue(heard.sequence() == firstSequence + 1L,
				"the latest noise must carry the next sequence, was " + heard.sequence()
						+ " after " + firstSequence);
		NoiseBus.clear();
		helper.succeed();
	}

	/** {@code clear()} is the single end of life for the memory too (D34). */
	@GameTest(maxTicks = 60)
	public void clearingTheNoiseRecordDropsTheHeardMemory(GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");

		NoiseBus.emit(level, necromorph.position(), NoiseKind.EXPLOSION,
				NoiseEvent.EXPLOSION_BASE_LOUDNESS);
		helper.assertTrue(NoiseBus.lastHeard(necromorph).isPresent(),
				"precondition: the body must have heard the noise");

		NoiseBus.clear();

		helper.assertTrue(NoiseBus.lastHeard(necromorph).isEmpty(),
				"clear() must drop every heard memory, kept "
						+ NoiseBus.lastHeard(necromorph));
		helper.assertTrue(NoiseBus.last().isEmpty(), "clear() must still drop the last record");
		helper.succeed();
	}

	/**
	 * The memory is not a by-product of finding a target (S6-1, D100).
	 *
	 * <p>Every player is parked 250 blocks up, so the targeting loop finds nobody
	 * and {@code setTarget} is never called; the body must still remember the noise,
	 * and its target must still be {@code null}. Without this test the feature could
	 * be re-implemented as "remember only when a player was picked" and every other
	 * hearing test would still pass.
	 */
	@GameTest(maxTicks = 60)
	public void aBodyWithNoPlayerInReachStillRemembersTheNoise(GameTestHelper helper) {
		NoiseBus.clear();
		ServerLevel level = helper.getLevel();
		Mob necromorph = NecromorphSpawner.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
				Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null && necromorph.isAlive(),
				"precondition: the shipped spawn path must produce a living necromorph");
		parkForeignPlayers(level);
		double radius = 20.0;
		helper.assertTrue(level.players().stream()
						.noneMatch(player -> player.distanceToSqr(necromorph) <= radius * radius),
				"precondition: no player may be within the noise radius, otherwise this test "
						+ "cannot tell hearing apart from targeting");
		helper.assertTrue(necromorph.getTargetUnchecked() == null,
				"precondition: the body must start with no target");

		NoiseBus.emit(level, necromorph.position(), NoiseKind.EXPLOSION,
				NoiseEvent.EXPLOSION_BASE_LOUDNESS);

		helper.assertTrue(NoiseBus.lastHeard(necromorph).isPresent(),
				"a body must remember a noise it heard even when no player is in reach, so that "
						+ "hearing does not depend on the reaction succeeding");
		helper.assertTrue(necromorph.getTargetUnchecked() == null,
				"the noise must not invent a target when no player is in reach, targeted "
						+ necromorph.getTargetUnchecked());
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * A player in the level that a mob may actually target.
	 *
	 * <p>Why the stock fixture cannot be used here:
	 * {@code makeMockServerPlayerInLevel} reports {@code CREATIVE} unconditionally,
	 * {@code Player.isCreative()} reads that, and {@code Mob.setTarget} runs
	 * {@code asValidTarget} which drops a creative or spectator player before
	 * anything is stored ({@code canBeSeenAsEnemy} refuses it too). With a mock
	 * player the retarget loop would look broken whatever it did, and the downed
	 * assertion would pass for the wrong reason. This registers a player the way the
	 * stock helper does — a real connection through {@code placeNewPlayer} — and
	 * then performs a real {@code setGameMode(SURVIVAL)}: the abilities are derived
	 * from the stored mode, so overriding {@code gameMode()} alone would leave the
	 * player creatively invulnerable while claiming to be in survival.
	 */
	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), "noise-target-player"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	/**
	 * Removes the players a test registered, so the test leaves no "nearest player"
	 * behind.
	 *
	 * <p>Each of them is a real {@link ServerPlayer} inside the level, so leaving one
	 * there would go on deciding "the nearest player" for every later test in the
	 * same server — exactly the leak {@link #parkForeignPlayers} has to work around
	 * for the stock fixtures. Called from a {@code finally} so a failed assertion
	 * cleans up too. The teardown mirrors the vanilla disconnect path
	 * ({@code ServerGamePacketListenerImpl.removePlayerFromWorld}): flag the player
	 * disconnected, then drop it from the player list, which also takes it out of
	 * the level. No disconnect packet is sent — the connection is an
	 * {@code EmbeddedChannel} nothing ever flushes.
	 */
	private static void dropPlayers(ServerPlayer... players) {
		for (ServerPlayer player : players) {
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
	}

	/**
	 * Parks every mock player this test did not create far above the world.
	 *
	 * <p>{@code makeMockServerPlayerInLevel} registers a real {@code ServerPlayer}
	 * and earlier tests never remove theirs, so "the nearest player" would otherwise
	 * depend on test order. This test's own players are removed by
	 * {@link #dropPlayers} instead; only the leftovers are parked here. They are
	 * moved rather than ignored because the production code decides who the target
	 * is, and the test has to read that answer. Vertically, so the parked player keeps
	 * its block position and no chunk is loaded on its behalf.
	 */
	private static void parkForeignPlayers(ServerLevel level, ServerPlayer... keep) {
		for (ServerPlayer other : level.players()) {
			boolean mine = false;
			for (ServerPlayer kept : keep) {
				mine |= other == kept;
			}
			if (!mine) {
				other.setPos(other.getX(), PARKED_Y, other.getZ());
			}
		}
	}
}
