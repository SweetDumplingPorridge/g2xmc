package dev.g2xmc.combat;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A weapon item that owns no combat numbers: it only carries a weapon id and
 * reads every value from {@link GameplayData}. The definition table is the
 * single source of truth, so balancing no longer requires touching item code.
 *
 * <p>Magazine rounds still live in a data component on the stack (so they
 * survive inventory moves and world reloads); the capacity comes from the
 * definition.
 */
public final class GunItem extends Item {
	private final WeaponDefinition definition;

	public GunItem(Properties properties, String weaponId) {
		super(properties);
		WeaponDefinition def = GameplayData.weapon(weaponId);
		if (def == null) {
			throw new IllegalArgumentException("no weapon definition for '" + weaponId + "'");
		}
		this.definition = def;
	}

	public WeaponDefinition definition() {
		return this.definition;
	}

	public int magazine() {
		return this.definition.mc().magazine();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (player.isShiftKeyDown()) {
			return reload(serverLevel, serverPlayer, stack) ? InteractionResult.CONSUME : InteractionResult.FAIL;
		}
		return shoot(serverLevel, serverPlayer, stack) ? InteractionResult.CONSUME : InteractionResult.FAIL;
	}

	private boolean shoot(ServerLevel level, ServerPlayer player, ItemStack stack) {
		WeaponDefinition.Mc mc = this.definition.mc();
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		if (rounds <= 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.4f, 1.8f);
			player.sendSystemMessage(Component.literal("弹匣已空（潜行 + 右键换弹）"));
			player.getCooldowns().addCooldown(stack, mc.emptyMagazineCooldownTicks());
			return false;
		}

		player.getCooldowns().addCooldown(stack, mc.fireRateTicks());
		stack.set(G2Components.MAGAZINE, rounds - 1);
		player.sendOverlayMessage(Component.literal("弹匣 " + (rounds - 1) + "/" + mc.magazine()));

		float finalDamage = mc.damage();
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		// STR adds 4% gun damage per point; kept small on purpose in the slice.
		finalDamage *= (float) (1.0 + state.stat("str") * 0.04);

		Hitscan.fire(player, finalDamage, mc.range(), mc.noise());
		return true;
	}

	private boolean reload(ServerLevel level, ServerPlayer player, ItemStack stack) {
		WeaponDefinition.Mc mc = this.definition.mc();
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		if (rounds >= mc.magazine()) {
			player.sendSystemMessage(Component.literal("弹匣已满"));
			return false;
		}
		int needed = mc.magazine() - rounds;
		int available = countAmmo(player);
		boolean creative = player.getAbilities().instabuild;
		if (!creative && available < needed) {
			player.sendSystemMessage(Component.literal("弹药不足：需要 " + needed + "，持有 " + available));
			return false;
		}
		if (!creative) {
			consumeAmmo(player, needed);
		}
		stack.set(G2Components.MAGAZINE, mc.magazine());
		player.sendOverlayMessage(Component.literal("已换弹 " + mc.magazine() + "/" + mc.magazine()));
		player.getCooldowns().addCooldown(stack, mc.reloadTicks());
		level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7f, 0.8f);
		NoiseBus.emit(level, player.position(), NoiseKind.RELOAD, 0.5);
		return true;
	}

	private static int countAmmo(ServerPlayer player) {
		int total = 0;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(G2Items.AMMO_LIGHT)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void consumeAmmo(ServerPlayer player, int amount) {
		int left = amount;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(G2Items.AMMO_LIGHT)) {
				continue;
			}
			int take = Math.min(left, stack.getCount());
			stack.shrink(take);
			left -= take;
		}
	}
}
