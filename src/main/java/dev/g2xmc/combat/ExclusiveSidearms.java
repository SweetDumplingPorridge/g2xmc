package dev.g2xmc.combat;

import java.util.Map;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Locked physical sidearms for Aya (camera) and Ten (revolve).
 *
 * <p>The weapon rack is account-shared, but these two guns belong to the
 * character, not the player: they are granted on switch and on first join to
 * slot 2, never enter the inventory, and are parked in a player-scoped
 * persistent attachment while their owner is inactive. Parking the whole
 * {@link ItemStack} preserves magazine, reserve, attachments and any other
 * components, so switching away and back neither refills nor swallows them.
 *
 * <p>{@link #plan} is pure: callers compute the next state first and only
 * commit after confirming that any incompatible player gun can be returned to
 * the inventory. That keeps a full inventory an all-or-nothing refusal.
 */
public final class ExclusiveSidearms {
	public static final String AYA = "aya";
	public static final String TEN = "ten";
	public static final String CAMERA = "camera";
	public static final String REVOLVE = "revolve";

	private static final Map<String, String> BY_CHARACTER = Map.of(AYA, CAMERA, TEN, REVOLVE);
	private static final Map<String, String> BY_WEAPON = Map.of(CAMERA, AYA, REVOLVE, TEN);

	/** Persistent per-character parking slots for the two locked sidearms. */
	public record State(ItemStack aya, ItemStack ten) {
		public static final State EMPTY = new State(ItemStack.EMPTY, ItemStack.EMPTY);

		public static final Codec<State> CODEC = RecordCodecBuilder.<State>create(instance -> instance.group(
				ItemStack.OPTIONAL_CODEC.optionalFieldOf("aya", ItemStack.EMPTY).forGetter(State::aya),
				ItemStack.OPTIONAL_CODEC.optionalFieldOf("ten", ItemStack.EMPTY).forGetter(State::ten))
				.apply(instance, State::new));

		public State {
			aya = copyOrEmpty(aya);
			ten = copyOrEmpty(ten);
		}

		public static State empty() {
			return EMPTY;
		}

		@Override
		public ItemStack aya() {
			return copyOrEmpty(aya);
		}

		@Override
		public ItemStack ten() {
			return copyOrEmpty(ten);
		}

		public ItemStack get(String characterId) {
			if (characterId == null) {
				return ItemStack.EMPTY;
			}
			return copyOrEmpty(switch (characterId) {
				case AYA -> aya;
				case TEN -> ten;
				default -> ItemStack.EMPTY;
			});
		}

		public State with(String characterId, ItemStack stack) {
			if (characterId == null) {
				return this;
			}
			ItemStack copy = copyOrEmpty(stack);
			return switch (characterId) {
				case AYA -> new State(copy, ten);
				case TEN -> new State(aya, copy);
				default -> this;
			};
		}
	}

	/**
	 * The result of planning a slot-2 change. {@code returned} is a normal
	 * character's gun that must go back to the inventory; an exclusive gun is
	 * never placed there.
	 */
	public record Plan(State state, ItemStack sidearm, ItemStack returned) {
		public Plan {
			state = state == null ? State.empty() : state;
			sidearm = copyOrEmpty(sidearm);
			returned = copyOrEmpty(returned);
		}

		public boolean returnsToInventory() {
			return !returned.isEmpty();
		}

		public boolean changed(State beforeState, ItemStack beforeSidearm) {
			State before = beforeState == null ? State.empty() : beforeState;
			return !ItemStack.matches(before.aya(), state.aya())
					|| !ItemStack.matches(before.ten(), state.ten())
					|| !ItemStack.matches(beforeSidearm, sidearm);
		}
	}

	public static final AttachmentType<State> ATTACHMENT = AttachmentRegistry.<State>builder()
			.persistent(State.CODEC)
			.copyOnDeath()
			.initializer(State::empty)
			.buildAndRegister(G2xmc.id("exclusive_sidearms"));

	private ExclusiveSidearms() {
	}

	/** Registers {@link #ATTACHMENT} during mod initialisation. */
	public static void init() {
		// Class initialisation registers ATTACHMENT.
	}

	public static State state(Player player) {
		Objects.requireNonNull(player, "player");
		return player.getAttachedOrCreate(ATTACHMENT, State::empty);
	}

	public static void setState(Player player, State state) {
		Objects.requireNonNull(player, "player");
		player.setAttached(ATTACHMENT, state == null ? State.empty() : state);
	}

	public static String exclusiveWeapon(String characterId) {
		return characterId == null ? null : BY_CHARACTER.get(characterId);
	}

	public static boolean isExclusiveCharacter(String characterId) {
		return exclusiveWeapon(characterId) != null;
	}

	public static boolean isExclusiveWeapon(String weaponId) {
		return weaponId != null && BY_WEAPON.containsKey(weaponId);
	}

	public static String ownerOfWeapon(String weaponId) {
		return weaponId == null ? null : BY_WEAPON.get(weaponId);
	}

	/** Owner character id of an exclusive sidearm stack, or {@code null}. */
	public static String ownerOf(ItemStack stack) {
		if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof GunItem gun)) {
			return null;
		}
		return ownerOfWeapon(gun.definition().id());
	}

	public static boolean isExclusive(ItemStack stack) {
		return ownerOf(stack) != null;
	}

	public static boolean isOwner(String characterId, ItemStack stack) {
		return characterId != null && characterId.equals(ownerOf(stack));
	}

	/** Initial equipment for an owner who has no parked sidearm. */
	public static ItemStack fresh(String characterId) {
		String weaponId = exclusiveWeapon(characterId);
		if (weaponId == null) {
			return ItemStack.EMPTY;
		}
		return new ItemStack(G2Items.gunItem(weaponId));
	}

	/**
	 * Computes the slot-2 state for {@code targetCharacter} without touching the
	 * player.
	 *
	 * <p>An exclusive gun already on the rack is parked under its owner first, so
	 * it can never be returned to the inventory. An incompatible player gun is
	 * moved to {@link Plan#returned()}. An exclusive target then restores its
	 * parked gun (components intact) or receives a fresh one on first use.
	 */
	public static Plan plan(State stored, ItemStack currentSidearm, String targetCharacter) {
		State next = stored == null ? State.empty() : stored;
		ItemStack slot = copyOrEmpty(currentSidearm);
		ItemStack returned = ItemStack.EMPTY;

		String holder = ownerOf(slot);
		if (holder != null) {
			next = next.with(holder, slot);
			slot = ItemStack.EMPTY;
		}

		if (!slot.isEmpty() && !dev.g2xmc.character.CharacterSwitch.sidearmCompatible(targetCharacter, slot)) {
			returned = slot;
			slot = ItemStack.EMPTY;
		}

		if (isExclusiveCharacter(targetCharacter) && slot.isEmpty()) {
			ItemStack parked = next.get(targetCharacter);
			if (!parked.isEmpty() && isOwner(targetCharacter, parked)) {
				slot = parked;
				next = next.with(targetCharacter, ItemStack.EMPTY);
			} else if (parked.isEmpty()) {
				slot = fresh(targetCharacter);
			}
		}

		return new Plan(next, slot, returned);
	}

	public static boolean apply(ServerPlayer player, PlayerProfile profile, Plan plan, boolean announceReturn) {
		if (plan.returnsToInventory()) {
			int free = player.getInventory().getFreeSlot();
			if (free < 0) {
				return false;
			}
			player.getInventory().setItem(free, plan.returned().copy());
		}
		setState(player, plan.state());
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, plan.sidearm());
		if (announceReturn && plan.returnsToInventory()) {
			player.sendSystemMessage(Component.literal("副武器 " + plan.returned().getHoverName().getString()
					+ " 已收回背包（当前角色不允许携带）"));
		}
		return true;
	}

	private static ItemStack copyOrEmpty(ItemStack stack) {
		return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
	}
}
