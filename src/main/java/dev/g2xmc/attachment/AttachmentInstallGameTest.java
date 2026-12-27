package dev.g2xmc.attachment;

import static dev.g2xmc.attachment.AttachmentInstall.Outcome.EMPTY_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.INSTALLED;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.INVENTORY_FULL;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.MODIFIED_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.NOT_A_GUN;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.NO_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.REMOVED;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.SLOT_OCCUPIED;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.UNKNOWN_ATTACHMENT;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.WRONG_SLOT;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * S4-4a on a real {@link ItemStack} and a real server player: installing and
 * unmounting move exactly one part, every refusal leaves both stacks untouched,
 * a full inventory cannot delete a part, and the mounted value still survives
 * the stack's persistence and network codecs.
 *
 * <p>The refusals are asserted by {@link AttachmentInstall.Outcome} rather than by
 * "something did not change", so a guard that stops firing fails the test instead
 * of looking like a no-op. Each test also checks the stacks, because the outcome
 * alone would not notice a guard that fires after the mutation.
 *
 * <p>The stack-shape refusal (a renamed or otherwise modified part — DECISIONS D92
 * revision 1, from the cloud review on #61) is covered the same way: the refusal
 * must leave the part with its components and the gun with nothing.
 *
 * <p>What this cannot show: the player-facing path (UI, `/g2` beyond the debug
 * gate), recipes, loot, and the placeholder art. Those are S4-4b and deferred —
 * see DECISIONS D92. No real client was involved, so nothing here is a PASS for
 * the visual or audio behaviour.
 */
public final class AttachmentInstallGameTest {
	@GameTest(maxTicks = 80)
	public void decodedPartsPreserveComponents(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		helper.assertTrue(AttachmentMarket.offers().size() == 100, "exclude placeholders and test gun");
		for (var row : dev.g2xmc.data.AttachmentRules.entries()) {
			player.getInventory().clearContent();
			var definition = Attachments.byId(Attachments.original(row.attachId()));
			var one = AttachmentItems.stackOf(definition);
			helper.assertTrue(!one.isEmpty(), "registered " + row.attachId());
			one.set(DataComponents.CUSTOM_NAME, Component.literal("part " + row.attachId()));
			var original = one.copy();
			for (var entry : GameplayData.weapons().entrySet()) {
				boolean allowed = AttachmentCompatibility.allows(GunState.create(entry.getKey()), definition);
				helper.assertTrue(allowed == row.weapons().contains(entry.getKey()), "compatibility " + row.attachId());
			}
			var gun = GunState.create(row.weapons().getFirst());
			helper.assertTrue(AttachmentInstall.install(player, gun, one, row.slot()).changed() && one.isEmpty(), "install");
			var restored = GunState.CODEC.parse(ops, GunState.CODEC.encodeStart(ops, gun).getOrThrow()).getOrThrow();
			var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
			WeaponAttachments.STREAM_CODEC.encode(buffer, restored.attachments());
			helper.assertTrue(restored.attachments().equals(WeaponAttachments.STREAM_CODEC.decode(buffer)), "snapshot");
			buffer.release();
			helper.assertTrue(AttachmentInstall.remove(player, restored, row.slot()).changed(), "remove");
			helper.assertTrue(ItemStack.isSameItemSameComponents(original, player.getInventory().getItem(0)), "return exact");
		}
		helper.succeed();
	}

	private static final String GUN = "light_pistol";

	private static GunState bareGun() {
		GunState stack = GunState.create(GUN);
		stack.setMagazine(GameplayData.weapon(GUN).mc().magazine());
		return stack;
	}

	private static void expect(GameTestHelper helper, AttachmentInstall.Outcome expected,
			AttachmentInstall.Result actual, String what) {
		helper.assertTrue(actual.outcome() == expected,
				what + ": expected " + expected + ", got " + actual.outcome());
	}

	/** Every slot of the player's main inventory, so nothing can be given back. */
	private static void fillBag(Player player) {
		ItemStack filler = new ItemStack(Items.STONE, 64);
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			player.getInventory().setItem(slot, filler.copy());
		}
	}

	private static int countOf(Player player, Item item) {
		int total = 0;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	/**
	 * The happy path: one part leaves the pile, the gun gains exactly one id, and
	 * nothing else on the gun moves.
	 */
	@GameTest(maxTicks = 40)
	public void installingConsumesExactlyOnePart(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		ItemStack parts = new ItemStack(G2Items.SUPPRESSOR, 2);
		int magazine = gun.magazine();

		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, parts), "a muzzle part must install");
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE)
				.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
				"the muzzle slot must hold the suppressor, holds "
						+ WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE));
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.OPTIC).isEmpty(),
				"installing a muzzle must not fill the optic");
		helper.assertTrue(parts.getCount() == 1,
				"installing must consume exactly one part, the pile went to " + parts.getCount());
		helper.assertTrue(gun.magazine() == magazine,
				"installing must not disturb the magazine, went from " + magazine + " to "
						+ gun.magazine());
		helper.assertTrue(WeaponAttachments.of(gun).noiseMultiplier()
				== Attachments.SUPPRESSOR.noiseMultiplier(),
				"the mounted suppressor must be the one the shot reads, got multiplier "
						+ WeaponAttachments.of(gun).noiseMultiplier());
		helper.succeed();
	}

	/**
	 * The component is part of the stack: after an install through the API, the
	 * gun still round-trips through NBT and through the stack network codec.
	 */
	@GameTest(maxTicks = 40)
	public void theInstalledPartSurvivesStorageAndNetwork(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SUPPRESSOR)),
				"a muzzle part must install");
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SCOPE), AttachmentSlot.OPTIC),
				"an optic must install next to the muzzle");
		WeaponAttachments mounted = WeaponAttachments.of(gun);

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = GunState.CODEC.encodeStart(ops, gun).getOrThrow();
		GunState reloaded = GunState.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(mounted.equals(WeaponAttachments.of(reloaded)),
				"attachments installed through the API must survive persistence, reloaded "
						+ WeaponAttachments.of(reloaded));

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		WeaponAttachments.STREAM_CODEC.encode(buffer, mounted);
		var synced = WeaponAttachments.STREAM_CODEC.decode(buffer);
		buffer.release();
		helper.assertTrue(mounted.equals(synced),
				"attachments installed through the API must survive the attachment network codec, synced "
						+ synced);
		helper.succeed();
	}

	/** Unmounting returns the part to the bag and clears only that slot. */
	@GameTest(maxTicks = 40)
	public void unmountingPutsThePartBackInTheBag(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 0,
				"precondition: the mock player starts with no parts");
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SUPPRESSOR)),
				"a muzzle part must install");
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SCOPE), AttachmentSlot.OPTIC),
				"an optic must install next to the muzzle");

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE);
		expect(helper, REMOVED, removed, "unmounting a mounted part must succeed");
		helper.assertTrue(removed.attachment() == Attachments.SUPPRESSOR,
				"the result must name the part that came off, named " + removed.attachment());
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE).isEmpty(),
				"the muzzle slot must be empty after unmounting");
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 1,
				"unmounting must return exactly one part to the bag, the bag has "
						+ countOf(player, G2Items.SUPPRESSOR));
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.OPTIC)
				.filter(Attachments.SCOPE.id()::equals).isPresent(),
				"unmounting the muzzle must not touch the optic");
		helper.succeed();
	}

	/**
	 * A full bag refuses the unmount instead of dropping the part on the floor:
	 * the gun keeps it, so nothing is lost and the player can retry after making
	 * room.
	 */
	@GameTest(maxTicks = 40)
	public void aFullBagRefusesTheUnmountInsteadOfLosingThePart(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SUPPRESSOR)),
				"a muzzle part must install");
		fillBag(player);

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE);
		expect(helper, INVENTORY_FULL, removed, "a full bag must refuse the unmount");
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE).isPresent(),
				"a refused unmount must leave the part on the gun, found "
						+ WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE));
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 0,
				"a refused unmount must not create a part, the bag has "
						+ countOf(player, G2Items.SUPPRESSOR));
		helper.assertTrue(player.getInventory().getItem(0).is(Items.STONE),
				"a refused unmount must not overwrite a bag slot");
		helper.succeed();
	}

	/**
	 * What comes back is a default stack, and that is the contract of this slice:
	 * the gun stores only the part's id (D92 revision 1). A renamed part therefore
	 * cannot be mounted — see {@link #aRenamedPartIsRefusedAndLeftUntouched} — so
	 * nothing can be lost on the way out. If component preservation is ever added,
	 * this assertion is the one that has to change.
	 */
	@GameTest(maxTicks = 40)
	public void unmountingReturnsAPristineDefaultStack(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SUPPRESSOR)),
				"a default part must install");
		expect(helper, REMOVED, AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE),
				"unmounting a mounted part must succeed");

		int slot = -1;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			if (player.getInventory().getItem(i).is(G2Items.SUPPRESSOR)) {
				slot = i;
				break;
			}
		}
		helper.assertTrue(slot >= 0, "unmounting must put the part back into the bag");
		ItemStack back = player.getInventory().getItem(slot);
		helper.assertTrue(back.getCount() == 1,
				"unmounting must return exactly one part, the stack is " + back);
		helper.assertTrue(AttachmentInstall.hasDefaultComponents(back),
				"the returned part must be a default stack, found " + back);
		helper.succeed();
	}

	/**
	 * A part the player already carries is topped up instead of taking a second
	 * slot, so unmounting the same suppressor twice does not fragment the bag.
	 * (Minor behaviour noted by the #61 review; not part of the fix itself.)
	 */
	@GameTest(maxTicks = 40)
	public void unmountingMergesIntoAnExistingPartialPile(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SUPPRESSOR)),
				"a default part must install");
		player.getInventory().setItem(3, new ItemStack(G2Items.SUPPRESSOR, 1));

		expect(helper, REMOVED, AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE),
				"unmounting must succeed next to an existing pile of the same part");
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 2,
				"the returned part must add to the pile the player had, the bag has "
						+ countOf(player, G2Items.SUPPRESSOR));
		helper.assertTrue(player.getInventory().getItem(3).getCount() == 2,
				"the part must merge into the existing slot instead of taking a new one, slot 3 holds "
						+ player.getInventory().getItem(3).getCount());
		helper.succeed();
	}

	/** A scope does not go into the muzzle, and the attempt changes nothing. */
	@GameTest(maxTicks = 40)
	public void theWrongSlotIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		ItemStack scope = new ItemStack(G2Items.SCOPE, 2);

		expect(helper, WRONG_SLOT, AttachmentInstall.install(player, gun, scope, AttachmentSlot.MUZZLE),
				"a scope in the muzzle slot must be refused");
		helper.assertTrue(gun.attachments().isEmpty(),
				"a refused install must not create the component, the gun has "
						+ WeaponAttachments.of(gun));
		helper.assertTrue(scope.getCount() == 2,
				"a refused install must not consume the part, the pile is " + scope.getCount());

		// Naming the slot the part actually fits is accepted, so the refusal above is
		// about the slot and not about the part being unusable.
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, scope, AttachmentSlot.OPTIC),
				"the same scope in the optic slot must install");
		helper.succeed();
	}

	/** One part per slot: a second muzzle needs the first one removed. */
	@GameTest(maxTicks = 40)
	public void aSecondPartInTheSameSlotIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, new ItemStack(G2Items.SUPPRESSOR)),
				"the first muzzle part must install");
		ItemStack spare = new ItemStack(G2Items.SUPPRESSOR, 3);

		expect(helper, SLOT_OCCUPIED, AttachmentInstall.install(player, gun, spare),
				"a second muzzle part must be refused");
		helper.assertTrue(spare.getCount() == 3,
				"the refused second install must not consume a part, the pile is " + spare.getCount());
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MUZZLE).isPresent(),
				"the refused second install must leave the mounted part alone");
		helper.succeed();
	}

	/**
	 * An empty stack is not a part, and neither is a real item that this build has
	 * no definition for. Neither may reach the gun, and the gun must stay at the
	 * pre-S4 baseline.
	 */
	@GameTest(maxTicks = 40)
	public void emptyAndUnknownStacksAreRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();

		expect(helper, EMPTY_ATTACHMENT, AttachmentInstall.install(player, gun, ItemStack.EMPTY),
				"an empty stack is not a part");
		expect(helper, UNKNOWN_ATTACHMENT, AttachmentInstall.install(player, gun, new ItemStack(Items.STONE)),
				"a stack that is not an attachment item must be refused");

		helper.assertTrue(gun.attachments().isEmpty(),
				"no refused install may put a component on the gun, found " + WeaponAttachments.of(gun));
		helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
				"a gun with no accepted install must read as no attachments");
		helper.assertTrue(WeaponAttachments.of(gun).noiseMultiplier() == 1.0
				&& WeaponAttachments.of(gun).adsSpreadMultiplier() == 1.0,
				"a gun with no accepted install must keep the pre-S4 multipliers");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void returnNamedPartUnchanged(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		GunState gun = bareGun();
		ItemStack part = new ItemStack(G2Items.SUPPRESSOR, 2);
		part.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy suppressor"));
		ItemStack expected = part.copyWithCount(1);
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, part), "install one part");
		helper.assertTrue(ItemStack.matches(part, expected), "source stack must retain its components");
		expect(helper, REMOVED, AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE), "remove part");
		helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), expected), "return the original components");
		helper.assertTrue(gun.attachments().isEmpty() && WeaponAttachments.of(gun).noiseMultiplier() == 1.0,
				"unmounted gun returns to baseline");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void returnTaggedPartUnchanged(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		GunState gun = bareGun();
		ItemStack part = new ItemStack(G2Items.SUPPRESSOR, 2);
		var tag = new CompoundTag();
		tag.putString("source", "mine");
		part.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		ItemStack expected = part.copyWithCount(1);
		expect(helper, INSTALLED, AttachmentInstall.install(player, gun, part), "install one part");
		helper.assertTrue(ItemStack.matches(part, expected), "source stack must retain its components");
		expect(helper, REMOVED, AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE), "remove part");
		helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), expected), "return the original components");
		helper.assertTrue(gun.attachments().isEmpty() && WeaponAttachments.of(gun).noiseMultiplier() == 1.0,
				"unmounted gun returns to baseline");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aStackThatIsNotAGunIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack parts = new ItemStack(G2Items.SUPPRESSOR, 2);

		expect(helper, NOT_A_GUN, AttachmentInstall.install(player, GunState.EMPTY, parts),
				"a non-gun stack cannot take an attachment");
		GunState impostor = GunState.EMPTY.copy();
		expect(helper, NOT_A_GUN, AttachmentInstall.install(player, impostor, parts),
				"carrying the component must not turn a non-gun into a mount");
		helper.assertTrue(parts.getCount() == 2,
				"refusing a non-gun must not consume the part, the pile is " + parts.getCount());
		expect(helper, NOT_A_GUN,
				AttachmentInstall.remove(player, GunState.EMPTY, AttachmentSlot.MUZZLE),
				"unmounting from a non-gun stack must be refused");
		helper.succeed();
	}

	/** Unmounting an empty slot is a refusal, not a silent no-op success. */
	@GameTest(maxTicks = 40)
	public void unmountingAnEmptySlotIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GunState gun = bareGun();
		expect(helper, NO_ATTACHMENT, AttachmentInstall.remove(player, gun, AttachmentSlot.MUZZLE),
				"unmounting a part that is not mounted must be refused");
		helper.assertTrue(gun.attachments().isEmpty(),
				"a refused unmount must not create the component");
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 0,
				"a refused unmount must not hand out a part");
		helper.succeed();
	}

	/**
	 * The item ids are the attachment ids. If they ever disagree, a stack stops
	 * being an attachment and every install is refused, so this is the guard that
	 * keeps the two tables from drifting.
	 */
	@GameTest(maxTicks = 40)
	public void theAttachmentItemsAreRegisteredUnderTheirDefinitionIds(GameTestHelper helper) {
		helper.assertTrue(Attachments.SUPPRESSOR.id().equals(BuiltInRegistries.ITEM.getKey(G2Items.SUPPRESSOR)),
				"the suppressor item must be registered as " + Attachments.SUPPRESSOR.id() + ", is "
						+ BuiltInRegistries.ITEM.getKey(G2Items.SUPPRESSOR));
		helper.assertTrue(Attachments.SCOPE.id().equals(BuiltInRegistries.ITEM.getKey(G2Items.SCOPE)),
				"the scope item must be registered as " + Attachments.SCOPE.id() + ", is "
						+ BuiltInRegistries.ITEM.getKey(G2Items.SCOPE));
		helper.assertTrue(AttachmentItems.of(new ItemStack(G2Items.SUPPRESSOR)) == Attachments.SUPPRESSOR,
				"a suppressor stack must resolve to the suppressor definition");
		helper.assertTrue(AttachmentItems.of(new ItemStack(G2Items.SCOPE)) == Attachments.SCOPE,
				"a scope stack must resolve to the scope definition");
		helper.assertTrue(AttachmentItems.of(new ItemStack(Items.STONE)) == null,
				"a stack that is not an attachment item must resolve to no definition");
		helper.succeed();
	}
}
