package dev.g2xmc.noise;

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
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.entity.Variant;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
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
	 * An explosion points the necromorph at the player nearest to <b>that mob</b> —
	 * not at the player nearest to the blast — and a plain zombie is left alone.
	 *
	 * <p>Both players sit inside the {@code 40 x 20 x 40} box and inside the mob's
	 * 20-block radius, but in the opposite order: {@code nearBlast} stands on the
	 * blast and 6 blocks from the mob, {@code nearMob} stands 10 blocks from the
	 * blast and 4 blocks from the mob. "Nearest to the mob" and "nearest to the
	 * explosion" are therefore different answers, so the assertion tells the two
	 * rules apart instead of restating one of them.
	 *
	 * <p>The body comes from the shipping spawn path
	 * ({@link NecromorphSpawner#spawn}), so it carries whatever tags the real
	 * spawner applies; the tag is asserted next to the type so a future change to
	 * either one is visible here.
	 */
	@GameTest(maxTicks = 60)
	public void anExplosionRetargetsTheNecromorphNearestToTheMob(GameTestHelper helper) {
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

			LivingEntity target = necromorph.getTargetUnchecked();
			helper.assertTrue(target == nearMob,
					"the player nearest to the mob must be the noise target, was "
							+ (target == nearBlast ? "the player nearest to the blast" : target));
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
	 * A downed player is never the player the noise picks (D83).
	 *
	 * <p>Two players are in range and the downed one is nearer to the mob, so the
	 * two possible answers are different:
	 *
	 * <ul>
	 *   <li>the loop skips the downed player and picks the standing one — correct;</li>
	 *   <li>the loop picks the downed player and {@code Mob.setTarget} silently drops
	 *       it, so the mob ends up with <b>no</b> target even though an attackable
	 *       player was in range — the bug this pins.</li>
	 * </ul>
	 *
	 * <p>A single downed player in range would not distinguish those two: vanilla's
	 * {@code Mob.asValidTarget} already refuses a downed target through the variants'
	 * {@code canAttack}, so the assertion would pass with the filter removed. That is
	 * why the standing player is here.
	 */
	@GameTest(maxTicks = 60)
	public void aDownedPlayerIsNeverTheChosenNoiseTarget(GameTestHelper helper) {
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
			parkForeignPlayers(level, downed, standing);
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
			helper.assertTrue(target == standing,
					"the noise must fall through to the next attackable player, targeted "
							+ target);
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
