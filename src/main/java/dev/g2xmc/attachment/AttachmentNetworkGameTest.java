package dev.g2xmc.attachment;

import net.minecraft.server.permissions.Permissions;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.DENIED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.EMPTY_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.INSTALLED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.MALFORMED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.MODIFIED_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.NO_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.NOT_A_GUN;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.REMOVED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.THROTTLED;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.UNKNOWN_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentNetwork.Reply.WRONG_SLOT;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.attachment.AttachmentNetwork.InstallPayload;
import dev.g2xmc.attachment.AttachmentNetwork.RemovePayload;
import dev.g2xmc.attachment.AttachmentNetwork.Reply;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * S4-4b-1 on a real server player: the intents travel as positions only, the
 * server resolves both stacks itself, every forged or mismatched position is
 * refused without a side effect, the entry is closed unless the server opted in
 * <em>and</em> the player is an operator, and a flood is throttled.
 *
 * <p><b>Why some tests call {@code applyInstall} instead of the receiver.</b> A
 * {@code GameTestHelper} player never holds {@code commands/gamemaster}, so the
 * gate can only ever refuse it — which is exactly what
 * {@link #theC2SEntryIsClosedByDefaultAndNeverOpensForANormalPlayer} asserts
 * through the real entry point. The layers <em>below</em> the gate (shape, budget,
 * resolution, install, reply) are therefore driven directly, and both halves of
 * the entry point are covered. Removing the gate makes the ordinary-player test
 * install instead of refusing, which is the reverse-verification recorded in
 * DECISIONS D93.
 *
 * <p>What this cannot show: the screen, the acquisition route, the client's
 * rendering of a mounted part, and anything on a real client or a second player.
 * Those are deferred with the UI; no test here is a PASS for live behaviour.
 */
public final class AttachmentNetworkGameTest {
	private static final String GUN = "light_pistol";

	private static ItemStack bareGun() {
		ItemStack stack = new ItemStack(G2Items.LIGHT_PISTOL);
		stack.set(G2Components.MAGAZINE, GameplayData.weapon(GUN).mc().magazine());
		return stack;
	}

	/**
	 * A fresh mock player with a clean budget.
	 *
	 * <p>The budget is process-global and keyed by UUID; clearing it keeps one test
	 * from spending another's quota if the harness ever reuses an id.
	 */
	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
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

	private static InstallPayload installPayload(WeaponSource source, int weaponSlot, int partSlot,
			AttachmentSlot slot) {
		return new InstallPayload(source.code(), weaponSlot, partSlot, slot.code());
	}

	private static RemovePayload removePayload(WeaponSource source, int weaponSlot, AttachmentSlot slot) {
		return new RemovePayload(source.code(), weaponSlot, slot.code());
	}

	private static void expect(GameTestHelper helper, Reply expected, Reply actual, String what) {
		helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
	}

	// ---- the normal path, with the server resolving both stacks -----------

	/**
	 * A hotbar gun and a part in the main inventory: the server reads both stacks
	 * from its own inventory, mounts exactly one part and reports one success.
	 */
	@GameTest(maxTicks = 40)
	public void anInventoryGunAndPartAreResolvedByTheServer(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 2));

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 9,
						AttachmentSlot.MUZZLE)),
				"a well-formed intent must install the part the server found");
		helper.assertTrue(WeaponAttachments.of(player.getInventory().getItem(0)).get(AttachmentSlot.MUZZLE)
				.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
				"the server must mount the suppressor on the stack in slot 0, holds "
						+ WeaponAttachments.of(player.getInventory().getItem(0)).get(AttachmentSlot.MUZZLE));
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"installing must consume exactly one part, the pile went to "
						+ player.getInventory().getItem(9).getCount());
		helper.assertTrue(WeaponAttachments.of(player.getInventory().getItem(0)).get(AttachmentSlot.OPTIC)
				.isEmpty(), "installing a muzzle must not fill the optic");
		helper.assertTrue(WeaponAttachments.of(player.getInventory().getItem(0)).noiseMultiplier()
				== Attachments.SUPPRESSOR.noiseMultiplier(),
				"the mounted part must be the one the shot reads");
		helper.assertTrue(overlayTexts(player).contains("g2xmc.attachment.installed"),
				"a successful install must report to the client");
		helper.succeed();
	}

	/**
	 * A combat weapon slot gun: the stack lives in the player profile, not in the
	 * inventory, so this is the case that proves the write-back and the resync.
	 */
	@GameTest(maxTicks = 40)
	public void installingOnAWeaponSlotGunWritesItBackToTheProfile(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack gun = bareGun();
		Profiles.get(player).loadout = Profiles.get(player).loadout.with(WeaponLoadout.MAIN_FIRST, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.LOADOUT,
						WeaponLoadout.MAIN_FIRST, 9, AttachmentSlot.MUZZLE)),
				"a gun in a combat weapon slot must accept a part");
		ItemStack stored = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
		helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE)
				.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
				"the profile must keep the mounted part, holds "
						+ WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE));
		helper.assertTrue(stored.getOrDefault(G2Components.MAGAZINE, -1)
				== GameplayData.weapon(GUN).mc().magazine(),
				"writing the loadout back must not disturb the magazine");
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
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 9,
						AttachmentSlot.MUZZLE)), "the part must mount first");
		expect(helper, REMOVED,
				AttachmentNetwork.applyRemove(player, removePayload(WeaponSource.INVENTORY, 0,
						AttachmentSlot.MUZZLE)), "unmounting a mounted part must succeed");

		WeaponAttachments now = WeaponAttachments.of(player.getInventory().getItem(0));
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

	// ---- forged / mismatched positions -----------------------------------

	/**
	 * The core of the review P3 point: the client names a position, not a stack.
	 * An empty position is an empty stack on the server, so nothing can be
	 * installed by claiming otherwise.
	 */
	@GameTest(maxTicks = 40)
	public void aForgedGunPositionIsRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		expect(helper, NOT_A_GUN,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 9,
						AttachmentSlot.MUZZLE)),
				"an empty inventory position is not a gun");
		expect(helper, NOT_A_GUN,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.LOADOUT, 3, 9,
						AttachmentSlot.MUZZLE)),
				"an empty combat weapon slot is not a gun either");
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"a refused install must not consume the part");
		helper.succeed();
	}

	/** A part index that holds something else (or nothing) is never trusted. */
	@GameTest(maxTicks = 40)
	public void aForgedPartPositionIsRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		player.getInventory().setItem(20, new ItemStack(Items.STONE, 3));

		expect(helper, EMPTY_ATTACHMENT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 10,
						AttachmentSlot.MUZZLE)),
				"an empty part slot must be refused");
		expect(helper, UNKNOWN_ATTACHMENT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 20,
						AttachmentSlot.MUZZLE)),
				"a stone stack is not an attachment this build knows");
		helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
				"a refused install must leave the gun bare, holds " + WeaponAttachments.of(gun));
		helper.assertTrue(player.getInventory().getItem(20).getCount() == 3,
				"a refused install must not consume the stack the client pointed at");
		helper.succeed();
	}

	/** The part must fit the slot the client named, not the slot it wants. */
	@GameTest(maxTicks = 40)
	public void aSlotMismatchIsRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SCOPE, 1));

		expect(helper, WRONG_SLOT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 9,
						AttachmentSlot.MUZZLE)),
				"a scope must not go into the muzzle");
		helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
				"a slot mismatch must leave the gun bare, holds " + WeaponAttachments.of(gun));
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"a slot mismatch must not consume the part");
		expect(helper, NO_ATTACHMENT,
				AttachmentNetwork.applyRemove(player, removePayload(WeaponSource.INVENTORY, 0,
						AttachmentSlot.MUZZLE)),
				"nothing is mounted, so a remove must be refused as well");
		helper.succeed();
	}

	/**
	 * The intent is well formed and the position is legal; what the server resolves
	 * is not. A part carrying components of its own cannot survive the id-only
	 * round trip (#64, D92 revision 1), so the API refuses it — and the network
	 * layer must report <em>that</em> refusal as its own reply instead of folding it
	 * into "unknown part" or, worse, letting it through. Nothing is consumed and the
	 * name stays on the pile.
	 */
	@GameTest(maxTicks = 40)
	public void aModifiedPartIsRefusedWithItsOwnReply(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		ItemStack named = new ItemStack(G2Items.SUPPRESSOR, 1);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy suppressor"));
		player.getInventory().setItem(9, named);

		expect(helper, MODIFIED_ATTACHMENT,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 9,
						AttachmentSlot.MUZZLE)),
				"a part with a component of its own must be refused, not mounted");
		helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
				"a refused modified part must leave the gun bare, holds "
						+ WeaponAttachments.of(gun));
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"a refused modified part must not be consumed, the pile is "
						+ player.getInventory().getItem(9).getCount());
		helper.assertTrue(player.getInventory().getItem(9).has(DataComponents.CUSTOM_NAME),
				"a refused modified part must keep the component that got it refused");
		helper.assertTrue(overlayTexts(player).contains("g2xmc.attachment.modified_attachment"),
				"the player must be told which refusal fired, not just that something failed");
		helper.succeed();
	}

	/**
	 * Out-of-range indices are malformed, not "clamped": they are refused before
	 * the budget token, so a client sending garbage cannot spend the operator's
	 * quota — and a valid intent still works afterwards.
	 */
	@GameTest(maxTicks = 40)
	public void anOutOfRangeIndexIsMalformedAndCostsNoToken(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));

		int[][] forged = {
				// { weaponSource, weaponSlot, partSlot, attachmentSlot }
				{ 2, 0, 9, AttachmentSlot.MUZZLE.code() },                          // unknown source
				{ WeaponSource.INVENTORY.code(), Inventory.INVENTORY_SIZE, 9,
						AttachmentSlot.MUZZLE.code() },                             // past the bag
				{ WeaponSource.LOADOUT.code(), WeaponLoadout.SIZE, 9,
						AttachmentSlot.MUZZLE.code() },                             // past the loadout
				{ WeaponSource.INVENTORY.code(), 0, Inventory.INVENTORY_SIZE,
						AttachmentSlot.MUZZLE.code() },                             // part past the bag
				{ WeaponSource.INVENTORY.code(), 0, 0, AttachmentSlot.MUZZLE.code() }, // gun == part
				{ WeaponSource.INVENTORY.code(), 0, 9, 8 },                         // unknown slot code
				{ 255, 255, 255, 255 }                                              // every byte maxed
		};
		for (int[] values : forged) {
			InstallPayload payload = new InstallPayload(values[0], values[1], values[2], values[3]);
			helper.assertTrue(!payload.valid(), "the codec must mark " + payload + " malformed");
			expect(helper, MALFORMED, AttachmentNetwork.applyInstall(player, payload),
					"a malformed intent must be refused as malformed");
		}
		// Seven malformed intents, and the quota is untouched: the channel is only
		// four requests per window, so a spent token would already show here.
		expect(helper, INSTALLED,
				AttachmentNetwork.applyInstall(player, installPayload(WeaponSource.INVENTORY, 0, 9,
						AttachmentSlot.MUZZLE)),
				"malformed intents must not spend the budget");
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE).isPresent(),
				"the valid intent after the flood must still install");
		helper.succeed();
	}

	// ---- entry gate -------------------------------------------------------

	/**
	 * The gate, through the real receiver entry point: unset means closed, and the
	 * opt-in flag alone is not enough — a player without
	 * {@code commands/gamemaster} is still refused, with nothing changed and
	 * nothing sent back.
	 */
	/**
	 * The gate, through the real receiver entry point: unset means ordinary
	 * players are allowed, while the operator sample supply stays closed to them;
	 * an explicit {@code false} closes install/remove silently.
	 */
	@GameTest(maxTicks = 40)
	public void theC2SEntryOpensForOrdinaryPlayersByDefaultAndClosesOnExplicitOptOut(GameTestHelper helper) {
		ServerPlayer player = MockConnection.survival(helper);
		RequestBudget.clear(player.getUUID());
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));
		InstallPayload install = installPayload(WeaponSource.INVENTORY, 0, 9, AttachmentSlot.MUZZLE);
		RemovePayload remove = removePayload(WeaponSource.INVENTORY, 0, AttachmentSlot.MUZZLE);
		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"a GameTest player holds no commands/gamemaster");
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"an unset property must leave the C2S entry available by default");
			helper.assertTrue(AttachmentNetwork.clientEntryAllowed(player),
					"an ordinary player must be allowed by default");
			expect(helper, INSTALLED, AttachmentNetwork.requestInstall(player, install),
					"the ordinary player install intent must reach the API");
			helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE)
							.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
					"the ordinary install must mount the server-owned part");
			expect(helper, REMOVED, AttachmentNetwork.requestRemove(player, remove),
					"the ordinary player remove intent must reach the API");
			List<String> replies = overlayTexts(player);
			helper.assertTrue(replies.contains("g2xmc.attachment.installed")
							&& replies.contains("g2xmc.attachment.removed"),
					"successful ordinary requests must report, sent " + replies);

			player.getInventory().setItem(9, new ItemStack(G2Items.SUPPRESSOR, 1));
			var sample = new AttachmentSample(AttachmentSlot.OPTIC.code());
			helper.assertTrue(sample.request(player) == AttachmentSample.Result.DENIED,
					"the operator sample supply must stay closed for an ordinary player");
			int scopes = 0;
			for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
				if (player.getInventory().getItem(slot).is(G2Items.SCOPE)) scopes++;
			}
			helper.assertTrue(scopes == 0, "a denied sample request must not grant an optic");
			helper.assertTrue(overlayTexts(player).isEmpty(),
					"a denied sample request must stay silent");

			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "false");
			helper.assertFalse(AttachmentNetwork.entryEnabled(),
					"explicit false must switch the entry off");
			helper.assertFalse(AttachmentNetwork.clientEntryAllowed(player),
					"explicit false must close the entry for an ordinary player");
			expect(helper, DENIED, AttachmentNetwork.requestInstall(player, install),
					"an explicit opt-out must refuse the install intent");
			expect(helper, DENIED, AttachmentNetwork.requestRemove(player, remove),
					"an explicit opt-out must refuse the remove intent");
			helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
					"a denied intent must not touch the gun, holds " + WeaponAttachments.of(gun));
			helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
					"a denied intent must not consume the part");
			helper.assertTrue(overlayTexts(player).isEmpty(),
					"a denied intent must stay silent, sent " + overlayTexts(player));
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
			player.disconnect();
			helper.getLevel().getServer().getPlayerList().remove(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void testSuppliesSyncOneDefaultPartAndUseTheExistingInstallPath(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		Inventory bag = player.getInventory();
		bag.setItem(0, bareGun());
		player.containerMenu.broadcastChanges();
		MockConnection.drainOutbound(player);
		var sample = new AttachmentSample(AttachmentSlot.MUZZLE.code());
		helper.assertTrue(sample.supply(player) == AttachmentSample.Result.GRANTED, "sample must be granted");
		ItemStack one = bag.getItem(1);
		helper.assertTrue(one.is(G2Items.SUPPRESSOR) && one.getCount() == 1
				&& AttachmentInstall.hasDefaultComponents(one), "one default part in the first free slot");
		helper.assertTrue(MockConnection.drainOutbound(player).stream()
				.anyMatch(ClientboundContainerSetSlotPacket.class::isInstance), "inventory sync packet missing");
		helper.assertTrue(sample.supply(player) == AttachmentSample.Result.PRESENT, "no duplicate spare");
		helper.assertTrue(one.getCount() == 1 && bag.getItem(2).isEmpty(), "no growth and no extra stack");
		expect(helper, INSTALLED, AttachmentNetwork.applyInstall(player, installPayload(
				WeaponSource.INVENTORY, 0, 1, AttachmentSlot.MUZZLE)), "install the supplied part");
		helper.assertTrue(bag.getItem(1).isEmpty(), "installation consumes the sample");
		expect(helper, REMOVED, AttachmentNetwork.applyRemove(player, removePayload(
				WeaponSource.INVENTORY, 0, AttachmentSlot.MUZZLE)), "return the same part");
		helper.assertTrue(bag.getItem(1).is(G2Items.SUPPRESSOR) && bag.getItem(1).getCount() == 1,
				"removal must return precisely one sample");
		helper.assertTrue(new AttachmentSample(AttachmentSlot.OPTIC.code()).supply(player)
				== AttachmentSample.Result.THROTTLED, "sample and D93 share four requests per window");
		helper.assertTrue(bag.getItem(2).isEmpty(), "throttled request must not write");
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
		ItemStack gun = bareGun();
		player.getInventory().setItem(0, gun);
		RemovePayload payload = removePayload(WeaponSource.INVENTORY, 0, AttachmentSlot.MUZZLE);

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
		helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
				"a throttled request must not touch the gun");
		helper.succeed();
	}
}
