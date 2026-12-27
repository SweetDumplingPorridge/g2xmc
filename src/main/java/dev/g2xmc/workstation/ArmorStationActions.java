package dev.g2xmc.workstation;



import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.WorkstationRules;
import dev.g2xmc.equipment.GearWorkbenchActions;
import dev.g2xmc.equipment.PlateRepair;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Progression;
import dev.g2xmc.progression.LevelCurve;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Repairs the equipped chest piece or purchases a level for the active character. */
public final class ArmorStationActions {
	public static final int ROW_REPAIR = GearWorkbenchActions.ROW_REROLL_FULL + 1;
	public static final int ROW_BUY_LEVEL = ROW_REPAIR + 1;
	public static final long LEVEL_COST_TECH = WorkstationRules.ARMOR.levelCostTech();

	private ArmorStationActions() {}

	public static int size(ServerPlayer player) {
		return ROW_BUY_LEVEL + 1;
	}

	public static Component label(ServerPlayer player, int index) {
		if (index == ROW_REPAIR) {
			return Component.translatable("menu.g2xmc.workstation.repair", PlateRepair.configuredPriceCredits());
		}
		if (index == ROW_BUY_LEVEL) {
			return Component.translatable("menu.g2xmc.workstation.level", LEVEL_COST_TECH);
		}
		return GearWorkbenchActions.label(player, WorkstationKind.ARMOR.id(), index);
	}

	/** Obey the vanilla chest slot's enchantment checks. Never dismantle or delete the plate. */
	static boolean unequip(ServerPlayer player) {
		var slot = net.minecraft.world.entity.EquipmentSlot.CHEST;
		var armor = new net.minecraft.world.inventory.ArmorSlot(player.getInventory(), player, slot, 38, 0, 0, null);
		var worn = player.getItemBySlot(slot);
		int empty = player.getInventory().getFreeSlot();
		if (worn.isEmpty() || empty < 0 || !armor.mayPickup(player)) return false;
		player.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
		player.getInventory().setItem(empty, worn);
		dev.g2xmc.equipment.ArmorPlates.clamp(player);
		Progression.publish(player);
		return true;
	}

	public static boolean apply(ServerPlayer player, int index) {
		if (player == null) return false;
		if (index == ROW_REPAIR) return PlateRepair.repair(player).repaired();
		if (index != ROW_BUY_LEVEL) {
			return GearWorkbenchActions.apply(player, WorkstationKind.ARMOR.id(), index);
		}
		PlayerProfile profile = Profiles.get(player);
		var state = profile.current();
		if (state.level < LevelCurve.MIN_LEVEL || state.level >= LevelCurve.MAX_LEVEL) return false;
		double required = LevelCurve.expToNext(state.level);
		if (!Double.isFinite(state.exp) || state.exp < 0 || state.exp >= required) return false;
		if (!Economy.spend(profile, EconomyRules.Currency.TECH, LEVEL_COST_TECH)) return false;
		// Buy one whole level. Retain fractional progress and honour the normal
		// fifth-level grants, ascension and publication path.
		return Progression.awardExp(player, required) == 1;
	}
}
