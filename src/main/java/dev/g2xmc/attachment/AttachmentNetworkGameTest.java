package dev.g2xmc.attachment;

import static dev.g2xmc.attachment.AttachmentNetwork.Reply.DENIED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.EMPTY_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.INSTALLED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.MALFORMED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.NO_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.NOT_A_GUN;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.REMOVED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.THROTTLED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.UNKNOWN_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.WRONG_SLOT;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.g2xmc.attachment.AttachmentNetwork.InstallPayload;
import dev.g2xmc.attachment.AttachmentNetwork.RemovePayload;
import dev.g2xmc.attachment.AttachmentNetwork.Reply;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * Attachment intents on a real server player: the client names a loadout slot,
 * gun instance id, part slot and attachment slot; the server resolves the gun
 * from the player's own loadout and the part from its own inventory. Forged or
 * stale references are refused without side effects, the entry is open to normal
 * players by default and closed only by an explicit {@code -Dg2xmc.attachments=false},
 * operator samples stay admin-only, and a flood is throttled.
 */
public final class AttachmentNetworkGameTest {
	private static final String GUN = "light_pistol";

	private static GunState bareGun() {
		return GunState.create(GUN);
	}

	private static GunState equip(ServerPlayer player, int slot, GunState gun) {
		PlayerProfile profile = Profiles.get(player);
		profile.loadout = profile.loadout.with(slot, gun);
		return profile.loadout.get(slot);
	}

	/**
	 * A fresh mock player with a clean budget.
	 *
	 * <p>The budget is process-global and keyed by UUID; clearing it keeps one test
	 * from spending another's quota if the harness ever reuses an id.
	 */
	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		RequestBudget.clear(player.getUUID());
		return player;
	}

	/**
	 * The overlay replies this connection actually wrote, oldest first (drains them).
	 *
	 * <p>Each entry is the translation <em>key</em> the server put on the wire, not
	 * the rendered sentence: the dedicated test server has no client language, so
	 * asserting on a rendered string would test the language table instead of the
	 * reply.
	 */
	private static List<String> overlayTexts(ServerPlayer player) {
		List<String> texts = new ArrayList<>();
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
				texts.add(chat.content().getContents() instanceof TranslatableContents translatable
						? translatable.getKey()
						: chat.content().getString());
			}
		}
		return texts;
	}

	private static InstallPayload installPayload(int weaponSlot, UUID gunId, int partSlot,
			AttachmentSlot slot) {
		return new InstallPayload(WeaponSource.LOADOUT.code(), weaponSlot, gunId, partSlot, slot.code());
	}

	private static RemovePayload removePayload(int weaponSlot, UUID gunId, AttachmentSlot slot) {
		return new RemovePayload(WeaponSource.LOADOUT.code(), weaponSlot, gunId, slot.code());
	}

	private static void expect(GameTestHelper helper, Reply expected, Reply actual, String what) {
		helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
	}

	// ---- the normal path, with the server resolving the loadout gun and part ----

	/**
	 * A loadout gun and a part in the main inventory: the server reads the gun
	 * from its own profile and the part from its own inventory, mounts exactly one
	 * part and reports one success.
	 */
	@GameTest(maxTicks = 40)
	public void aLoadoutGunAndPartAreResolvedByTheServer(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 2));

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 9, AttachmentSlot.MUZZLE)),
				"a well-formed intent must install the part the server found");
		GunState stored = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
		helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE)
				.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
				"the server must mount the suppressor on the loadout gun, holds "
						+ WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE));
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"installing must consume exactly one part, the pile went to "
						+ player.getInventory().getItem(9).getCount());
		helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.OPTIC)
				.isEmpty(), "installing a muzzle must not fill the optic");
		helper.assertTrue(WeaponAttachments.of(stored).noiseMultiplier()
				== Attachments.SUPPRESSOR.noiseMultiplier(),
				"the mounted part must be the one the shot reads");
		helper.assertTrue(overlayTexts(player).contains("g2xmc.attachment.installed"),
				"a successful install must report to the client");
		helper.succeed();
	}

	/**
	 * A combat weapon slot gun: the gun lives in the player profile, not in the
	 * inventory, so this is the case that proves the write-back and the resync.
	 */
	@GameTest(maxTicks = 40)
	public void installingOnAWeaponSlotGunWritesItBackToTheProfile(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		int loaded = GameplayData.weapon(GUN).mc().magazine();
		GunState gun = bareGun();
		gun.setMagazine(loaded);
		GunState carried = equip(player, WeaponLoadout.MAIN_FIRST, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						carried.id(), 9, AttachmentSlot.MUZZLE)),
				"a gun in a combat weapon slot must accept a part");
		GunState stored = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
		helper.assertTrue(stored.id().equals(carried.id()),
				"the profile must keep the same gun instance after the install");
		helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE)
				.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
				"the profile must keep the mounted part, holds "
						+ WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE));
		helper.assertTrue(stored.magazine() == loaded,
				"writing the loadout back must not disturb the magazine, expected "
						+ loaded + ", got " + stored.magazine());
		helper.assertTrue(player.getInventory().getItem(9).isEmpty(),
				"the last part must be consumed");
		helper.succeed();
	}

	/**
	 * Remove returns the part to the bag and leaves the gun exactly at its
	 * pre-attachment baseline — the S4 invariant that a bare gun is unchanged.
	 */
	@GameTest(maxTicks = 40)
	public void removingRestoresTheBareGunBaselineAndReturnsThePart(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 9, AttachmentSlot.MUZZLE)), "the part must mount first");
		expect(helper, REMOVED,
				AttachmentNetwork.applyRemove(player, removePayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), AttachmentSlot.MUZZLE)), "unmounting a mounted part must succeed");

		GunState stored = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
		WeaponAttachments now = WeaponAttachments.of(stored);
		helper.assertTrue(now.isEmpty(), "the gun must carry no attachment after the remove, holds " + now);
		helper.assertTrue(now.noiseMultiplier() == 1.0 && now.adsSpreadMultiplier() == 1.0,
				"an emptied gun must read the pre-S4 multipliers, got noise=" + now.noiseMultiplier()
						+ " ads=" + now.adsSpreadMultiplier());
		int returned = 0;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (player.getInventory().getItem(slot).is(G2Items.SUPPRESSOR)) {
				returned += player.getInventory().getItem(slot).getCount();
			}
		}
		helper.assertTrue(returned == 1, "the removed part must land back in the bag exactly once, found "
				+ returned);
		helper.assertTrue(overlayTexts(player).contains("g2xmc.attachment.removed"),
				"a successful remove must report to the client");
		helper.succeed();
	}

	/**
	 * A named part with custom data is mounted and unmounted intact: names and
	 * custom components must survive the round trip.
	 */
	@GameTest(maxTicks = 40)
	public void aNamedPartIsReturnedWithItsComponents(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		ItemStack original = new ItemStack(G2Items.SUPPRESSOR, 1);
		original.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy suppressor"));
		CompoundTag extra = new CompoundTag();
		extra.putString("g2xmc:test", "kept");
		original.set(DataComponents.CUSTOM_DATA, CustomData.of(extra));
		player.getInventory().setItem(9, original.copy());

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 9, AttachmentSlot.MUZZLE)),
				"a named part must mount intact");
		helper.assertTrue(player.getInventory().getItem(9).isEmpty(),
				"installing must consume the named part");
		GunState stored = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
		helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE)
				.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
				"the named suppressor must be mounted, holds "
						+ WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE));

		expect(helper, REMOVED,
				AttachmentNetwork.applyRemove(player, removePayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), AttachmentSlot.MUZZLE)),
				"the named part must unmount intact");
		helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST))
				.isEmpty(), "the gun must be bare after removing the named part");
		int returnedSlot = -1;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && stack.is(G2Items.SUPPRESSOR)) {
				returnedSlot = slot;
				break;
			}
		}
		helper.assertTrue(returnedSlot >= 0, "the removed named part must be back in the bag");
		ItemStack returned = player.getInventory().getItem(returnedSlot);
		helper.assertTrue(ItemStack.isSameItemSameComponents(original, returned),
				"the returned part must keep its name and custom components, got " + returned);
		helper.assertTrue(returned.getCount() == 1,
				"the returned part must be a single item, got " + returned.getCount());
		List<String> reports = overlayTexts(player);
		helper.assertTrue(reports.contains("g2xmc.attachment.installed")
				&& reports.contains("g2xmc.attachment.removed"),
				"both install and remove must report to the client, sent " + reports);
		helper.succeed();
	}

	// ---- forged / mismatched references ----------------------------------

	/**
	 * Guns only come from the player's loadout by slot and instance id. An absent
	 * id, the melee slot, or a stale id that now belongs to another slot cannot
	 * resolve to a gun.
	 */
	@GameTest(maxTicks = 40)
	public void aForgedGunReferenceIsRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		UUID absent = UUID.randomUUID();
		expect(helper, NOT_A_GUN,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						absent, 9, AttachmentSlot.MUZZLE)),
				"an id absent from the loadout must not resolve");
		expect(helper, MALFORMED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MELEE,
						absent, 9, AttachmentSlot.MUZZLE)),
				"the melee slot is not a gun slot");

		UUID first = equip(player, WeaponLoadout.MAIN_FIRST, bareGun()).id();
		UUID second = equip(player, WeaponLoadout.MAIN_FIRST + 1, bareGun()).id();
		helper.assertTrue(!first.equals(second), "precondition: the two slots hold distinct guns");
		expect(helper, NOT_A_GUN,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST + 1,
						first, 9, AttachmentSlot.MUZZLE)),
				"a gun id referenced by another slot must be refused");
		expect(helper, NOT_A_GUN,
				AttachmentNetwork.applyRemove(player, removePayload(WeaponLoadout.MAIN_FIRST + 1,
						first, AttachmentSlot.MUZZLE)),
				"a stale id must not remove from another slot");

		helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST))
				.isEmpty(), "the first gun must stay bare");
		helper.assertTrue(WeaponAttachments.of(
				Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST + 1))
				.isEmpty(), "the second gun must stay bare");
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"a refused install must not consume the part");
		helper.succeed();
	}

	/** A part index that holds something else (or nothing) is never trusted. */
	@GameTest(maxTicks = 40)
	public void aForgedPartPositionIsRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.getInventory().setItem(20, new ItemStack(Items.STONE, 3));

		expect(helper, EMPTY_ATTACHMENT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 10, AttachmentSlot.MUZZLE)),
				"an empty part slot must be refused");
		expect(helper, UNKNOWN_ATTACHMENT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 20, AttachmentSlot.MUZZLE)),
				"a stone stack is not an attachment this build knows");
		helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST))
				.isEmpty(), "a refused install must leave the gun bare");
		helper.assertTrue(player.getInventory().getItem(20).getCount() == 3,
				"a refused install must not consume the stack the client pointed at");
		helper.succeed();
	}

	/** The part must fit the slot the client named, not the slot it wants. */
	@GameTest(maxTicks = 40)
	public void aSlotMismatchIsRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.getInventory().setItem(9, new ItemStack(G2Items.SCOPE, 1));

		expect(helper, WRONG_SLOT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 9, AttachmentSlot.MUZZLE)),
				"a scope must not go into the muzzle");
		helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
				"a slot mismatch must leave the gun bare, holds " + WeaponAttachments.of(gun));
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"a slot mismatch must not consume the part");
		expect(helper, NO_ATTACHMENT,
				AttachmentNetwork.applyRemove(player, removePayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), AttachmentSlot.MUZZLE)),
				"nothing is mounted, so a remove must be refused as well");
		helper.succeed();
	}

	/**
	 * Out-of-range indices and retired or unknown weapon sources are malformed,
	 * not "clamped": they are refused before the budget token, so a client
	 * sending garbage cannot spend the quota — and a valid intent still works
	 * afterwards.
	 */
	@GameTest(maxTicks = 40)
	public void anOutOfRangeIndexIsMalformedAndCostsNoToken(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		int[][] forged = {
				// { weaponSource, weaponSlot, partSlot, attachmentSlot }
				{ 1, 0, 9, AttachmentSlot.MUZZLE.code() },                          // retired inventory source
				{ 2, 0, 9, AttachmentSlot.MUZZLE.code() },                          // unknown source
				{ WeaponSource.LOADOUT.code(), WeaponLoadout.SIZE, 9,
						AttachmentSlot.MUZZLE.code() },                              // past the loadout
				{ WeaponSource.LOADOUT.code(), 0, Inventory.INVENTORY_SIZE,
						AttachmentSlot.MUZZLE.code() },                              // part past the bag
				{ WeaponSource.LOADOUT.code(), 0, 9, 8 },                           // unknown slot code
				{ 255, 255, 255, 255 }                                              // every byte maxed
		};
		for (int[] values : forged) {
			InstallPayload payload = new InstallPayload(values[0], values[1], gun.id(),
					values[2], values[3]);
			helper.assertTrue(!payload.valid(), "the codec must mark " + payload + " malformed");
			expect(helper, MALFORMED, AttachmentNetwork.applyInstall(player, payload),
					"a malformed intent must be refused as malformed");
		}
		InstallPayload zeroId = new InstallPayload(WeaponSource.LOADOUT.code(),
				WeaponLoadout.MAIN_FIRST, new UUID(0L, 0L), 9, AttachmentSlot.MUZZLE.code());
		helper.assertTrue(!zeroId.valid(), "the zero id must be malformed");
		expect(helper, MALFORMED, AttachmentNetwork.applyInstall(player, zeroId),
				"the zero id must be refused as malformed");

		// Seven malformed intents, and the quota is untouched: the channel is only
		// four requests per window, so a spent token would already show here.
		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponLoadout.MAIN_FIRST,
						gun.id(), 9, AttachmentSlot.MUZZLE)),
				"malformed intents must not spend the budget");
		helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST))
				.get(AttachmentSlot.MUZZLE).isPresent(),
				"the valid intent after the flood must still install");
		helper.succeed();
	}

	// ---- entry gate -------------------------------------------------------

	/**
	 * The gate, through the real receiver entry point: unset means open for a
	 * normal player, an explicit {@code false} closes it, and operator samples
	 * stay admin-only even while gameplay is open.
	 */
	@GameTest(maxTicks = 40)
	public void theC2SEntryIsOpenByDefaultAndClosesWhenExplicitlyDisabled(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 2));
		InstallPayload install = installPayload(WeaponLoadout.MAIN_FIRST, gun.id(), 9,
				AttachmentSlot.MUZZLE);
		RemovePayload remove = removePayload(WeaponLoadout.MAIN_FIRST, gun.id(),
				AttachmentSlot.MUZZLE);
		helper.assertTrue(install.valid(), "this test must use a well-formed install intent");
		helper.assertTrue(remove.valid(), "this test must use a well-formed remove intent");

		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"an unset property must leave the C2S entry open");
			helper.assertTrue(AttachmentNetwork.clientEntryAllowed(player),
					"the default entry must open for a normal player");
			helper.assertTrue(new AttachmentSample(AttachmentSlot.OPTIC.code()).request(player)
					== AttachmentSample.Result.DENIED,
					"operator test supplies must stay admin-only");
			expect(helper, INSTALLED, AttachmentNetwork.requestInstall(player, install),
					"a normal player must be able to install by default");
			expect(helper, REMOVED, AttachmentNetwork.requestRemove(player, remove),
					"a normal player must be able to remove by default");
			helper.assertTrue(player.getInventory().getItem(9).getCount() == 2,
					"install then remove must return the part, slot holds "
							+ player.getInventory().getItem(9).getCount());
			helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout
					.get(WeaponLoadout.MAIN_FIRST)).isEmpty(),
					"the gun must be bare after the remove");
			overlayTexts(player);

			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "false");
			helper.assertFalse(AttachmentNetwork.entryEnabled(),
					"an explicit false must close the C2S entry");
			helper.assertFalse(AttachmentNetwork.clientEntryAllowed(player),
					"a closed entry must deny a normal player");
			expect(helper, DENIED, AttachmentNetwork.requestInstall(player, install),
					"a closed entry must refuse the install intent");
			expect(helper, DENIED, AttachmentNetwork.requestRemove(player, remove),
					"a closed entry must refuse the remove intent");
			helper.assertTrue(new AttachmentSample(AttachmentSlot.OPTIC.code()).request(player)
					== AttachmentSample.Result.DENIED,
					"disabled gameplay must reject even a well-formed sample");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty(),
					"no sample for a normal player");
			helper.assertTrue(player.getInventory().getItem(9).getCount() == 2,
					"a denied intent must not consume the part");
			helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout
					.get(WeaponLoadout.MAIN_FIRST)).isEmpty(),
					"a denied intent must not touch the gun");
			helper.assertTrue(overlayTexts(player).isEmpty(),
					"a denied intent must stay silent, sent " + overlayTexts(player));

			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "true");
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"an explicit true must switch the flag on");
			helper.assertTrue(AttachmentNetwork.clientEntryAllowed(player),
					"an explicit true must allow a normal player");
			expect(helper, INSTALLED, AttachmentNetwork.requestInstall(player, install),
					"an explicit true must allow the install intent");
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void testSuppliesSyncOneDefaultPartAndUseTheExistingInstallPath(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		Inventory bag = player.getInventory();
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		player.containerMenu.broadcastChanges();
		MockConnection.drainOutbound(player);
		var sample = new AttachmentSample(AttachmentSlot.MUZZLE.code());
		helper.assertTrue(sample.supply(player) == AttachmentSample.Result.GRANTED, "sample must be granted");
		ItemStack one = bag.getItem(0);
		helper.assertTrue(one.is(G2Items.SUPPRESSOR) && one.getCount() == 1
				&& AttachmentInstall.hasDefaultComponents(one), "one default part in the first free slot");
		helper.assertTrue(MockConnection.drainOutbound(player).stream()
				.anyMatch(ClientboundContainerSetSlotPacket.class::isInstance), "inventory sync packet missing");
		helper.assertTrue(sample.supply(player) == AttachmentSample.Result.PRESENT, "no duplicate spare");
		helper.assertTrue(one.getCount() == 1 && bag.getItem(1).isEmpty(), "no growth and no extra stack");
		expect(helper, INSTALLED, AttachmentNetwork.applyInstall(player, installPayload(
				WeaponLoadout.MAIN_FIRST, gun.id(), 0, AttachmentSlot.MUZZLE)),
				"install the supplied part");
		helper.assertTrue(bag.getItem(0).isEmpty(), "installation consumes the sample");
		expect(helper, REMOVED, AttachmentNetwork.applyRemove(player, removePayload(
				WeaponLoadout.MAIN_FIRST, gun.id(), AttachmentSlot.MUZZLE)), "return the same part");
		helper.assertTrue(bag.getItem(0).is(G2Items.SUPPRESSOR) && bag.getItem(0).getCount() == 1,
				"removal must return precisely one sample");
		helper.assertTrue(new AttachmentSample(AttachmentSlot.OPTIC.code()).supply(player)
				== AttachmentSample.Result.THROTTLED, "sample and D93 share four requests per window");
		helper.assertTrue(bag.getItem(1).isEmpty(), "throttled request must not write");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void testSuppliesNeverReplaceExistingStacks(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		Inventory bag = player.getInventory();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) bag.setItem(i, new ItemStack(Items.STONE, 7));
		var sample = new AttachmentSample(AttachmentSlot.OPTIC.code());
		helper.assertTrue(sample.supply(player) == AttachmentSample.Result.FULL, "no room for a sample");
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			helper.assertTrue(bag.getItem(i).is(Items.STONE) && bag.getItem(i).getCount() == 7,
					"full inventory changed at " + i);
		}
		bag.setItem(35, ItemStack.EMPTY);
		helper.assertTrue(new AttachmentSample(255).supply(player) == AttachmentSample.Result.INVALID,
				"reject unknown code");
		helper.assertTrue(bag.getItem(35).isEmpty(), "invalid code must not fill the spare slot");
		helper.assertTrue(sample.supply(player) == AttachmentSample.Result.GRANTED, "use last slot");
		helper.assertTrue(bag.getItem(35).is(G2Items.SCOPE) && bag.getItem(35).getCount() == 1
				&& AttachmentInstall.hasDefaultComponents(bag.getItem(35)), "one default optic");
		helper.succeed();
	}

	// ---- budget -----------------------------------------------------------

	/**
	 * A flood inside one window: four requests reach the API, the fifth is dropped
	 * without a reply packet. The first four are refusals by the API, which is the
	 * point — the budget is spent <em>before</em> the work, so a client cannot make
	 * the server do anything by repeating a request it knows will fail.
	 */
	@GameTest(maxTicks = 40)
	public void aFloodIsThrottledWithoutSideEffects(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		GunState gun = equip(player, WeaponLoadout.MAIN_FIRST, bareGun());
		RemovePayload payload = removePayload(WeaponLoadout.MAIN_FIRST, gun.id(),
				AttachmentSlot.MUZZLE);

		for (int i = 0; i < 4; i++) {
			expect(helper, NO_ATTACHMENT, AttachmentNetwork.applyRemove(player, payload),
					"request " + i + " must pass the budget and reach the API");
		}
		int reported = overlayTexts(player).size();
		helper.assertTrue(reported == 4,
				"each request that reached the API must report once, reported " + reported);

		expect(helper, THROTTLED, AttachmentNetwork.applyRemove(player, payload),
				"the fifth request in one window must be throttled");
		helper.assertTrue(overlayTexts(player).isEmpty(),
				"a throttled request must not write a reply packet");
		helper.assertTrue(WeaponAttachments.of(Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST))
				.isEmpty(), "a throttled request must not touch the gun");
		helper.succeed();
	}
}
