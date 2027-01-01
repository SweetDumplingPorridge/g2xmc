package dev.g2xmc.block;

import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.minecraft.server.level.ServerLevel;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.AmmoPressRules;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.registry.G2Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Ammo press: turns scrap points into an equipped weapon's reserve rounds.
 *
 * <p>PLAN.md section 8.5 puts reserve ammo behind the press and makes currency
 * player-bound points rather than items, so the press charges points
 * ({@code economy.json#press}) and credits the selected weapon's own reserve
 * ({@link WeaponReserve}). Guns live in the player's loadout as {@link GunState}
 * instances rather than as items in a hand.
 *
 * <p>The press is used outside combat. With an empty main hand it targets the
 * selected carried gun slot; a single sheet of paper in the main hand (empty
 * offhand) cycles that selection. Sneaking with an empty main hand unloads the
 * selected gun; the offhand keeps its existing paper/stick/material/round
 * controls.
 *
 * <p>The transaction is all-or-nothing: when the reserve is already full or the
 * balance cannot pay, nothing is spent.
 */
public class AmmoPressBlock extends StationBlock implements net.minecraft.world.level.block.EntityBlock {
	@Override
	public DisassemblyMachineBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DisassemblyMachineBlockEntity(pos, state);
	}

	public AmmoPressBlock(Properties properties) {
		super(properties, Block.box(0, 0, 1, 16, 16, 15));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		// Called by the game when the hand is empty, and also after useItemOn returned
		// TRY_WITH_EMPTY_HAND. Only the empty hand means "use the rack"; with an item
		// in hand the item's own use must still run, so pass.
		if (!player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hitResult);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hitResult) {
		boolean mainHand = hand == InteractionHand.MAIN_HAND;
		ItemStack offhand = player.getOffhandItem();
		boolean upgradeClick = mainHand && stack.is(Items.PAPER) && offhand.is(Items.PAPER);
		boolean cycleClick = mainHand && stack.is(Items.PAPER) && offhand.isEmpty();
		boolean recyclable = !stack.isEmpty() && isRecyclable(stack);
		if (!upgradeClick && !cycleClick && !recyclable && !stack.isEmpty()) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (!dev.g2xmc.combat.ActionGate.canAct(serverPlayer)) return InteractionResult.FAIL;
		if (CombatState.isActive(serverPlayer.getUUID())) {
			serverPlayer.sendOverlayMessage(Component.literal("请先退出战斗模式再使用弹药台"));
			return InteractionResult.FAIL;
		}
		if (!(level instanceof ServerLevel serverLevel) || !pos.closerToCenterThan(player.position(), 8.0)
				|| !serverLevel.getBlockState(pos).is(this)
				|| !FacilityBindings.bind(serverLevel, pos, Facility.AMMO_RECYCLING_STATION)) {
			serverPlayer.sendOverlayMessage(Component.literal("请在附近的通讯台激活弹药工坊信道"));
			return InteractionResult.FAIL;
		}
		if (upgradeClick) {
			return upgrade(serverPlayer) ? sound(level, pos) : InteractionResult.FAIL;
		}
		if (cycleClick) {
			return cycleSelection(serverPlayer, level, pos);
		}
		if (recyclable && !stack.is(G2Items.AMMO_RECYCLABLE)) {
			return TradeMenu.open(serverPlayer, pos, TradeMenu.Kind.PRESS) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
		}
		if (recyclable) {
			return recycle(serverPlayer, stack) ? sound(level, pos) : InteractionResult.FAIL;
		}
		if (offhand.isEmpty() && !player.isShiftKeyDown()) {
			return AmmoMenu.open(serverPlayer, pos) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
		}
		PlayerProfile profile = Profiles.get(serverPlayer);
		int slot = targetSlot(serverPlayer);
		GunState gun = slot < 0 ? GunState.EMPTY : profile.loadout.get(slot);
		if (gun == null || gun.isEmpty()) {
			serverPlayer.sendOverlayMessage(Component.literal("弹药台：没有已配装的枪械"));
			return InteractionResult.FAIL;
		}
		boolean changed;
		if (player.isShiftKeyDown()) {
			// Manual unload: converts the selected gun's reserve into material with
			// the same loss rule as the automatic swap unload.
			changed = WeaponReserve.unload(serverPlayer, gun).changed();
		} else {
			changed = operate(serverPlayer, gun, gun.definition(), slot);
		}
		if (!changed) {
			return InteractionResult.FAIL;
		}
		dev.g2xmc.net.CombatSyncPayload.send(serverPlayer);
		return sound(level, pos);
	}

	/** Loadout slot the press will act on for this player, or -1 when none carries a gun. */
	public static int targetSlot(Player player) {
		WeaponLoadout loadout = Profiles.get(player).loadout;
		int stored = Profiles.get(player).pressTarget;
		if (stored >= 0 && isGun(loadout.get(stored))) {
			return stored;
		}
		for (int slot = 0; slot < WeaponLoadout.SIZE; slot++) {
			if (slot != WeaponLoadout.MELEE && isGun(loadout.get(slot))) {
				Profiles.get(player).pressTarget = slot;
				return slot;
			}
		}
		Profiles.get(player).pressTarget = -1;
		return -1;
	}

	/** Selects the next occupied carried gun slot; returns false when there is nothing else. */
	public static boolean cycleTarget(ServerPlayer player) {
		int current = targetSlot(player);
		if (current < 0) {
			return false;
		}
		WeaponLoadout loadout = Profiles.get(player).loadout;
		for (int step = 1; step < WeaponLoadout.SIZE; step++) {
			int candidate = (current + step) % WeaponLoadout.SIZE;
			if (candidate == WeaponLoadout.MELEE || !isGun(loadout.get(candidate))) {
				continue;
			}
			if (candidate == current) {
				return false;
			}
			Profiles.get(player).pressTarget = candidate;
			return true;
		}
		return false;
	}

	/** Clears a player's press selection (used by tests and session resets). */
	public static void clearTarget(Player player) {
		Profiles.get(player).pressTarget = -1;
	}

	private static boolean isGun(GunState gun) {
		return gun != null && !gun.isEmpty();
	}

	private static InteractionResult cycleSelection(ServerPlayer player, Level level, BlockPos pos) {
		int current = targetSlot(player);
		if (current < 0) {
			player.sendOverlayMessage(Component.literal("弹药台：没有已配装的枪械"));
			return InteractionResult.FAIL;
		}
		if (!cycleTarget(player)) {
			player.sendOverlayMessage(Component.literal("弹药台：只有" + slotName(current) + "有枪械"));
			return InteractionResult.FAIL;
		}
		int next = targetSlot(player);
		GunState gun = Profiles.get(player).loadout.get(next);
		player.sendOverlayMessage(Component.literal("弹药台：已选中" + slotName(next) + " " + gun.model()));
		return sound(level, pos);
	}

	private static String slotName(int slot) {
		if (slot == WeaponLoadout.MAIN_FIRST) {
			return "主武器1";
		}
		if (slot == WeaponLoadout.MAIN_FIRST + 1) {
			return "主武器2";
		}
		if (slot == WeaponLoadout.SIDEARM) {
			return "副武器";
		}
		return "武器槽" + (slot + 1);
	}

	public static InteractionResult unload(ServerPlayer player, GunState gun, BlockPos pos) {
		if (gun == null || gun.isEmpty()) {
			return InteractionResult.FAIL;
		}
		return WeaponReserve.unload(player, gun).changed() ? sound(player.level(), pos) : InteractionResult.FAIL;
	}

	/** Only salvage and the admin fixture. Never auto-disassemble equipment or upgrades. */
	public static boolean isRecyclable(ItemStack stack) {
		if (stack.isEmpty()) return false;
		int catalogueId = G2Items.catalogueId(stack.getItem());
		if (catalogueId != 0) return GameplayData.economyRules().loot().salvage().contains(catalogueId)
				&& RecycleAmount.of(stack) > 0;
		Identifier id = Identifier.tryParse(GameplayData.economyRules().recycle().item());
		if (id == null) {
			return false;
		}
		// 26.2: getValue is @Nullable; passing null into is() would NPE.
		Item recyclable = BuiltInRegistries.ITEM.getValue(id);
		return recyclable != null && stack.is(recyclable);
	}

	/**
	 * Recycles one stack at the same per-piece rate as the disassembly machine.
	 *
	 * @return {@code false} if the stack cannot be recycled or the whole credit does not fit
	 */
	public static boolean recycle(ServerPlayer player, ItemStack stack) {
		if (!isRecyclable(stack)) {
			return false;
		}
		int count = stack.getCount();
		if (count <= 0) {
			return false;
		}
		boolean fixture = stack.is(G2Items.AMMO_RECYCLABLE);
		long unit = recycleUnit(player, stack);
		PlayerProfile profile = Profiles.get(player);
		if (unit <= 0 || unit > (Long.MAX_VALUE - profile.scrap) / count) {
			player.sendOverlayMessage(Component.literal("弹药原料余额不足以容纳整组回收品"));
			return false;
		}
		long material = unit * count;
		long balanceBefore = profile.scrap;
		long credited = Economy.add(profile, EconomyRules.Currency.SCRAP, material) - balanceBefore;
		stack.setCount(0);
		if (!fixture) CommissionBoard.progress(player, CommissionBoard.Kind.DISASSEMBLE, credited);
		player.sendOverlayMessage(Component.literal("回收 " + count + " 件杂物 → 弹药原料 +" + material));
		return true;
	}

	public static boolean upgrade(ServerPlayer player) {
		var profile = Profiles.get(player);
		if (profile.pressLevel >= AmmoPressRules.CAP || !Economy.spend(profile, EconomyRules.Currency.TECH, AmmoPressRules.TECH)) {
			player.sendOverlayMessage(Component.literal("已满级或科研点不足（3500）"));
			return false;
		}
		profile.pressLevel++;
		player.sendOverlayMessage(Component.literal("弹药铸造 LV" + profile.pressLevel));
		return true;
	}

	// Offhand controls: paper cycles ammo kinds, stick casts loose rounds,
	// material casts by the conversion table, a round item feeds its kind.
	private static boolean operate(ServerPlayer player, GunState gun, WeaponDefinition def, int slot) {
		ItemStack aux = player.getOffhandItem();
		AmmoKind kind = WeaponReserve.active(gun);
		if (aux.is(Items.PAPER)) {
			var all = AmmoKind.values();
			for (int i = 1; i < all.length; i++) {
				AmmoKind next = all[(kind.ordinal() + i) % all.length];
				if (WeaponReserve.select(gun, next)) {
					player.sendOverlayMessage(Component.literal("已切换 " + WeaponReserve.describe(player, def, gun, slot)));
					return true;
				}
			}
			player.sendOverlayMessage(Component.literal("请清空弹匣，或此枪仅支持标准弹"));
			return false;
		}
		if (!aux.is(Items.STICK) && WeaponReserve.unlimited(def, slot, gun)) return false;
		for (var entry : G2Items.ROUNDS.entrySet()) {
			if (aux.is(entry.getValue())) {
				if (kind != entry.getKey() || WeaponReserve.add(player, gun, def, 1) != 1) return false;
				aux.shrink(1);
				return true;
			}
		}
		if (kind == AmmoKind.DEF && !aux.is(Items.STICK) && !aux.is(G2Items.AMMO_SCRAP))
			return press(player, gun, def);
		return cast(player, gun, aux.is(Items.STICK));
	}

	private static int carriedSlot(Player player, GunState gun) {
		var loadout = Profiles.get(player).loadout;
		for (int i = 0; i < WeaponLoadout.MELEE; i++) if (loadout.get(i) == gun) return i;
		return -1;
	}

	public static boolean cast(ServerPlayer player, GunState gun, boolean loose) {
		if (gun == null || gun.isEmpty()) return false;
		WeaponDefinition def = gun.definition();
		if (!loose && WeaponReserve.unlimited(def, carriedSlot(player, gun), gun)) return false;
		var kind = WeaponReserve.active(gun);
		var profile = Profiles.get(player);
		int batch = GameplayData.economyRules().press().rounds();
		int count = loose ? batch : Math.min(batch, WeaponReserve.capacity(player, def, gun) - WeaponReserve.of(gun) - gun.loadedForModel(true));
		if (count <= 0) return false;
		int cost = AmmoPressRules.cost(def.id(), kind, count, profile.pressLevel);
		if (cost == 0 || !Economy.spend(profile, EconomyRules.Currency.SCRAP, cost)) {
			player.sendOverlayMessage(Component.literal(cost == 0 ? "此枪无法铸造该弹种" : "需要弹药原料 " + cost));
			return false;
		}
		if (loose) player.getInventory().placeItemBackInInventory(new ItemStack(G2Items.ROUNDS.get(kind), count));
		else WeaponReserve.add(player, gun, def, count);
		player.sendOverlayMessage(Component.literal("LV" + profile.pressLevel + " " + kind.id() + " +" + count + " 原料 -" + cost));
		return true;
	}

	private static InteractionResult sound(Level level, BlockPos pos) {
		level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 1.3f);
		return InteractionResult.SUCCESS_SERVER;
	}

	/**
	 * Presses one batch into {@code gun}'s reserve.
	 *
	 * <p>Static and inventory-free apart from the profile, so a GameTest can drive
	 * it without a block in the world.
	 *
	 * @return {@code false} (with nothing spent) when a full batch does not fit or the
	 *         balance cannot pay
	 */
	public static boolean press(Player player, GunState gun, WeaponDefinition def) {
		if (!(player instanceof ServerPlayer) || gun == null || gun.isEmpty()
				|| WeaponReserve.active(gun) != AmmoKind.DEF || WeaponReserve.unlimited(def, carriedSlot(player, gun), gun)) return false;
		EconomyRules.Press press = GameplayData.economyRules().press();
		int cap = WeaponReserve.capacity(player, def, gun) - gun.loadedForModel(true);
		int current = WeaponReserve.of(gun);
		if (cap - current < press.rounds()) {
			player.sendSystemMessage(Component.literal("备弹空间不足一批（" + current + "/" + cap + "）"));
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		if (!Economy.spend(profile, EconomyRules.Currency.SCRAP, press.scrapCost())) {
			player.sendSystemMessage(Component.literal("废料不足：需要 " + press.scrapCost()
					+ "，持有 " + Economy.get(profile, EconomyRules.Currency.SCRAP)));
			return false;
		}
		int stored = WeaponReserve.add(player, gun, def, press.rounds());
		player.sendOverlayMessage(Component.literal("铸造 " + stored + " 发  "
				+ WeaponReserve.describe(player, def, gun, carriedSlot(player, gun))));
		return true;
	}
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos,
			boolean movedByPiston) {
		FacilityBindings.unbind(level, pos);
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
	}

	static long recycleUnit(ServerPlayer player, ItemStack stack) {
		return stack.is(G2Items.AMMO_RECYCLABLE) ? GameplayData.economyRules().recycle().scrapPerItem()
				: DisassemblyMachineBlockEntity.scrapWithGear(player, stack, RecycleAmount.of(stack));
	}
}
