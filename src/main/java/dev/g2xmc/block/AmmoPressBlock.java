package dev.g2xmc.block;

import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.data.AmmoPressRules;
import dev.g2xmc.registry.G2Items;
import net.minecraft.world.item.Items;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Ammo press: turns scrap points into a weapon's reserve rounds.
 *
 * <p>PLAN.md section 8.5 puts reserve ammo behind the press and makes currency
 * player-bound points rather than items, so the press charges points
 * ({@code economy.json#press}) and credits the <b>weapon's own</b> reserve
 * ({@link WeaponReserve}). Feeding one gun therefore never pays for another,
 * which is what "reserves are per weapon" means in practice.
 *
 * <p>Holding a gun feeds that gun; an empty hand feeds the gun in the active
 * combat slot, because in combat mode the weapon is not in the hand at all.
 *
 * <p>The transaction is all-or-nothing: when the reserve is already full or the
 * balance cannot pay, nothing is spent.
 */
public class AmmoPressBlock extends Block {
	public AmmoPressBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		// Called by the game when the hand is empty, and also after useItemOn returned
		// TRY_WITH_EMPTY_HAND. Only the empty hand means "feed the rack"; with an item
		// in hand the item's own use must still run, so pass.
		if (!player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		// In combat mode no weapon is held at all, so the empty hand is the normal way
		// to ask for ammunition.
		return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hitResult);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hitResult) {
		// The press takes a gun (fill its reserve, or unload it with sneak) or the
		// recyclable ammo item. Anything else is not a press interaction; checked
		// before the side split so both sides agree the click was not consumed.
		if (hand == InteractionHand.MAIN_HAND && stack.is(Items.PAPER) && player.getOffhandItem().is(Items.PAPER)) {
			if (level.isClientSide()) return InteractionResult.SUCCESS;
			return player instanceof ServerPlayer sp && trialAllowed(sp) && upgrade(sp) ? sound(level, pos) : InteractionResult.FAIL;
		}
		boolean recyclable = !stack.isEmpty() && isRecyclable(stack);
		if (!stack.isEmpty() && !(stack.getItem() instanceof GunItem) && !recyclable) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (recyclable) {
			// Owner's rule: the ammo press recycles scavenged ammo (弹药回收品) into
			// material (弹药原料), which is the points currency.
			return recycle(serverPlayer, stack) ? sound(level, pos) : InteractionResult.FAIL;
		}
		if (!stack.isEmpty() && stack.getItem() instanceof GunItem gun) {
			if (player.isShiftKeyDown()) {
				// Manual unload: the same conversion the automatic 换枪 path applies.
				// Success is "rounds left the gun", not "material was paid": one
				// leftover round is worth less than a material at the press ratio,
				// so a legitimate unload can pay nothing.
				return unload(serverPlayer, stack, pos);
			}
			return operate(serverPlayer, stack, gun.definition())
					? sound(level, pos)
					: InteractionResult.FAIL;
		}
		// Empty hand: feed the gun in the active combat slot, then write the result
		// back into the rack (the slot holds a copy, so mutating it alone is lost).
		int slot = WeaponSwap.activeSlot(serverPlayer);
		ItemStack racked = slot < 0 ? ItemStack.EMPTY : WeaponSlots.loadout(serverPlayer).get(slot);
		if (!(racked.getItem() instanceof GunItem gun)) {
			serverPlayer.sendOverlayMessage(Component.literal("铸造台：手持枪械，或在战斗中选中一个武器槽"));
			return InteractionResult.FAIL;
		}
		ItemStack working = racked.copy();
		boolean changed;
		if (player.isShiftKeyDown()) {
			// The rack holds a copy, so unlike the held-gun path this must write the
			// cleared reserve back even when the unload paid nothing.
			changed = WeaponReserve.unload(serverPlayer, working).changed();
		} else {
			changed = operate(serverPlayer, working, gun.definition());
		}
		if (!changed) {
			return InteractionResult.FAIL;
		}
		PlayerProfile profile = Profiles.get(serverPlayer);
		profile.loadout = profile.loadout.with(slot, working);
		dev.g2xmc.net.CombatSyncPayload.send(serverPlayer);
		return sound(level, pos);
	}

	public static InteractionResult unload(ServerPlayer player, ItemStack gun, BlockPos pos) {
		return WeaponReserve.unload(player, gun).changed() ? sound(player.level(), pos) : InteractionResult.FAIL;
	}

	/** Whether the stack is the recyclable ammo item declared in {@code economy.json}. */
	public static boolean isRecyclable(ItemStack stack) {
		Identifier id = Identifier.tryParse(GameplayData.economyRules().recycle().item());
		if (id == null) {
			return false;
		}
		// 26.2: getValue is @Nullable; passing null into is() would NPE.
		Item recyclable = BuiltInRegistries.ITEM.getValue(id);
		return recyclable != null && stack.is(recyclable);
	}

	/**
	 * Recycles one or more 弹药回收品 into material points.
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
		long material = count * GameplayData.economyRules().recycle().scrapPerItem();
		PlayerProfile profile = Profiles.get(player);
		if (profile.scrap > Long.MAX_VALUE - material) {
			player.sendOverlayMessage(Component.literal("弹药原料余额不足以容纳整组回收品"));
			return false;
		}
		Economy.add(profile, EconomyRules.Currency.SCRAP, material);
		stack.setCount(0);
		player.sendOverlayMessage(Component.literal("回收 " + count + " 件弹药回收品 → 弹药原料 +" + material));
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

	// MC controls: offhand paper selects, stick casts loose rounds, scrap
	// forces the original table for DEF, a round feeds its kind directly.
	private static boolean trialAllowed(ServerPlayer player) {
		return dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack());
	}

	private static boolean operate(ServerPlayer player, ItemStack gun, WeaponDefinition def) {
		// Only the existing default 3-to-6 press is available outside the trial.
		if (!trialAllowed(player)) {
			return WeaponReserve.active(gun) == AmmoKind.DEF && press(player, gun, def);
		}
		ItemStack aux = player.getOffhandItem();
		AmmoKind kind = WeaponReserve.active(gun);
		if (aux.is(Items.PAPER)) {
			var all = AmmoKind.values();
			for (int i = 1; i < all.length; i++) {
				AmmoKind next = all[(kind.ordinal() + i) % all.length];
				if (WeaponReserve.select(gun, next)) {
					player.sendOverlayMessage(Component.literal("已切换 " + WeaponReserve.describe(player, def, gun, -1)));
					return true;
				}
			}
			player.sendOverlayMessage(Component.literal("请清空弹匣，或此枪仅支持标准弹"));
			return false;
		}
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

	public static boolean cast(ServerPlayer player, ItemStack gun, boolean loose) {
		if (!(gun.getItem() instanceof GunItem weapon)) return false;
		var def = weapon.definition();
		var kind = WeaponReserve.active(gun);
		var profile = Profiles.get(player);
		int batch = GameplayData.economyRules().press().rounds();
		int count = loose ? batch : Math.min(batch, WeaponReserve.capacity(player, def, gun) - WeaponReserve.of(gun));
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
	public static boolean press(Player player, ItemStack gun, WeaponDefinition def) {
		if (!(player instanceof ServerPlayer) || WeaponReserve.active(gun) != AmmoKind.DEF) return false;
		EconomyRules.Press press = GameplayData.economyRules().press();
		int cap = WeaponReserve.capacity(player, def, gun);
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
				+ WeaponReserve.describe(player, def, gun, -1)));
		return true;
	}
}
