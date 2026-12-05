package dev.g2xmc.block;

import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
		// A non-gun in hand is not a press interaction. Checked before the side split
		// so both sides agree that the block did not consume the click.
		if (!stack.isEmpty() && !(stack.getItem() instanceof GunItem)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (!stack.isEmpty() && stack.getItem() instanceof GunItem gun) {
			return press(serverPlayer, stack, gun.definition())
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
		if (!press(serverPlayer, working, gun.definition())) {
			return InteractionResult.FAIL;
		}
		PlayerProfile profile = Profiles.get(serverPlayer);
		profile.loadout = profile.loadout.with(slot, working);
		dev.g2xmc.net.CombatSyncPayload.send(serverPlayer);
		return sound(level, pos);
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
	 * @return {@code false} (with nothing spent) when the reserve is full or the
	 *         balance cannot pay
	 */
	public static boolean press(Player player, ItemStack gun, WeaponDefinition def) {
		EconomyRules.Press press = GameplayData.economyRules().press();
		int cap = WeaponReserve.capacity(def);
		int current = WeaponReserve.of(gun);
		if (current >= cap) {
			player.sendSystemMessage(Component.literal("备弹已满（" + current + "/" + cap + "）"));
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		if (!Economy.spend(profile, EconomyRules.Currency.SCRAP, press.scrapCost())) {
			player.sendSystemMessage(Component.literal("废料不足：需要 " + press.scrapCost()
					+ "，持有 " + Economy.get(profile, EconomyRules.Currency.SCRAP)));
			return false;
		}
		int stored = WeaponReserve.add(gun, def, press.rounds());
		player.sendOverlayMessage(Component.literal("铸造 " + stored + " 发  "
				+ WeaponReserve.describe(def, gun, -1)));
		return true;
	}
}
