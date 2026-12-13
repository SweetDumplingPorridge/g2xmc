package dev.g2xmc.noise;

import java.util.Optional;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.DangerZones;
import dev.g2xmc.combat.WeaponActions;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.NecromorphSpawner;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * S5 in a real world: a real shot, a real reload and a real explosion each emit
 * exactly one {@link NoiseEvent}, and a real suppressor only changes the shot.
 *
 * <p>The counting model is the point of the pluggable seam: it is installed
 * through {@link NoiseBus#setModel}, delegates the arithmetic to the shipped
 * model, and counts how many times the bus resolved a radius. "Exactly one event
 * per action" is therefore an observation of the bus, not a restatement of a
 * constant.
 *
 * <p>What these tests cannot show: what a player hears, whether an infected in a
 * live world actually walks towards a noise (the targeting rule is exercised only
 * through its inputs here), and any client rendering — nothing is drawn by this
 * slice. See DECISIONS D94.
 */
public final class NoiseGameTest {
	private static final String GUN = "light_pistol";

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
}
