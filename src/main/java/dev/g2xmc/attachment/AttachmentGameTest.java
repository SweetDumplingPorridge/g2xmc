package dev.g2xmc.attachment;

import java.util.Optional;

import dev.g2xmc.combat.AimState;
import dev.g2xmc.combat.WeaponActions;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * S4-1/S4-2 in a real world: the attachment component survives the stack's own
 * persistence and network codecs, and a real shot reads it — the suppressor
 * lowers the {@code NoiseBus} radius, the optic tightens the aimed cone, and a
 * bare gun keeps exactly the numbers it had before this feature.
 *
 * <p>What these tests cannot show: anything visual (no rendering here), whether
 * a suppressor "sounds" different on a client, and the acquisition path — items,
 * install UI and per-gun legality are S4-4 and deferred. See DECISIONS D89.
 */
public final class AttachmentGameTest {
	private static final String GUN = "light_pistol";

	private static ItemStack loadedGun(WeaponAttachments attachments) {
		ItemStack stack = new ItemStack(G2Items.LIGHT_PISTOL);
		stack.set(G2Components.MAGAZINE, GameplayData.weapon(GUN).mc().magazine());
		if (!attachments.isEmpty()) {
			stack.set(G2Components.ATTACHMENTS, attachments);
		}
		return stack;
	}

	private static WeaponAttachments suppressed() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
	}

	private static WeaponAttachments scoped() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
	}

	/**
	 * The component is part of the item, not of the session: it must come back
	 * after a save/load and after a sync.
	 */
	@GameTest(maxTicks = 40)
	public void theAttachmentsSurviveSaveAndSync(GameTestHelper helper) {
		WeaponAttachments mounted = suppressed().with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
		ItemStack gun = loadedGun(mounted);

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, gun).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(mounted.equals(WeaponAttachments.of(loaded)),
				"attachments must survive persistence, loaded " + WeaponAttachments.of(loaded));
		helper.assertTrue(loaded.getOrDefault(G2Components.MAGAZINE, 0) == GameplayData.weapon(GUN).mc().magazine(),
				"adding the attachment component must not disturb the magazine component");

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, gun);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		helper.assertTrue(mounted.equals(WeaponAttachments.of(synced)),
				"attachments must survive the stack's network codec, synced " + WeaponAttachments.of(synced));
		helper.succeed();
	}

	/**
	 * An illegal combination cannot reach a save: the stack's own codec refuses it,
	 * so a hand-edited file or a build with a removed attachment cannot round-trip
	 * into a working bonus.
	 */
	@GameTest(maxTicks = 40)
	public void anIllegalCombinationCannotBeWritten(GameTestHelper helper) {
		ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
		// Reachable only through the canonical constructor; the codec is what must
		// stop it from being persisted. `Codec#validate` runs on encode as well as
		// decode, so the stack's own codec has to refuse this value.
		gun.set(G2Components.ATTACHMENTS,
				new WeaponAttachments(Optional.of(Attachments.SCOPE.id()), Optional.empty()));

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		var stackResult = ItemStack.CODEC.encodeStart(ops, gun);
		helper.assertTrue(stackResult.error().isPresent(),
				"a scope in the muzzle slot must not serialise into a stack, got "
						+ stackResult.result());
		String message = stackResult.error().orElseThrow().message();
		helper.assertTrue(message.contains("fits OPTIC, not MUZZLE"),
				"the refusal must name the slot mismatch, was: " + message);
		helper.succeed();
	}

	/**
	 * S4-2, restated for S5: the suppressor scales the noise the bus receives and
	 * nothing else — the shot still fires, still consumes a round, and the muzzle
	 * radius is the only number that moved.
	 *
	 * <p>Since D94 the bus stores the base loudness and the attachment factor as
	 * separate fields of a {@code NoiseEvent}, so this test asserts both: the base
	 * value is untouched by the attachment (the gun is not rebalanced), the factor
	 * is the suppressor's, and the model turns that pair into a smaller radius.
	 */
	@GameTest(maxTicks = 60)
	public void theSuppressorLowersTheNoiseOfARealShot(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponDefinition definition = GameplayData.weapon(GUN);
		WeaponDefinition.Mc mc = definition.mc();
		NoiseEvent baselineEvent = NoiseEvent.ofPlayer(player, NoiseKind.FIRE, mc.noise());
		double baselineRadius = NoiseBus.resolve(baselineEvent).radius();

		ItemStack bare = loadedGun(WeaponAttachments.EMPTY);
		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, bare, definition, true),
				"a gun with no attachments must still fire");
		NoiseSnapshot bareShot = NoiseBus.last().orElseThrow();
		helper.assertTrue(bareShot.event().baseLoudness() == mc.noise(),
				"an unattached shot must emit the weapon's own loudness, got "
						+ bareShot.event().baseLoudness());
		helper.assertTrue(bareShot.event().multiplier() == 1.0,
				"an unattached shot must carry the empty factor, got "
						+ bareShot.event().multiplier());
		helper.assertTrue(bareShot.radius() == baselineRadius,
				"the bare shot's noise radius changed: expected " + baselineRadius
						+ ", got " + bareShot.radius());

		ItemStack suppressed = loadedGun(suppressed());
		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, suppressed, definition, true),
				"a suppressed gun must still fire");
		NoiseSnapshot suppressedShot = NoiseBus.last().orElseThrow();
		helper.assertTrue(suppressedShot.event().baseLoudness() == mc.noise(),
				"the suppressor must not rewrite the weapon's own loudness, got "
						+ suppressedShot.event().baseLoudness());
		helper.assertTrue(suppressedShot.event().multiplier() == Attachments.SUPPRESSOR.noiseMultiplier(),
				"the suppressor must reach the event as the factor "
						+ Attachments.SUPPRESSOR.noiseMultiplier() + ", got "
						+ suppressedShot.event().multiplier());
		double expectedRadius = NoiseBus.resolve(baselineEvent
				.withMultiplier(Attachments.SUPPRESSOR.noiseMultiplier())).radius();
		helper.assertTrue(suppressedShot.radius() == expectedRadius,
				"the suppressor must scale the noise loudness by "
						+ Attachments.SUPPRESSOR.noiseMultiplier() + ": expected radius " + expectedRadius
						+ ", got " + suppressedShot.radius());
		helper.assertTrue(suppressedShot.radius() < baselineRadius,
				"the suppressor must lower the radius, not merely change it: " + baselineRadius
						+ " -> " + suppressedShot.radius());
		helper.assertTrue(suppressed.getOrDefault(G2Components.MAGAZINE, 0)
				== mc.magazine() - 1, "a suppressed shot must consume exactly one round");
		helper.succeed();
	}

	/**
	 * S4-2: the optic tightens the aimed cone only. Hip fire is unchanged, the
	 * suppressor does not leak into the cone, and the cone tightens by exactly the
	 * definition's multiplier.
	 */
	@GameTest(maxTicks = 60)
	public void theOpticOnlyTightensTheAimedCone(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponDefinition.Mc mc = GameplayData.weapon(GUN).mc();
		WeaponSlots.setCombat(player, true);

		ItemStack bare = loadedGun(WeaponAttachments.EMPTY);
		ItemStack scoped = loadedGun(scoped());
		ItemStack suppressed = loadedGun(suppressed());

		// Sights down: every gun hip-fires on the weapon's own cone, attachment or not.
		helper.assertTrue(WeaponActions.spreadDegrees(player, bare, mc, 0) == mc.spreadDegrees(),
				"the bare gun's hip cone changed: " + WeaponActions.spreadDegrees(player, bare, mc, 0));
		helper.assertTrue(WeaponActions.spreadDegrees(player, scoped, mc, 0) == mc.spreadDegrees(),
				"an optic must not tighten hip fire: " + WeaponActions.spreadDegrees(player, scoped, mc, 0));

		// Raise the sights and stay moving, so the "fully aimed and still" rule does
		// not collapse the cone and hide the multiplier.
		helper.assertTrue(AimState.setAiming(player, 0, true), "aiming should start");
		for (int i = 0; i < AimState.RAISE_TICKS; i++) {
			AimState.tick(player);
		}
		player.setDeltaMovement(0.5, 0.0, 0.0);
		helper.assertTrue(!AimState.isStill(player), "precondition: a moving player keeps a cone");

		double bareAimed = WeaponActions.spreadDegrees(player, bare, mc, 0);
		double scopedAimed = WeaponActions.spreadDegrees(player, scoped, mc, 0);
		helper.assertTrue(Math.abs(bareAimed - mc.spreadAdsDegrees()) < 1e-9,
				"the bare gun's aimed cone changed: expected " + mc.spreadAdsDegrees()
						+ ", got " + bareAimed);
		double expected = mc.spreadAdsDegrees() * Attachments.SCOPE.adsSpreadMultiplier();
		helper.assertTrue(Math.abs(scopedAimed - expected) < 1e-9,
				"the optic must scale the aimed cone by "
						+ Attachments.SCOPE.adsSpreadMultiplier() + ": expected " + expected
						+ ", got " + scopedAimed);
		helper.assertTrue(scopedAimed < bareAimed,
				"the optic must tighten the aimed cone, not merely change it: " + bareAimed
						+ " -> " + scopedAimed);
		helper.assertTrue(Math.abs(WeaponActions.spreadDegrees(player, suppressed, mc, 0) - bareAimed) < 1e-9,
				"a suppressor must not change the cone: " + WeaponActions.spreadDegrees(player, suppressed, mc, 0)
						+ " vs " + bareAimed);

		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}
}
