package dev.g2xmc.equipment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.player.BackpackStorage;
import dev.g2xmc.combat.CombatState;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** WP4 12-slot GearMenu GameTest with real administrator clicks and persistent GearSlots checks. */
public final class GearMenuGameTest {
	private static final int BACKPACK_START = 12;
	private static final int BACKPACK_SIZE = Inventory.INVENTORY_SIZE;
	private static final int[] CUSTOM_ITEMS = { 1, 53, 468, 422, 598, 168, 112, 296 };
	private static final int[] GEAR_TO_CUSTOM = { 0, 1, 5, 6, -1, -1, 7, -1, 3, 2, -1, 4 };
	private static final EquipmentSlot[] GEAR_TO_VANILLA = {
			null, null, null, null,
			EquipmentSlot.HEAD, EquipmentSlot.FEET, null, EquipmentSlot.CHEST,
			null, null, EquipmentSlot.LEGS, null
	};
	private static final EquipmentSlot[] VANILLA_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.FEET, EquipmentSlot.CHEST, EquipmentSlot.LEGS
	};

	private static Item catalogue(GameTestHelper helper, int globalId) {
		Item item = G2Items.catalogueItem(globalId);
		helper.assertTrue(item != null, "catalogue item " + globalId + " must be registered");
		return item;
	}

	private static void clearVanilla(ServerPlayer player) {
		player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
	}

	private static ServerPlayer joinPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		clearVanilla(player);
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
		return player;
	}

	private static ServerPlayer joinAdmin(GameTestHelper helper, String name) {
		ServerPlayer player = joinPlayer(helper, name);
		helper.getLevel().getServer().getPlayerList().op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
				"administrator fixture must hold commands/gamemaster");
		return player;
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		try {
			playerList.deop(player.nameAndId());
		} finally {
			player.closeContainer();
			player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
			player.getInventory().clearContent();
			clearVanilla(player);
			player.disconnect();
			playerList.remove(player);
		}
	}

	private static int findBackpackSlot(GearMenu menu, int inventoryIndex) {
		for (int slot = BACKPACK_START; slot < BACKPACK_START + BACKPACK_SIZE; slot++) {
			if (menu.getSlot(slot).getContainerSlot() == inventoryIndex) {
				return slot;
			}
		}
		return -1;
	}

	private static GearMenu open(GameTestHelper helper, ServerPlayer player) {
		helper.assertTrue(GearMenu.openFor(player), "administrator must open GearMenu");
		helper.assertTrue(player.containerMenu instanceof GearMenu,
				"openFor must install GearMenu into containerMenu");
		GearMenu menu = (GearMenu) player.containerMenu;
		helper.assertTrue(menu.stillValid(player), "opened GearMenu must remain valid");
		for (int inventoryIndex = 0; inventoryIndex < BACKPACK_SIZE; inventoryIndex++) {
			helper.assertTrue(findBackpackSlot(menu, inventoryIndex) >= BACKPACK_START,
					"backpack index " + inventoryIndex + " must start at menu slot " + BACKPACK_START);
		}
		return menu;
	}

	private static void clickPlace(GameTestHelper helper, GearMenu menu, ServerPlayer player,
			int inventoryIndex, int gearSlot, Item item) {
		clickPlaceStack(helper, menu, player, inventoryIndex, gearSlot, new ItemStack(item), item);
	}

	private static void clickPlaceStack(GameTestHelper helper, GearMenu menu, ServerPlayer player,
			int inventoryIndex, int gearSlot, ItemStack stack, Item expected) {
		player.getInventory().setItem(inventoryIndex, stack);
		int source = findBackpackSlot(menu, inventoryIndex);
		helper.assertTrue(source >= BACKPACK_START,
				"missing backpack menu slot for inventory index " + inventoryIndex);
		menu.clicked(source, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().is(expected) && menu.getCarried().getCount() == 1,
				"clicking backpack source must pick up exactly one " + expected);
		menu.clicked(gearSlot, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty(),
				"placing " + expected + " into gear slot " + gearSlot + " must empty the cursor");
		helper.assertTrue(menu.getSlot(gearSlot).getItem().is(expected)
						&& menu.getSlot(gearSlot).getItem().getCount() == 1,
				"gear menu slot " + gearSlot + " must display " + expected);
		helper.assertTrue(player.getInventory().getItem(inventoryIndex).isEmpty(),
				"source backpack slot must be empty after placing " + expected);
	}

	private static void quickPlace(GameTestHelper helper, GearMenu menu, ServerPlayer player,
			int inventoryIndex, int gearSlot, Item item) {
		player.getInventory().setItem(inventoryIndex, new ItemStack(item));
		int source = findBackpackSlot(menu, inventoryIndex);
		helper.assertTrue(source >= BACKPACK_START,
				"missing backpack menu slot for inventory index " + inventoryIndex);
		menu.quickMoveStack(player, source);
		helper.assertTrue(player.getInventory().getItem(inventoryIndex).isEmpty(),
				"quick move must remove " + item + " from its backpack source");
		helper.assertTrue(menu.getSlot(gearSlot).getItem().is(item)
						&& menu.getSlot(gearSlot).getItem().getCount() == 1,
				"quick move must place " + item + " into gear slot " + gearSlot);
	}

	private static int backpackCount(ServerPlayer player, Item item) {
		int count = 0;
		for (int index = 0; index < BACKPACK_SIZE; index++) {
			ItemStack stack = player.getInventory().getItem(index);
			if (stack.is(item)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	private static ItemStack backpackStack(ServerPlayer player, Item item) {
		for (int index = 0; index < BACKPACK_SIZE; index++) {
			ItemStack stack = player.getInventory().getItem(index);
			if (stack.is(item)) {
				return stack.copy();
			}
		}
		return ItemStack.EMPTY;
	}

	private static int storedCopies(ServerPlayer player, Item item) {
		int copies = backpackCount(player, item);
		for (EquipmentSlot slot : VANILLA_SLOTS) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.is(item)) {
				copies += stack.getCount();
			}
		}
		GearSlots stored = GearSlots.get(player);
		for (int slot = 0; slot < GearSlots.SIZE; slot++) {
			ItemStack stack = stored.stack(slot);
			if (stack.is(item)) {
				copies += stack.getCount();
			}
		}
		return copies;
	}

	private static int firstEmptyInventoryIndex(ServerPlayer player) {
		for (int index = 0; index < BACKPACK_SIZE; index++) {
			if (player.getInventory().getItem(index).isEmpty()) {
				return index;
			}
		}
		return -1;
	}

	private static void assertComponents(GameTestHelper helper, ItemStack stack,
			EquipmentQuality quality, int vitality, GearRolls.State rolls, String route) {
		helper.assertTrue(!stack.isEmpty(), route + ": stack must not be empty");
		helper.assertTrue(EquipmentQuality.of(stack).orElse(null) == quality,
				route + ": quality must be preserved, got " + EquipmentQuality.of(stack));
		helper.assertTrue(EquipmentAffix.of(stack)
						.map(affix -> affix.vitality() == vitality).orElse(false),
				route + ": VIT affix " + vitality + " must be preserved");
		helper.assertTrue(rolls.equals(stack.get(G2Components.GEAR_ROLL)),
				route + ": gear roll state must be preserved");
	}

	@GameTest(maxTicks = 120)
	public void ordinaryPlayerOpensEquipmentOutsideCombatAndGatesKeepWorking(GameTestHelper helper) {
		ServerPlayer ordinary = joinPlayer(helper, "gear-ordinary-gate");
		try {
			helper.assertFalse(ordinary.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"ordinary fixture must not hold commands/gamemaster");
			GearMenu menu = open(helper, ordinary);
			Item gloves = catalogue(helper, CUSTOM_ITEMS[GearSlots.GLOVES]);
			clickPlace(helper, menu, ordinary, 0, 0, gloves);
			helper.assertTrue(GearSlots.get(ordinary).stack(GearSlots.GLOVES).is(gloves),
					"ordinary click must persist gloves in GearSlots");
			helper.assertTrue(storedCopies(ordinary, gloves) == 1,
					"ordinary placement must create exactly one glove");

			CombatState.set(ordinary.getUUID(), true);
			try {
				helper.assertTrue(!menu.stillValid(ordinary) && !GearMenu.openFor(ordinary)
								&& !GearBackpackMenu.openFor(ordinary),
						"combat must invalidate and refuse both ordinary equipment routes");
			} finally {
				CombatState.clear(ordinary.getUUID());
			}
			helper.assertTrue(menu.stillValid(ordinary),
					"leaving combat must restore the equipment menu");
			helper.assertTrue(menu.clickMenuButton(ordinary, GearMenu.OPEN_STORAGE),
					"ordinary player must open storage from the gear page");
			helper.assertTrue(ordinary.containerMenu instanceof GearBackpackMenu,
					"open-storage button must install GearBackpackMenu");
			ordinary.closeContainer();
			helper.assertTrue(ordinary.containerMenu == ordinary.inventoryMenu,
					"closing the expansion page must restore the inventory menu");

			ordinary.setGameMode(GameType.SPECTATOR);
			helper.assertTrue(!GearMenu.openFor(ordinary) && !GearBackpackMenu.openFor(ordinary),
					"spectators must be refused both equipment routes");
			ordinary.setGameMode(GameType.SURVIVAL);
		} finally {
			CombatState.clear(ordinary.getUUID());
			leave(helper, ordinary);
		}

		ServerPlayer admin = joinAdmin(helper, "gear-admin-gate");
		try {
			GearMenu menu = open(helper, admin);
			Item gloves = catalogue(helper, CUSTOM_ITEMS[GearSlots.GLOVES]);
			clickPlace(helper, menu, admin, 0, 0, gloves);
			helper.assertTrue(GearSlots.get(admin).stack(GearSlots.GLOVES).is(gloves),
					"administrator click must persist gloves in GearSlots");
			helper.assertTrue(storedCopies(admin, gloves) == 1,
					"administrator placement must create exactly one glove");
		} finally {
			leave(helper, admin);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void twelveGearSlotsUseMappingAndSupportSwapAndQuickMove(GameTestHelper helper) {
		ServerPlayer admin = joinAdmin(helper, "gear-admin-map");
		try {
			GearMenu menu = open(helper, admin);
			int[] customMenuSlots = { 0, 1, 2, 3, 6, 8, 9, 11 };
			for (int index = 0; index < customMenuSlots.length; index++) {
				int gearSlot = customMenuSlots[index];
				int customSlot = GEAR_TO_CUSTOM[gearSlot];
				helper.assertTrue(customSlot >= 0, "custom menu slot must map to GearSlots");
				Item item = catalogue(helper, CUSTOM_ITEMS[customSlot]);
				clickPlace(helper, menu, admin, index, gearSlot, item);
				helper.assertTrue(menu.getSlot(gearSlot).getItem().is(item),
						"gear slot " + gearSlot + " must display " + item);
				helper.assertTrue(GearSlots.get(admin).stack(customSlot).is(item),
						"gear slot " + gearSlot + " must persist to GearSlots index " + customSlot);
				helper.assertTrue(storedCopies(admin, item) == 1,
						"mapped custom item must exist exactly once");
			}

			int[] vanillaMenuSlots = { 4, 5, 7, 10 };
			Item[] vanillaItems = {
					Items.DIAMOND_HELMET, Items.DIAMOND_BOOTS,
					Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS
			};
			for (int index = 0; index < vanillaMenuSlots.length; index++) {
				int gearSlot = vanillaMenuSlots[index];
				Item item = vanillaItems[index];
				quickPlace(helper, menu, admin, 8 + index, gearSlot, item);
				EquipmentSlot vanilla = GEAR_TO_VANILLA[gearSlot];
				helper.assertTrue(vanilla != null, "vanilla menu slot must have an EquipmentSlot");
				helper.assertTrue(admin.getItemBySlot(vanilla).is(item),
						"gear slot " + gearSlot + " must reference the real " + vanilla + " slot");
				helper.assertTrue(menu.getSlot(gearSlot).getItem().is(item),
						"gear slot " + gearSlot + " must mirror the equipped " + item);
				helper.assertTrue(storedCopies(admin, item) == 1,
						"vanilla quick move must create no duplicate");
			}

			Item specialA = catalogue(helper, CUSTOM_ITEMS[GearSlots.SPECIAL]);
			Item specialB = catalogue(helper, 175);
			helper.assertFalse(specialA == specialB, "swap fixture must use two special items");
			admin.getInventory().setItem(12, new ItemStack(specialB));
			int specialSource = findBackpackSlot(menu, 12);
			menu.clicked(specialSource, 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(menu.getCarried().is(specialB),
					"cursor must hold the replacement special item");
			menu.clicked(2, 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(menu.getCarried().is(specialA),
					"custom slot swap must return the old special item to the cursor");
			helper.assertTrue(menu.getSlot(2).getItem().is(specialB),
					"custom slot swap must display the new special item");
			helper.assertTrue(GearSlots.get(admin).stack(GearSlots.SPECIAL).is(specialB),
					"custom slot swap must persist the new special item");
			menu.clicked(findBackpackSlot(menu, 12), 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(menu.getCarried().isEmpty(),
					"depositing swapped special item must empty the cursor");
			helper.assertTrue(admin.getInventory().getItem(12).is(specialA),
					"old special item must land in the emptied backpack source");
			helper.assertTrue(storedCopies(admin, specialA) == 1
							&& storedCopies(admin, specialB) == 1,
					"custom slot swap must conserve both special items");

			admin.getInventory().setItem(13, new ItemStack(Items.GOLDEN_HELMET));
			int helmetSource = findBackpackSlot(menu, 13);
			menu.clicked(helmetSource, 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(menu.getCarried().is(Items.GOLDEN_HELMET),
					"cursor must hold the replacement helmet");
			menu.clicked(4, 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(menu.getCarried().is(Items.DIAMOND_HELMET),
					"vanilla slot swap must return the old helmet to the cursor");
			helper.assertTrue(admin.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),
					"head swap must update the real head slot");
			helper.assertTrue(menu.getSlot(4).getItem().is(Items.GOLDEN_HELMET),
					"head swap must update the menu display");
			menu.clicked(findBackpackSlot(menu, 13), 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(menu.getCarried().isEmpty(),
					"depositing swapped helmet must empty the cursor");
			helper.assertTrue(admin.getInventory().getItem(13).is(Items.DIAMOND_HELMET),
					"old helmet must land in the emptied backpack source");
			helper.assertTrue(storedCopies(admin, Items.DIAMOND_HELMET) == 1
							&& storedCopies(admin, Items.GOLDEN_HELMET) == 1,
					"vanilla slot swap must conserve both helmets");
		} finally {
			leave(helper, admin);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void closeReopenAndWithdrawPreserveNetZeroCopies(GameTestHelper helper) {
		ServerPlayer admin = joinAdmin(helper, "gear-admin-open");
		try {
			GearMenu first = open(helper, admin);
			Item belt = catalogue(helper, CUSTOM_ITEMS[GearSlots.BELT]);
			Item gloves = catalogue(helper, CUSTOM_ITEMS[GearSlots.GLOVES]);
			Item boots = Items.DIAMOND_BOOTS;
			Item chest = Items.DIAMOND_CHESTPLATE;
			clickPlace(helper, first, admin, 0, 1, belt);
			clickPlace(helper, first, admin, 1, 0, gloves);
			clickPlace(helper, first, admin, 2, 5, boots);
			clickPlace(helper, first, admin, 3, 7, chest);
			helper.assertTrue(storedCopies(admin, belt) == 1
							&& storedCopies(admin, gloves) == 1
							&& storedCopies(admin, boots) == 1
							&& storedCopies(admin, chest) == 1,
					"initial placements must each create one copy");

			admin.closeContainer();
			helper.assertTrue(admin.containerMenu == admin.inventoryMenu,
					"closing GearMenu must restore the inventory menu");
			helper.assertTrue(GearSlots.get(admin).stack(GearSlots.BELT).is(belt)
							&& GearSlots.get(admin).stack(GearSlots.GLOVES).is(gloves),
					"custom gear must persist while the menu is closed");
			helper.assertTrue(admin.getItemBySlot(EquipmentSlot.FEET).is(boots)
							&& admin.getItemBySlot(EquipmentSlot.CHEST).is(chest),
					"vanilla gear must persist while the menu is closed");

			GearMenu second = open(helper, admin);
			helper.assertTrue(second != first, "reopening must create a fresh GearMenu instance");
			helper.assertTrue(second.getSlot(0).getItem().is(gloves)
							&& second.getSlot(1).getItem().is(belt)
							&& second.getSlot(5).getItem().is(boots)
							&& second.getSlot(7).getItem().is(chest),
					"reopened menu must show all persisted gear");

			int beltBefore = storedCopies(admin, belt);
			second.clicked(1, 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(second.getCarried().is(belt) && second.getCarried().getCount() == 1,
					"taking out belt must place exactly one belt on the cursor");
			helper.assertTrue(second.getSlot(1).getItem().isEmpty()
							&& GearSlots.get(admin).stack(GearSlots.BELT).isEmpty(),
					"taking out belt must clear both the menu slot and GearSlots");
			helper.assertTrue(storedCopies(admin, belt) == 0,
					"belt on cursor must not remain duplicated in storage");
			second.clicked(findBackpackSlot(second, 4), 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(second.getCarried().isEmpty(),
					"depositing belt must empty the cursor");
			helper.assertTrue(admin.getInventory().getItem(4).is(belt),
					"belt must land in the chosen backpack slot");
			helper.assertTrue(beltBefore == 1 && storedCopies(admin, belt) == beltBefore,
					"taking out and depositing belt must be net zero");

			int chestBefore = storedCopies(admin, chest);
			second.quickMoveStack(admin, 7);
			helper.assertTrue(admin.getItemBySlot(EquipmentSlot.CHEST).isEmpty(),
					"quick move must clear the real chest slot");
			helper.assertTrue(second.getSlot(7).getItem().isEmpty(),
					"quick move must clear the chest menu slot");
			helper.assertTrue(backpackCount(admin, chest) == 1,
					"quick move must place the chest item exactly once in the backpack");
			helper.assertTrue(chestBefore == 1 && storedCopies(admin, chest) == chestBefore,
					"quick move from chest to backpack must be net zero");

			second.quickMoveStack(admin, 1);
			second.quickMoveStack(admin, 7);
			helper.assertTrue(storedCopies(admin, belt) == 1
							&& storedCopies(admin, chest) == 1
							&& storedCopies(admin, boots) == 1
							&& storedCopies(admin, gloves) == 1,
					"repeated quick move on empty gear slots must not duplicate items");

			admin.closeContainer();
			GearMenu third = open(helper, admin);
			helper.assertTrue(third != second, "second reopening must create another GearMenu instance");
			helper.assertTrue(third.getSlot(1).getItem().isEmpty()
							&& third.getSlot(7).getItem().isEmpty(),
					"removed gear must stay empty after reopening");
			helper.assertTrue(third.getSlot(0).getItem().is(gloves)
							&& third.getSlot(5).getItem().is(boots),
					"remaining gear must still appear after reopening");
			helper.assertTrue(admin.getInventory().getItem(4).is(belt)
							&& backpackCount(admin, chest) == 1,
					"withdrawn gear must remain in the backpack after reopening");
			helper.assertTrue(storedCopies(admin, belt) == 1
							&& storedCopies(admin, gloves) == 1
							&& storedCopies(admin, boots) == 1
							&& storedCopies(admin, chest) == 1,
					"final reopen must preserve exactly one copy of every item");
		} finally {
			leave(helper, admin);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void nonStandardComponentsSurviveMovesAndReopen(GameTestHelper helper) {
		ServerPlayer admin = joinAdmin(helper, "gear-admin-comp");
		try {
			GearMenu first = open(helper, admin);
			Item gloveItem = catalogue(helper, CUSTOM_ITEMS[GearSlots.GLOVES]);
			EquipmentQuality gloveQuality = EquipmentQuality.FORGET;
			int gloveVitality = 7;
			GearRolls.State gloveRolls = new GearRolls.State(
					List.of(
							new GearRolls.Point(1, 0, -1.25),
							new GearRolls.Point(55, 3, 12.5)),
					List.of(GearRolls.MIN_PART_ID, GearRolls.MAX_PART_ID),
					4);
			ItemStack gloves = new ItemStack(gloveItem);
			gloveQuality.setOn(gloves);
			new EquipmentAffix(gloveVitality).setOn(gloves);
			gloves.set(G2Components.GEAR_ROLL, gloveRolls);

			clickPlaceStack(helper, first, admin, 0, 0, gloves, gloveItem);
			assertComponents(helper, first.getSlot(0).getItem(),
					gloveQuality, gloveVitality, gloveRolls, "glove in menu after placement");
			assertComponents(helper, GearSlots.get(admin).stack(GearSlots.GLOVES),
					gloveQuality, gloveVitality, gloveRolls, "glove in GearSlots after placement");

			admin.closeContainer();
			GearMenu second = open(helper, admin);
			assertComponents(helper, second.getSlot(0).getItem(),
					gloveQuality, gloveVitality, gloveRolls, "glove in menu after reopen");
			assertComponents(helper, GearSlots.get(admin).stack(GearSlots.GLOVES),
					gloveQuality, gloveVitality, gloveRolls, "glove in GearSlots after reopen");

			second.quickMoveStack(admin, 0);
			helper.assertTrue(second.getSlot(0).getItem().isEmpty()
							&& GearSlots.get(admin).stack(GearSlots.GLOVES).isEmpty(),
					"quick move out must clear glove menu slot and GearSlots");
			ItemStack movedGloves = backpackStack(admin, gloveItem);
			helper.assertTrue(!movedGloves.isEmpty(),
					"quick move out must return the glove to the backpack");
			assertComponents(helper, movedGloves,
					gloveQuality, gloveVitality, gloveRolls, "glove after quick move out");

			EquipmentQuality bootQuality = EquipmentQuality.EPIC;
			int bootVitality = 4;
			GearRolls.State bootRolls = new GearRolls.State(
					List.of(new GearRolls.Point(7, 2, 0.125)),
					List.of(1500),
					2);
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			bootQuality.setOn(boots);
			new EquipmentAffix(bootVitality).setOn(boots);
			boots.set(G2Components.GEAR_ROLL, bootRolls);
			int bootInventoryIndex = firstEmptyInventoryIndex(admin);
			helper.assertTrue(bootInventoryIndex >= 0,
					"component test requires an empty backpack slot for boots");
			clickPlaceStack(helper, second, admin, bootInventoryIndex, 5, boots, Items.DIAMOND_BOOTS);
			assertComponents(helper, second.getSlot(5).getItem(),
					bootQuality, bootVitality, bootRolls, "boots in menu after placement");
			assertComponents(helper, admin.getItemBySlot(EquipmentSlot.FEET),
					bootQuality, bootVitality, bootRolls, "boots in real feet slot");

			admin.closeContainer();
			GearMenu third = open(helper, admin);
			assertComponents(helper, third.getSlot(5).getItem(),
					bootQuality, bootVitality, bootRolls, "boots in menu after reopen");
			third.clicked(5, 0, ContainerInput.PICKUP, admin);
			ItemStack carriedBoots = third.getCarried().copy();
			helper.assertTrue(carriedBoots.is(Items.DIAMOND_BOOTS),
					"clicking boots must put a diamond boots stack on the cursor");
			assertComponents(helper, carriedBoots,
					bootQuality, bootVitality, bootRolls, "boots on cursor");
			helper.assertTrue(admin.getItemBySlot(EquipmentSlot.FEET).isEmpty()
							&& third.getSlot(5).getItem().isEmpty(),
					"picking up boots must clear the real feet slot and its menu slot");

			int depositIndex = firstEmptyInventoryIndex(admin);
			helper.assertTrue(depositIndex >= 0,
					"component test requires an empty backpack deposit slot");
			third.clicked(findBackpackSlot(third, depositIndex), 0, ContainerInput.PICKUP, admin);
			helper.assertTrue(third.getCarried().isEmpty(),
					"depositing boots must empty the cursor");
			ItemStack storedBoots = backpackStack(admin, Items.DIAMOND_BOOTS);
			helper.assertTrue(!storedBoots.isEmpty(),
					"picked-up boots must be present in the backpack");
			assertComponents(helper, storedBoots,
					bootQuality, bootVitality, bootRolls, "boots after backpack deposit");
			helper.assertTrue(storedCopies(admin, gloveItem) == 1
							&& storedCopies(admin, Items.DIAMOND_BOOTS) == 1,
					"component transfers must preserve exactly one copy of each item");
		} finally {
			leave(helper, admin);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void oneSharedHeadSlotAndNoLegacyBypass(GameTestHelper helper) {
		var player = joinPlayer(helper, "gear-shared");
		try {
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"shared-slot fixture must be an ordinary player");
			ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
			var inventory = player.inventoryMenu;
			for (int slot = 5; slot <= 8; slot++) {
				var legacy = inventory.getSlot(slot);
				helper.assertTrue(!legacy.isActive() && !legacy.mayPickup(player) && !legacy.mayPlace(helmet),
						"legacy armor entries must stay locked for ordinary players");
			}
			inventory.getSlot(5).setByPlayer(helmet.copy());
			helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
					"creative direct slot write must not bypass the locked menu");
			var wearable = helmet.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			helper.assertTrue(wearable != null && wearable.swapWithEquipmentSlot(helmet, player)
							== net.minecraft.world.InteractionResult.FAIL && helmet.getCount() == 1,
					"right-click must not bypass the shared head slot");
			player.getInventory().setItem(0, helmet);
			inventory.clicked(36, 0, ContainerInput.QUICK_MOVE, player);
			helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
							&& backpackCount(player, Items.DIAMOND_HELMET) == 1,
					"legacy quick move must leave the helmet in the backpack");

			GearMenu menu = open(helper, player);
			for (int i = 0; i < BACKPACK_SIZE; i++) {
				if (player.getInventory().getItem(i).is(Items.DIAMOND_HELMET)) {
					menu.clicked(findBackpackSlot(menu, i), 0, ContainerInput.QUICK_MOVE, player);
					break;
				}
			}
			Item previous = Items.DIAMOND_HELMET;
			for (int id : new int[]{265, 234}) {
				var stack = GearFactory.create(id, id);
				var expected = stack.copy();
				player.getInventory().setItem(1, stack);
				int source = findBackpackSlot(menu, 1);
				menu.clicked(source, 0, ContainerInput.PICKUP, player);
				menu.clicked(0, 0, ContainerInput.PICKUP, player);
				helper.assertTrue(menu.getSlot(0).getItem().isEmpty()
								&& ItemStack.isSameItemSameComponents(expected, menu.getCarried()),
						"incompatible slot must refuse the drop and leave the cursor unchanged");
				menu.clicked(4, 0, ContainerInput.PICKUP, player);
				helper.assertTrue(menu.getCarried().is(previous)
								&& ItemStack.isSameItemSameComponents(expected, player.getItemBySlot(EquipmentSlot.HEAD)),
						"hood, jacket and helmet must exchange the same HEAD item");
				menu.clicked(findBackpackSlot(menu, id == 265 ? 3 : 4), 0, ContainerInput.PICKUP, player);
				helper.assertTrue(menu.getCarried().isEmpty() && backpackCount(player, previous) == 1
								&& storedCopies(player, expected.getItem()) == 1,
						"every exchange must return one previous piece and equip exactly one new piece");
				previous = expected.getItem();
			}
			helper.assertTrue(!inventory.getSlot(5).isActive() && !inventory.getSlot(5).mayPickup(player)
							&& !inventory.getSlot(5).mayPlace(new ItemStack(Items.DIAMOND_HELMET)),
					"vanilla armor entries must stay locked after ordinary use");
			helper.assertTrue(menu.stillValid(player),
					"ordinary player must keep access to the shared equipment menu");
			helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(previous),
					"the shared head slot must keep the last exchanged piece");
		} finally {
			leave(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void equippedCapacityProtectsOriginalStackAcrossShrinkAndCombatLock(GameTestHelper helper) {
		ServerPlayer p = joinAdmin(helper, "ExtraSlots");
		try {
			var def = dev.g2xmc.data.GameplayData.items().get(60);
			var gear = GearFactory.create(60, 1L);
			var vanilla = GearSlots.vanilla(def);
			if (vanilla != null) p.setItemSlot(vanilla, gear);
			else helper.assertTrue(GearSlots.replace(p, GearSlots.custom(def), gear), "wear item 60");
			helper.assertTrue(BackpackStorage.capacity(p) >= 1, "raw 49 must grant a real slot");
			var prior = open(helper, p);
			helper.assertTrue(prior.clickMenuButton(p, GearMenu.OPEN_STORAGE), "open the storage page");
			helper.assertTrue(!prior.clickMenuButton(p, GearMenu.OPEN_STORAGE), "reject stale open request");
			var page = (GearBackpackMenu) p.containerMenu;
			helper.assertTrue(page.capacity() == BackpackStorage.capacity(p), "sync current capacity");
			var original = marked(helper, GearFactory.create(112, 171L), "bag", 4);
			var expected = original.copy();
			p.getInventory().setItem(0, original);
			helper.assertTrue(page.clickMenuButton(p, GearBackpackMenu.MAIN_END)
					&& p.getInventory().getItem(0).isEmpty()
					&& ItemStack.matches(BackpackStorage.of(p).stack(0), expected), "one exact deposit");
			helper.assertTrue(!page.clickMenuButton(p, GearBackpackMenu.MAIN_END)
					&& !page.clickMenuButton(p, GearBackpackMenu.PLAYER_END), "no replay or invalid slot");
			if (vanilla != null) p.setItemSlot(vanilla, ItemStack.EMPTY);
			else GearSlots.replace(p, GearSlots.custom(def), ItemStack.EMPTY);
			page.broadcastChanges();
			helper.assertTrue(page.capacity() == 0, "removing equipment shrinks capacity");
			p.getAbilities().instabuild = true;
			for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
			helper.assertTrue(!page.clickMenuButton(p, 0)
					&& ItemStack.matches(BackpackStorage.of(p).stack(0), expected), "full creative inventory must not void overflow");
			p.getInventory().setItem(0, ItemStack.EMPTY);
			CombatState.set(p.getUUID(), true);
			helper.assertTrue(!page.clickMenuButton(p, 0), "no transfer during combat");
			helper.assertTrue(!GearMenu.openFor(p), "no open from command during combat");
			CombatState.clear(p.getUUID());
			helper.assertTrue(page.clickMenuButton(p, 0) && BackpackStorage.of(p).isEmpty()
					&& ItemStack.matches(p.getInventory().getItem(0), expected), "overflow returns unchanged exactly once");
			helper.assertTrue(!page.clickMenuButton(p, GearBackpackMenu.MAIN_END), "no deposit after shrink");
			helper.getLevel().getServer().getPlayerList().deop(p.nameAndId());
			helper.assertTrue(page.stillValid(p),
					"removing operator permission must not close an ordinary storage page");
			CombatState.set(p.getUUID(), true);
			try {
				helper.assertTrue(!page.stillValid(p) && !GearBackpackMenu.openFor(p)
								&& !GearMenu.openFor(p),
						"combat must close and refuse both equipment routes");
			} finally {
				CombatState.clear(p.getUUID());
			}
		} finally {
			CombatState.clear(p.getUUID());
			leave(helper, p);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void storageNetworkPacketsEnforceWindowCombatLockAndPreserveStacks(GameTestHelper helper) {
		ServerPlayer admin = joinAdmin(helper, "PackPackets");
		try {
			var def = dev.g2xmc.data.GameplayData.items().get(60);
			var capacityGear = GearFactory.create(60, 1L);
			var vanilla = GearSlots.vanilla(def);
			if (vanilla != null) {
				admin.setItemSlot(vanilla, capacityGear);
			} else {
				helper.assertTrue(GearSlots.replace(admin, GearSlots.custom(def), capacityGear),
						"capacity gear must be wearable");
			}
			helper.assertTrue(BackpackStorage.capacity(admin) >= 1,
					"worn gear must grant at least one storage slot");

			GearMenu gear = open(helper, admin);
			int gearWindow = gear.containerId;
			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(gearWindow, GearMenu.OPEN_STORAGE));
			helper.assertTrue(admin.containerMenu instanceof GearBackpackMenu,
					"real open-storage packet must install GearBackpackMenu");
			GearBackpackMenu page = (GearBackpackMenu) admin.containerMenu;
			int storageWindow = page.containerId;
			helper.assertTrue(storageWindow != gearWindow,
					"storage page must have its own window id");

			ItemStack original = marked(helper, new ItemStack(Items.EMERALD, 37), "packet-37", 4);
			ItemStack expected = original.copy();
			admin.getInventory().setItem(0, original);
			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(storageWindow, GearBackpackMenu.MAIN_END));
			helper.assertTrue(admin.getInventory().getItem(0).isEmpty()
							&& ItemStack.matches(BackpackStorage.of(admin).stack(0), expected)
							&& BackpackStorage.of(admin).stack(0).getCount() == 37,
					"real store packet must preserve custom NBT, enchantment and count 37");

			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(gearWindow, 0));
			helper.assertTrue(admin.getInventory().getItem(0).isEmpty()
							&& ItemStack.matches(BackpackStorage.of(admin).stack(0), expected),
					"an old window id must not trigger slot 0 on the replacement storage page");

			CombatState.set(admin.getUUID(), true);
			try {
				admin.connection.handleContainerButtonClick(
						new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(storageWindow, 0));
				helper.assertTrue(admin.containerMenu == admin.inventoryMenu,
						"combat button packet must close the storage page");
				helper.assertTrue(admin.getInventory().getItem(0).isEmpty()
								&& ItemStack.matches(BackpackStorage.of(admin).stack(0), expected),
						"combat button packet must not withdraw stored items");
			} finally {
				CombatState.clear(admin.getUUID());
			}

			GearMenu reopenedGear = open(helper, admin);
			admin.connection.handleContainerButtonClick(new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(
					reopenedGear.containerId, GearMenu.OPEN_STORAGE));
			helper.assertTrue(admin.containerMenu instanceof GearBackpackMenu,
					"storage must open again after combat ends");
			GearBackpackMenu reopened = (GearBackpackMenu) admin.containerMenu;
			int reopenedWindow = reopened.containerId;
			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(reopenedWindow, 0));
			helper.assertTrue(BackpackStorage.of(admin).isEmpty()
							&& ItemStack.matches(admin.getInventory().getItem(0), expected)
							&& admin.getInventory().getItem(0).getCount() == 37,
					"real withdraw packet must return the exact named enchanted stack of 37");

			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(reopenedWindow, GearBackpackMenu.MAIN_END));
			helper.assertTrue(ItemStack.matches(BackpackStorage.of(admin).stack(0), expected),
					"second store packet must place the exact stack back");
			helper.getLevel().getServer().getPlayerList().deop(admin.nameAndId());
			helper.assertTrue(reopened.stillValid(admin),
					"removing operator permission must not invalidate the ordinary storage page");
			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(reopenedWindow, 0));
			helper.assertTrue(ItemStack.matches(admin.getInventory().getItem(0), expected)
							&& admin.getInventory().getItem(0).getCount() == 37,
					"an ordinary player must still withdraw the exact stack after deop");
			admin.connection.handleContainerButtonClick(
					new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(reopenedWindow, GearBackpackMenu.MAIN_END));
			helper.assertTrue(ItemStack.matches(BackpackStorage.of(admin).stack(0), expected),
					"an ordinary player must still store the exact stack after deop");
			CombatState.set(admin.getUUID(), true);
			try {
				admin.connection.handleContainerButtonClick(
						new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(reopenedWindow, 0));
				helper.assertTrue(!reopened.stillValid(admin)
								&& !GearBackpackMenu.openFor(admin)
								&& admin.getInventory().getItem(0).isEmpty()
								&& ItemStack.matches(BackpackStorage.of(admin).stack(0), expected),
						"combat must close the storage page without withdrawing stored items");
			} finally {
				CombatState.clear(admin.getUUID());
			}
		} finally {
			CombatState.clear(admin.getUUID());
			leave(helper, admin);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void backpackAttachmentSurvivesActualServerRespawn(GameTestHelper helper) {
		ServerPlayer active = joinPlayer(helper, "BagRespawn");
		try {
			active.setGameMode(GameType.SURVIVAL);
			active.getInventory().clearContent();

			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			marked(helper, sword, "respawn-backpack-sword", 3);
			active.getInventory().setItem(0, sword);
			active.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 23));

			BackpackStorage.Transfer first = BackpackStorage.empty()
					.deposit(active.getInventory(), 2, 0);
			BackpackStorage.Transfer second = first.storage()
					.deposit(active.getInventory(), 2, 1);
			helper.assertTrue(first.moved() == 1 && second.moved() == 23
							&& second.storage() != null,
					"precondition: both fixture stacks must enter the backpack");
			active.setAttached(BackpackStorage.ATTACHMENT, second.storage());

			helper.assertTrue(active.getInventory().getItem(0).isEmpty()
							&& active.getInventory().getItem(1).isEmpty(),
					"precondition: the vanilla inventory must be empty before death");

			ItemStack expectedSword = BackpackStorage.of(active).stack(0);
			ItemStack expectedPile = BackpackStorage.of(active).stack(1);

			ServerPlayer old = active;
			new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(old.connection);
			old.kill(helper.getLevel());
			helper.assertFalse(old.isAlive(), "precondition: the connected player died");

			var connection = old.connection;
			new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
					net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN)
					.handle(connection);
			ServerPlayer reborn = connection.player;
			active = reborn;

			helper.assertTrue(reborn != null && reborn != old && reborn.isAlive(),
					"a real death respawn must replace the player with a live ServerPlayer");
			helper.assertTrue(reborn.getUUID().equals(old.getUUID()),
					"respawn must keep the player UUID");

			BackpackStorage after = BackpackStorage.of(reborn);
			helper.assertTrue(ItemStack.matches(after.stack(0), expectedSword),
					"the named sword must survive actual death respawn");
			helper.assertTrue(ItemStack.matches(after.stack(1), expectedPile),
					"the overflow pile count and item must survive actual death respawn");
			helper.assertTrue(after.stack(2).isEmpty(),
					"unused backpack slots must remain empty after respawn");
			helper.succeed();
		} finally {
			leave(helper, active);
		}
	}

	@GameTest(maxTicks = 60)
	public void testKitCharmAlsoRequiresSlotTwelve(GameTestHelper helper) {
		ServerPlayer p = joinAdmin(helper, "CharmSlot");
		try {
			GearMenu menu = open(helper, p);
			var item = G2Items.LUCKY_CHARM;
			for (int slot = 0; slot < GearMenu.GEAR_SLOTS; slot++) {
				helper.assertTrue(menu.getSlot(slot).mayPlace(new ItemStack(item)) == (slot == 11),
						"test charm must fit only the twelfth slot, checked " + slot);
			}
			quickPlace(helper, menu, p, 0, 11, item);
			helper.assertTrue(GearSlots.get(p).stack(GearSlots.CHARM).is(item), "persist in charm slot");
			menu.quickMoveStack(p, 11);
			helper.assertTrue(GearSlots.get(p).stack(GearSlots.CHARM).isEmpty()
					&& backpackCount(p, item) == 1, "return exactly one charm");
		} finally {
			leave(helper, p);
		}
		helper.succeed();
	}

	private static ItemStack marked(GameTestHelper helper, ItemStack stack, String serial, int level) {
		var data = new CompoundTag();
		data.putString("serial", serial);
		var nested = new CompoundTag();
		nested.putLong("owner", 0x12345678abcdef12L);
		data.put("extra", nested);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("旧物 · " + serial));
		stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		var protection = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(Enchantments.PROTECTION);
		stack.enchant(protection, level);
		helper.assertTrue(stack.getEnchantments().getLevel(protection) == level
						&& stack.get(DataComponents.CUSTOM_DATA).copyTag().equals(data)
						&& stack.get(DataComponents.CUSTOM_NAME).getString().equals("旧物 · " + serial),
				"metadata fixture must contain a real enchantment, nested NBT and a custom name");
		return stack;
	}

	@GameTest(maxTicks = 100)
	public void exchangeAndQuickMoveReturnTheExactNamedEnchantedStack(GameTestHelper helper) {
		var admin = joinAdmin(helper, "gear-identity");
		try {
			var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			for (int id : new int[]{0, 265, 234, 112, 296}) {
				int target = switch (id) {
					case 112 -> 3;
					case 296 -> 6;
					default -> 4;
				};
				ItemStack original = marked(helper, id == 0 ? new ItemStack(Items.DIAMOND_HELMET)
						: GearFactory.create(id, 1234L), "A-" + id, 4);
				ItemStack other = marked(helper, id == 0 ? new ItemStack(Items.DIAMOND_HELMET)
						: GearFactory.create(id, 5678L), "B-" + id, 2);
				var a = original.copy();
				var b = other.copy();
				var menu = open(helper, admin);
				clickPlaceStack(helper, menu, admin, 0, target, original, a.getItem());
				admin.closeContainer();
				if (target != 4) {
					var saved = GearSlots.CODEC.encodeStart(ops, GearSlots.get(admin)).getOrThrow();
					admin.setAttached(GearSlots.ATTACHMENT, GearSlots.CODEC.parse(ops, saved).getOrThrow());
				}
				menu = open(helper, admin);
				helper.assertTrue(ItemStack.matches(a, menu.getSlot(target).getItem()),
						"reopen must preserve all original components for " + id);
				admin.getInventory().setItem(0, other);
				int source = findBackpackSlot(menu, 0);
				menu.clicked(source, 0, ContainerInput.PICKUP, admin);
				menu.clicked(target, 0, ContainerInput.PICKUP, admin);
				helper.assertTrue(ItemStack.matches(a, menu.getCarried())
								&& ItemStack.matches(b, menu.getSlot(target).getItem()),
						"same-item exchange must return A intact and wear B for " + id);
				menu.clicked(source, 0, ContainerInput.PICKUP, admin);
				menu.clicked(target, 0, ContainerInput.QUICK_MOVE, admin);
				int copiesA = 0;
				int copiesB = 0;
				for (int i = 0; i < BACKPACK_SIZE; i++) {
					ItemStack actual = admin.getInventory().getItem(i);
					if (ItemStack.matches(a, actual)) copiesA++;
					if (ItemStack.matches(b, actual)) copiesB++;
				}
				helper.assertTrue(copiesA == 1 && copiesB == 1 && menu.getCarried().isEmpty()
								&& menu.getSlot(target).getItem().isEmpty() && storedCopies(admin, a.getItem()) == 2,
						"manual return and shift removal must leave just A and B, fully intact for " + id);
				admin.closeContainer();
				admin.getInventory().clearContent();
			}
		} finally {
			leave(helper, admin);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void storagePageReportsOutcomesAndPreservesRefusedStacks(GameTestHelper helper) {
		ServerPlayer p = joinPlayer(helper, "extra-feedback");
		try {
			helper.assertFalse(p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"feedback fixture must be an ordinary player");
			helper.assertTrue(GearBackpackMenu.openFor(p),
					"ordinary player must open storage outside combat");
			helper.assertTrue(p.containerMenu instanceof GearBackpackMenu,
					"storage open must install GearBackpackMenu");
			GearBackpackMenu page = (GearBackpackMenu) p.containerMenu;
			helper.assertTrue(page.capacity() == 0,
					"a fresh player must have no expansion capacity");

			ItemStack original = marked(helper, new ItemStack(Items.EMERALD, 37),
					"extra-reject", 4);
			ItemStack expected = original.copy();
			p.getInventory().setItem(0, original);
			helper.assertFalse(page.clickMenuButton(p, GearBackpackMenu.MAIN_END),
					"storing without expansion capacity must be refused");
			helper.assertTrue(page.outcomeCode() == BackpackStorage.Outcome.NO_CAPACITY.ordinal() + 1,
					"missing capacity must report NO_CAPACITY");
			helper.assertTrue(ItemStack.matches(p.getInventory().getItem(0), expected)
							&& p.getInventory().getItem(0).getCount() == 37,
					"a refused store must keep the original stack, name, enchantment, components and count");

			var def = dev.g2xmc.data.GameplayData.items().get(60);
			var capacityGear = GearFactory.create(60, 1L);
			var vanilla = GearSlots.vanilla(def);
			if (vanilla != null) {
				p.setItemSlot(vanilla, capacityGear);
			} else {
				helper.assertTrue(GearSlots.replace(p, GearSlots.custom(def), capacityGear),
						"capacity gear must be wearable");
			}
			page.broadcastChanges();
			int capacity = page.capacity();
			helper.assertTrue(capacity >= 1, "worn gear must grant at least one expansion slot");

			helper.assertTrue(page.clickMenuButton(p, GearBackpackMenu.MAIN_END),
					"storing with capacity must succeed");
			helper.assertTrue(page.outcomeCode() == 0,
					"the first success must clear the old failure hint");
			helper.assertTrue(p.getInventory().getItem(0).isEmpty()
							&& ItemStack.matches(BackpackStorage.of(p).stack(0), expected),
					"the accepted store must move the exact stack");

			for (int i = 0; i < 36; i++) {
				p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
			}
			helper.assertFalse(page.clickMenuButton(p, 0),
					"withdrawing into a full inventory must be refused");
			helper.assertTrue(page.outcomeCode() == BackpackStorage.Outcome.INVENTORY_FULL.ordinal() + 1,
					"a full inventory must report INVENTORY_FULL");
			helper.assertTrue(ItemStack.matches(BackpackStorage.of(p).stack(0), expected),
					"a refused withdrawal must keep the stored stack intact");
			page.broadcastChanges();
			helper.assertTrue(page.outcomeCode() == BackpackStorage.Outcome.INVENTORY_FULL.ordinal() + 1,
					"outcome feedback must survive a menu refresh");

			p.getInventory().setItem(5, ItemStack.EMPTY);
			helper.assertTrue(page.clickMenuButton(p, 0),
					"withdrawing with a free inventory slot must succeed");
			helper.assertTrue(page.outcomeCode() == 0,
					"the next success must clear the stale failure hint");
			helper.assertTrue(ItemStack.matches(p.getInventory().getItem(5), expected)
							&& p.getInventory().getItem(5).getCount() == 37
							&& BackpackStorage.of(p).isEmpty(),
					"the withdrawn stack must be the exact original item");

			p.getInventory().setItem(5, ItemStack.EMPTY);
			p.getInventory().setItem(0, expected.copy());
			helper.assertTrue(page.clickMenuButton(p, GearBackpackMenu.MAIN_END),
					"re-storing must succeed");
			for (int i = 1; i < capacity; i++) {
				p.getInventory().setItem(0, new ItemStack(Items.DIRT, 64));
				helper.assertTrue(page.clickMenuButton(p, GearBackpackMenu.MAIN_END),
						"filling expansion slot " + i + " must succeed");
			}
			ItemStack rejected = marked(helper, new ItemStack(Items.GOLD_INGOT, 2),
					"extra-room", 3);
			ItemStack rejectedExpected = rejected.copy();
			p.getInventory().setItem(0, rejected);
			helper.assertFalse(page.clickMenuButton(p, GearBackpackMenu.MAIN_END),
					"storing into a full expansion backpack must be refused");
			helper.assertTrue(page.outcomeCode() == BackpackStorage.Outcome.NO_ROOM.ordinal() + 1,
					"a full expansion backpack must report NO_ROOM");
			helper.assertTrue(ItemStack.matches(p.getInventory().getItem(0), rejectedExpected),
					"a full expansion backpack must keep the rejected stack unchanged");

			helper.assertTrue(page.clickMenuButton(p, 0),
					"withdrawing after NO_ROOM must succeed");
			helper.assertTrue(page.outcomeCode() == 0,
					"success after NO_ROOM must clear the stale hint");
			helper.assertTrue(ItemStack.matches(p.getInventory().getItem(5), expected)
							&& p.getInventory().getItem(5).getCount() == 37,
					"withdrawing slot zero must return the exact emerald stack");

			CombatState.set(p.getUUID(), true);
			try {
				helper.assertTrue(!page.stillValid(p) && !GearBackpackMenu.openFor(p),
						"combat must close and refuse ordinary storage routes");
			} finally {
				CombatState.clear(p.getUUID());
			}
		} finally {
			CombatState.clear(p.getUUID());
			leave(helper, p);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void shiftReplacesOnceInFullPackAndHonorsBinding(GameTestHelper helper) {
		var player = joinPlayer(helper, "shift-full");
		try {
			var menu = open(helper, player);
			var pack = player.getInventory();
			for (int i = 0; i < BACKPACK_SIZE; i++) pack.setItem(i, new ItemStack(Items.STONE, 64));
			int from = findBackpackSlot(menu, 12);
			for (int id : new int[]{0, 112, 296}) {
				int slot = id == 0 ? 4 : id == 112 ? 3 : 6;
				var a = marked(helper, id == 0 ? new ItemStack(Items.IRON_HELMET) : GearFactory.create(id, 7L), "A", 2);
				var b = marked(helper, id == 0 ? new ItemStack(Items.IRON_HELMET) : GearFactory.create(id, 8L), "B", 3);
				menu.getSlot(slot).setByPlayer(a.copy());
				pack.setItem(12, b.copy());
				menu.clicked(from, 0, ContainerInput.QUICK_MOVE, player);
				helper.assertTrue(ItemStack.matches(a, pack.getItem(12)) && ItemStack.matches(b, menu.getSlot(slot).getItem())
						&& menu.getCarried().isEmpty(), "exact in-place exchange " + id);
				if (id == 0) {
					b.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
							.getOrThrow(Enchantments.BINDING_CURSE), 1);
					menu.getSlot(slot).setByPlayer(b.copy());
					menu.clicked(from, 0, ContainerInput.QUICK_MOVE, player);
					helper.assertTrue(ItemStack.matches(a, pack.getItem(12)) && ItemStack.matches(b, menu.getSlot(slot).getItem()),
							"binding prevents replacement");
				}
			}
		} finally {
			leave(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void survivalPackCraftsAndReturnsIngredientsOnClose(GameTestHelper helper) {
		var player = joinPlayer(helper, "pack-craft");
		try {
			var menu = open(helper, player);
			menu.getSlot(GearMenu.OFFHAND).setByPlayer(new ItemStack(Items.TORCH));
			menu.getInputGridSlots().getFirst().set(new ItemStack(Items.OAK_LOG, 2));
			var result = menu.getResultSlot();
			helper.assertTrue(result.getItem().is(Items.OAK_PLANKS) && result.getItem().getCount() == 4, "2x2 output");
			menu.clicked(result.index, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(menu.getCarried().getCount() == 4, "take result");
			player.closeContainer();
			helper.assertTrue(player.getInventory().countItem(Items.OAK_LOG) == 1
					&& player.getInventory().countItem(Items.OAK_PLANKS) == 4
					&& player.getOffhandItem().is(Items.TORCH), "craft once, return leftovers, preserve offhand");
		} finally {
			leave(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void expansionAndArmorExchangeUseTheSameWindow(GameTestHelper helper) {
		var p = joinPlayer(helper, "InlinePack");
		try {
			var def = dev.g2xmc.data.GameplayData.items().get(60);
			var capacity = GearFactory.create(60, 1L);
			var vanilla = GearSlots.vanilla(def);
			if (vanilla != null) p.setItemSlot(vanilla, capacity);
			else helper.assertTrue(GearSlots.replace(p, GearSlots.custom(def), capacity), "equip storage bonus");
			var menu = open(helper, p);
			var worn = marked(helper, new ItemStack(Items.IRON_HELMET), "prior", 2);
			var spare = marked(helper, new ItemStack(Items.IRON_HELMET), "swap", 3);
			p.setItemSlot(EquipmentSlot.HEAD, worn.copy());
			p.getInventory().setItem(9, spare.copy());
			helper.assertTrue(menu.clickMenuButton(p, PackExtension.STORE + 9)
					&& p.getInventory().getItem(9).isEmpty() && ItemStack.matches(menu.extra.stack(0), spare), "store inline");
			helper.assertTrue(menu.clickMenuButton(p, PackExtension.EQUIP)
					&& ItemStack.matches(p.getItemBySlot(EquipmentSlot.HEAD), spare)
					&& ItemStack.matches(menu.extra.stack(0), worn), "swap metadata without a free inventory slot");
			if (vanilla != null) p.setItemSlot(vanilla, ItemStack.EMPTY);
			else GearSlots.replace(p, GearSlots.custom(def), ItemStack.EMPTY);
			helper.assertTrue(BackpackStorage.capacity(p) == 0 && !menu.clickMenuButton(p, PackExtension.EQUIP)
					&& menu.clickMenuButton(p, PackExtension.TAKE) && !menu.clickMenuButton(p, PackExtension.TAKE)
					&& p.containerMenu == menu && BackpackStorage.of(p).isEmpty()
					&& ItemStack.matches(backpackStack(p, Items.IRON_HELMET), worn), "overflow only withdraws once");
		} finally {
			leave(helper, p);
		}
		helper.succeed();
	}
}
