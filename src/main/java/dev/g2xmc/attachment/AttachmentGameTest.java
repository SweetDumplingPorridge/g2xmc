package dev.g2xmc.attachment;

import static dev.g2xmc.attachment.AttachmentNetwork.Reply.DENIED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.EMPTY_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.INSTALLED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.MALFORMED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.NOT_A_GUN;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.REMOVED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.UNKNOWN_ATTACHMENT;

import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.attachment.AttachmentNetwork.InstallPayload;
import dev.g2xmc.attachment.AttachmentNetwork.RemovePayload;
import dev.g2xmc.attachment.AttachmentNetwork.Reply;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
import dev.g2xmc.combat.AimState;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponActions;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * Attachment gameplay on real world server players: loadout-resolved guns,
 * persistence and sync, named part conservation, the default-open entry and
 * command-line close switch, administrator-only samples, and forged refusals.
 */
public final class AttachmentGameTest {
	private static final String GUN = "light_pistol";

	private static WeaponAttachments suppressed() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
	}

	private static WeaponAttachments scoped() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
	}

	private static ServerPlayer equippedPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		RequestBudget.clear(player.getUUID());
		PlayerProfile profile = Profiles.get(player);
		profile.loadout = WeaponLoadout.empty();
		profile.loadout.equip(WeaponLoadout.MAIN_FIRST, GunState.create(GUN));
		return player;
	}

	private static GunState equippedGun(ServerPlayer player) {
		return Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
	}

	private static InstallPayload installPayload(GunState gun, int weaponSlot, int partSlot,
			AttachmentSlot slot) {
		return new InstallPayload(WeaponSource.LOADOUT.code(), weaponSlot, gun.id(), partSlot,
				slot.code());
	}

	private static RemovePayload removePayload(GunState gun, int weaponSlot, AttachmentSlot slot) {
		return new RemovePayload(WeaponSource.LOADOUT.code(), weaponSlot, gun.id(), slot.code());
	}

	private static void expect(GameTestHelper helper, Reply expected, Reply actual, String what) {
		helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
	}

	private static void expectInstalled(GameTestHelper helper, AttachmentInstall.Result result,
			String what) {
		helper.assertTrue(result.outcome() == AttachmentInstall.Outcome.INSTALLED,
				what + ": expected INSTALLED, got " + result.outcome());
	}

	private static int findPart(ServerPlayer player, Attachment definition) {
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && AttachmentItems.of(stack) == definition) {
				return slot;
			}
		}
		return -1;
	}

	private static void withEntryProperty(String value, Runnable body) {
		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			if (value == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, value);
			}
			body.run();
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
		}
	}

	@GameTest(maxTicks = 60)
	public void theAttachmentsSurviveSaveAndSync(GameTestHelper helper) {
		ServerPlayer player = equippedPlayer(helper);
		PlayerProfile profile = Profiles.get(player);
		GunState gun = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
		gun.setMagazine(4);
		WeaponAttachments mounted = suppressed().with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
		ItemStack suppressor = AttachmentItems.stackOf(Attachments.SUPPRESSOR);
		ItemStack expectedSuppressor = suppressor.copy();

		expectInstalled(helper, AttachmentInstall.install(player, gun, suppressor,
				AttachmentSlot.MUZZLE), "the suppressor must install");
		expectInstalled(helper, AttachmentInstall.install(player, gun,
				AttachmentItems.stackOf(Attachments.SCOPE), AttachmentSlot.OPTIC),
				"the scope must install");
		helper.assertTrue(mounted.equals(gun.attachments()),
				"the equipped gun must hold both mounted parts, holds " + gun.attachments());

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = WeaponLoadout.CODEC.encodeStart(ops, profile.loadout).getOrThrow();
		WeaponLoadout reloaded = WeaponLoadout.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(reloaded.slotOf(gun.id()) == WeaponLoadout.MAIN_FIRST,
				"the saved loadout must keep the gun in slot 0");
		GunState loaded = reloaded.get(WeaponLoadout.MAIN_FIRST);
		helper.assertTrue(mounted.equals(loaded.attachments()),
				"attachments must survive persistence, loaded " + loaded.attachments());
		helper.assertTrue(loaded.magazine() == 4,
				"persisting attachments must not disturb the slot magazine, got " + loaded.magazine());
		Profiles.get(player).loadout = reloaded;

		AttachmentGunsPayload payload = AttachmentGunsPayload.of(player);
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		AttachmentGunsPayload.CODEC.encode(buffer, payload);
		AttachmentGunsPayload synced = AttachmentGunsPayload.CODEC.decode(buffer);
		AttachmentGunsPayload.Slot syncedSlot = synced.slots().get(WeaponLoadout.MAIN_FIRST);
		helper.assertTrue(gun.id().equals(syncedSlot.id()),
				"the sync payload must name the equipped gun instance");

		helper.assertTrue(mounted.equals(syncedSlot.attachments()),
				"attachments must survive the sync codec, synced " + syncedSlot.attachments());

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, loaded,
				AttachmentSlot.MUZZLE);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.REMOVED,
				"the saved part must unmount after reload, got " + removed.outcome());
		int returned = findPart(player, Attachments.SUPPRESSOR);
		helper.assertTrue(returned >= 0, "the saved suppressor must return to the bag");
		helper.assertTrue(ItemStack.isSameItemSameComponents(expectedSuppressor,
				player.getInventory().getItem(returned)),
				"the persisted part must return intact");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void anIllegalCombinationCannotBeWritten(GameTestHelper helper) {
		ServerPlayer player = equippedPlayer(helper);
		GunState gun = equippedGun(player).copy();
		gun.setAttachments(new WeaponAttachments(Optional.of(Attachments.SCOPE.id()),
				Optional.empty()));

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		var result = GunState.CODEC.encodeStart(ops, gun);
		helper.assertTrue(result.error().isPresent(),
				"a scope in the muzzle slot must not serialise into a gun, got " + result.result());
		String message = result.error().orElseThrow().message();
		helper.assertTrue(message.contains("fits OPTIC, not MUZZLE"),
				"the refusal must name the slot mismatch, was: " + message);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void theSuppressorLowersTheNoiseOfARealShot(GameTestHelper helper) {
		ServerPlayer player = equippedPlayer(helper);
		GunState gun = equippedGun(player);
		WeaponDefinition definition = GameplayData.weapon(GUN);
		WeaponDefinition.Mc mc = definition.mc();
		NoiseEvent baselineEvent = NoiseEvent.ofPlayer(player, NoiseKind.FIRE, mc.noise());
		double baselineRadius = NoiseBus.resolve(baselineEvent).radius();

		gun.setAttachments(WeaponAttachments.EMPTY);
		gun.setMagazine(mc.magazine());
		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, gun, definition, true,
				WeaponLoadout.MAIN_FIRST), "a gun with no attachments must still fire");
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

		gun.setAttachments(suppressed());
		gun.setMagazine(mc.magazine());
		helper.assertTrue(WeaponActions.shoot(helper.getLevel(), player, gun, definition, true,
				WeaponLoadout.MAIN_FIRST), "a suppressed gun must still fire");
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
		helper.assertTrue(gun.magazine() == mc.magazine() - 1,
				"a suppressed shot must consume exactly one round, got " + gun.magazine());
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void theOpticOnlyTightensTheAimedCone(GameTestHelper helper) {
		ServerPlayer player = equippedPlayer(helper);
		PlayerProfile profile = Profiles.get(player);
		profile.loadout.equip(WeaponLoadout.MAIN_FIRST + 1, GunState.create(GUN));
		profile.loadout.equip(WeaponLoadout.SIDEARM, GunState.create(GUN));
		GunState bare = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
		GunState scopedGun = profile.loadout.get(WeaponLoadout.MAIN_FIRST + 1);
		GunState suppressedGun = profile.loadout.get(WeaponLoadout.SIDEARM);
		scopedGun.setAttachments(scoped());
		suppressedGun.setAttachments(suppressed());
		WeaponDefinition.Mc mc = GameplayData.weapon(GUN).mc();
		WeaponSlots.setCombat(player, true);
		try {
			helper.assertTrue(WeaponActions.spreadDegrees(player, bare, mc, 0) == mc.spreadDegrees(),
					"the bare gun's hip cone changed: " + WeaponActions.spreadDegrees(player, bare, mc, 0));
			helper.assertTrue(WeaponActions.spreadDegrees(player, scopedGun, mc, 0) == mc.spreadDegrees(),
					"an optic must not tighten hip fire: "
							+ WeaponActions.spreadDegrees(player, scopedGun, mc, 0));

			helper.assertTrue(AimState.setAiming(player, 0, true), "aiming should start");
			for (int i = 0; i < AimState.RAISE_TICKS; i++) {
				AimState.tick(player);
			}
			player.setDeltaMovement(0.5, 0.0, 0.0);
			helper.assertTrue(!AimState.isStill(player), "precondition: a moving player keeps a cone");

			double bareAimed = WeaponActions.spreadDegrees(player, bare, mc, 0);
			double scopedAimed = WeaponActions.spreadDegrees(player, scopedGun, mc, 0);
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
			helper.assertTrue(Math.abs(WeaponActions.spreadDegrees(player, suppressedGun, mc, 0)
					- bareAimed) < 1e-9,
					"a suppressor must not change the cone: "
							+ WeaponActions.spreadDegrees(player, suppressedGun, mc, 0)
							+ " vs " + bareAimed);
		} finally {
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void namedPartsInstallAndReturnLosslessly(GameTestHelper helper) {
		withEntryProperty(null, () -> {
			ServerPlayer player = equippedPlayer(helper);
			ItemStack named = AttachmentItems.stackOf(Attachments.SUPPRESSOR).copyWithCount(2);
			named.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy suppressor"));
			CompoundTag extra = new CompoundTag();
			extra.putString("g2xmc:test", "modified");
			named.set(DataComponents.CUSTOM_DATA, CustomData.of(extra));
			ItemStack original = named.copy();
			player.getInventory().setItem(0, named);
			helper.assertFalse(AttachmentInstall.hasDefaultComponents(original),
					"precondition: a named part with custom data is not a default stack");

			expect(helper, INSTALLED, AttachmentNetwork.requestInstall(player,
					installPayload(equippedGun(player), WeaponLoadout.MAIN_FIRST, 0,
							AttachmentSlot.MUZZLE)),
					"a named part with custom data must install");
			helper.assertTrue(WeaponAttachments.of(equippedGun(player)).get(AttachmentSlot.MUZZLE)
					.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
					"the named suppressor must be mounted");
			helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
					"installing must consume exactly one part, the pile is "
							+ player.getInventory().getItem(0).getCount());

			var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			Tag saved = WeaponLoadout.CODEC.encodeStart(ops, Profiles.get(player).loadout)
					.getOrThrow();
			Profiles.get(player).loadout = WeaponLoadout.CODEC.parse(ops, saved).getOrThrow();

			expect(helper, REMOVED, AttachmentNetwork.requestRemove(player,
					removePayload(equippedGun(player), WeaponLoadout.MAIN_FIRST,
							AttachmentSlot.MUZZLE)),
					"the named persisted part must unmount");
			ItemStack returned = player.getInventory().getItem(0);
			helper.assertTrue(returned.getCount() == 2,
					"unmounting must restore the full count, bag has " + returned.getCount());
			helper.assertTrue(ItemStack.isSameItemSameComponents(original, returned),
					"the returned part must keep its name and custom components");
			helper.assertTrue(AttachmentInstall.hasDefaultComponents(returned) == false,
					"the returned part must not be replaced with a default stack");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void attachmentGameplayIsOpenToOrdinaryPlayersByDefault(GameTestHelper helper) {
		withEntryProperty(null, () -> {
			ServerPlayer player = equippedPlayer(helper);
			GunState gun = equippedGun(player);
			player.getInventory().setItem(0, AttachmentItems.stackOf(Attachments.SUPPRESSOR));
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"precondition: the fixture must be an ordinary player");
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"attachment gameplay must be open by default");
			helper.assertTrue(AttachmentNetwork.clientEntryAllowed(player),
					"an ordinary player must be allowed by default");

			expect(helper, INSTALLED, AttachmentNetwork.requestInstall(player,
					installPayload(gun, WeaponLoadout.MAIN_FIRST, 0, AttachmentSlot.MUZZLE)),
					"an ordinary player must install by default");
			helper.assertTrue(WeaponAttachments.of(equippedGun(player)).get(AttachmentSlot.MUZZLE)
					.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
					"the suppressor must be mounted");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty(),
					"installing must consume the part");

			expect(helper, REMOVED, AttachmentNetwork.requestRemove(player,
					removePayload(equippedGun(player), WeaponLoadout.MAIN_FIRST,
							AttachmentSlot.MUZZLE)),
					"an ordinary player must remove by default");
			helper.assertTrue(WeaponAttachments.of(equippedGun(player)).isEmpty(),
					"the gun must be bare after removal");
			helper.assertTrue(findPart(player, Attachments.SUPPRESSOR) >= 0,
					"unmounting must return the part to the bag");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void explicitFalsePropertyClosesAttachmentGameplay(GameTestHelper helper) {
		withEntryProperty("false", () -> {
			ServerPlayer player = equippedPlayer(helper);
			GunState gun = equippedGun(player);
			player.getInventory().setItem(0, AttachmentItems.stackOf(Attachments.SUPPRESSOR));
			helper.assertFalse(AttachmentNetwork.entryEnabled(),
					"explicit false must close attachment gameplay");
			helper.assertFalse(AttachmentNetwork.clientEntryAllowed(player),
					"the closed flag must refuse entry");

			expect(helper, DENIED, AttachmentNetwork.requestInstall(player,
					installPayload(gun, WeaponLoadout.MAIN_FIRST, 0, AttachmentSlot.MUZZLE)),
					"the closed flag must refuse install");
			expect(helper, DENIED, AttachmentNetwork.requestRemove(player,
					removePayload(gun, WeaponLoadout.MAIN_FIRST, AttachmentSlot.MUZZLE)),
					"the closed flag must refuse remove");
			helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
					"denied requests must not mount a part");
			helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
					"denied requests must not consume the part");

			AttachmentSample sample = new AttachmentSample(AttachmentSlot.MUZZLE.code());
			helper.assertTrue(sample.request(player) == AttachmentSample.Result.DENIED,
					"a sample request must be refused while the flag is off");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void sampleRequestStillRequiresAdministrator(GameTestHelper helper) {
		withEntryProperty(null, () -> {
			ServerPlayer player = equippedPlayer(helper);
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"precondition: the fixture must be an ordinary player");
			AttachmentSample sample = new AttachmentSample(AttachmentSlot.MUZZLE.code());
			helper.assertTrue(sample.request(player) == AttachmentSample.Result.DENIED,
					"an ordinary player must not receive a sample even when gameplay is open");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty(),
					"a denied sample must not write into the bag");

			var playerList = helper.getLevel().getServer().getPlayerList();
			var identity = player.nameAndId();
			playerList.op(identity, Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
			try {
				helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
						"precondition: the operator fixture must hold gamemaster permission");
				RequestBudget.clear(player.getUUID());
				helper.assertTrue(sample.request(player) == AttachmentSample.Result.GRANTED,
						"an administrator sample request must still be granted");
				ItemStack granted = player.getInventory().getItem(0);
				helper.assertTrue(AttachmentItems.of(granted) == Attachments.SUPPRESSOR
						&& granted.getCount() == 1,
						"the sample must grant one suppressor, got " + granted);
			} finally {
				playerList.deop(identity);
			}
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void forgedItemSourcesAndGunReferencesAreRejected(GameTestHelper helper) {
		withEntryProperty(null, () -> {
			ServerPlayer player = equippedPlayer(helper);
			PlayerProfile profile = Profiles.get(player);
			GunState first = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
			GunState second = GunState.create(GUN);
			profile.loadout.equip(WeaponLoadout.MAIN_FIRST + 1, second);
			player.getInventory().setItem(9, AttachmentItems.stackOf(Attachments.SUPPRESSOR));
			player.getInventory().setItem(10, new ItemStack(Items.STONE, 3));
			RequestBudget.clear(player.getUUID());

			InstallPayload forgedSource = new InstallPayload(1, WeaponLoadout.MAIN_FIRST,
					first.id(), 9, AttachmentSlot.MUZZLE.code());
			helper.assertTrue(!forgedSource.valid(),
					"a request naming a non-loadout item source must be malformed");
			expect(helper, MALFORMED, AttachmentNetwork.requestInstall(player, forgedSource),
					"a forged item source must be refused as malformed");

			InstallPayload outOfRange = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.SIZE, first.id(), 9, AttachmentSlot.MUZZLE.code());
			helper.assertTrue(!outOfRange.valid(),
					"a weapon slot past the loadout must be malformed");
			expect(helper, MALFORMED, AttachmentNetwork.requestInstall(player, outOfRange),
					"an out-of-range loadout slot must be refused as malformed");

			expect(helper, NOT_A_GUN, AttachmentNetwork.requestInstall(player,
					new InstallPayload(WeaponSource.LOADOUT.code(), WeaponLoadout.MAIN_FIRST,
							UUID.randomUUID(), 9, AttachmentSlot.MUZZLE.code())),
					"a forged gun instance id must not resolve a gun");
			expect(helper, NOT_A_GUN, AttachmentNetwork.requestInstall(player,
					new InstallPayload(WeaponSource.LOADOUT.code(), WeaponLoadout.MAIN_FIRST,
							second.id(), 9, AttachmentSlot.MUZZLE.code())),
					"a gun id owned by another slot must not be used in slot 0");
			expect(helper, EMPTY_ATTACHMENT, AttachmentNetwork.requestInstall(player,
					installPayload(first, WeaponLoadout.MAIN_FIRST, 11, AttachmentSlot.MUZZLE)),
					"an empty part slot must be refused");
			expect(helper, UNKNOWN_ATTACHMENT, AttachmentNetwork.requestInstall(player,
					installPayload(first, WeaponLoadout.MAIN_FIRST, 10, AttachmentSlot.MUZZLE)),
					"a stack that is not an attachment item must be refused");

			helper.assertTrue(WeaponAttachments.of(profile.loadout.get(WeaponLoadout.MAIN_FIRST))
					.isEmpty(), "forged installs must leave slot 0 bare");
			helper.assertTrue(WeaponAttachments.of(profile.loadout.get(WeaponLoadout.MAIN_FIRST + 1))
					.isEmpty(), "forged installs must leave slot 1 bare");
			helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
					"forged installs must not consume the part");
			helper.assertTrue(player.getInventory().getItem(10).getCount() == 3,
					"forged installs must not consume the unrelated stack");

			expectInstalled(helper, AttachmentInstall.install(player, first,
					player.getInventory().getItem(9), AttachmentSlot.MUZZLE),
					"precondition: a legitimate install must mount the part");
			helper.assertTrue(player.getInventory().getItem(9).isEmpty(),
					"precondition: the legitimate install consumes the part");
			helper.assertTrue(findPart(player, Attachments.SUPPRESSOR) < 0,
					"precondition: no spare suppressor remains in the bag");

			RequestBudget.clear(player.getUUID());
			expect(helper, NOT_A_GUN, AttachmentNetwork.requestRemove(player,
					new RemovePayload(WeaponSource.LOADOUT.code(), WeaponLoadout.MAIN_FIRST,
							UUID.randomUUID(), AttachmentSlot.MUZZLE.code())),
					"a forged remove id must not resolve a gun");
			expect(helper, NOT_A_GUN, AttachmentNetwork.requestRemove(player,
					new RemovePayload(WeaponSource.LOADOUT.code(), WeaponLoadout.MAIN_FIRST,
							second.id(), AttachmentSlot.MUZZLE.code())),
					"a remove naming another slot's gun must be refused");
			helper.assertTrue(WeaponAttachments.of(profile.loadout.get(WeaponLoadout.MAIN_FIRST))
					.get(AttachmentSlot.MUZZLE).filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
					"forged removals must leave the mounted part in place");
			helper.assertTrue(findPart(player, Attachments.SUPPRESSOR) < 0,
					"forged removals must not return or duplicate the part");
			helper.succeed();
		});
	}
}
