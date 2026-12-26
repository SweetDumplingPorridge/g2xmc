package dev.g2xmc.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.GearSlots;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Inactive characters own item stacks, but only refer to guns in the player's armory. */
public record CharacterInventory(List<ItemStack> items, int selected, GearSlots gear,
		BackpackStorage backpack, EmergencySlot.State treatment, ItemStack melee, List<Optional<UUID>> guns) {
	// 0..35 bag and hotbar, 36..39 mapped armor, 40 offhand. Body/saddle belong to mounts.
	private static final int COUNT = Inventory.SLOT_OFFHAND + 1;
	static final Codec<CharacterInventory> CODEC = RecordCodecBuilder.create(i -> i.group(
			ItemStack.OPTIONAL_CODEC.listOf(COUNT, COUNT).fieldOf("items").forGetter(CharacterInventory::items),
			Codec.intRange(0, Inventory.SELECTION_SIZE - 1).fieldOf("selected").forGetter(CharacterInventory::selected),
			GearSlots.CODEC.fieldOf("gear").forGetter(CharacterInventory::gear),
			BackpackStorage.CODEC.fieldOf("backpack").forGetter(CharacterInventory::backpack),
			EmergencySlot.CODEC.fieldOf("treatment").forGetter(CharacterInventory::treatment),
			ItemStack.OPTIONAL_CODEC.fieldOf("melee").forGetter(CharacterInventory::melee),
			WeaponLoadout.SLOTS_CODEC.fieldOf("guns").forGetter(CharacterInventory::guns)
	).apply(i, CharacterInventory::new));

	private static CharacterInventory capture(ServerPlayer player, WeaponLoadout rack) {
		var inventory = player.getInventory();
		var items = new ArrayList<ItemStack>(COUNT);
		for (int i = 0; i < COUNT; i++) items.add(inventory.getItem(i).copy());
		return new CharacterInventory(List.copyOf(items), inventory.getSelectedSlot(), GearSlots.get(player),
				BackpackStorage.of(player), EmergencySlot.state(player), rack.melee(), rack.encodedSlots());
	}

	public static void switchTo(ServerPlayer player, PlayerProfile profile, String id) {
		var outgoing = profile.current();
		var incoming = profile.of(id);
		var rack = profile.loadout;
		var inventory = player.getInventory();
		CombatEating.cancel(player, CombatEating.Cancel.SESSION_ENDED);
		if (player.isUsingItem()) player.stopUsingItem();
		WeaponSwap.clear(player.getUUID());
		var saved = capture(player, rack);
		var next = incoming.stowed.orElse(null);
		for (int slot = 0; slot < WeaponLoadout.GUN_SLOTS; slot++) rack.store(slot);
		if (next != null) {
			var allowed = GameplayData.character(id).sidearm();
			for (int slot = 0; slot < next.guns.size(); slot++) {
				if (next.guns.get(slot).isEmpty()) continue;
				var gun = rack.armory().find(next.guns.get(slot).get());
				// A gun exchanged for research while this character rested is gone.
				if (!gun.isEmpty() && rack.slotOf(gun.id()) < 0 && gun.definition() != null
						&& WeaponSlots.refusal(slot, gun, allowed) == null) rack.equip(slot, gun);
			}
		}
		ArmoryService.normalize(player, id, true);
		rack.setMelee(next == null ? ItemStack.EMPTY : next.melee);
		if (CombatState.isActive(player.getUUID())) WeaponSwap.equip(player, WeaponSlots.firstOccupied(rack));
		outgoing.stowed = Optional.of(saved);
		incoming.stowed = Optional.empty();
		for (int i = 0; i < COUNT; i++) inventory.setItem(i, next == null ? ItemStack.EMPTY : next.items.get(i));
		inventory.setSelectedSlot(next == null ? 0 : next.selected);
		player.setAttached(GearSlots.ATTACHMENT, next == null ? GearSlots.empty() : next.gear);
		player.setAttached(BackpackStorage.ATTACHMENT, next == null ? BackpackStorage.empty() : next.backpack);
		EmergencySlot.restore(player, next == null ? EmergencySlot.State.empty() : next.treatment);
		inventory.setChanged();
		if (player.connection != null) {
			player.connection.send(new ClientboundSetHeldSlotPacket(inventory.getSelectedSlot()));
			player.inventoryMenu.broadcastFullState();
			if (player.containerMenu != player.inventoryMenu) player.containerMenu.broadcastFullState();
		}
	}
}
