package dev.g2xmc.combat;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.loot.ArmoryFinds;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Server-authoritative armory operations. Menu/session validation is the
 * caller's responsibility; camp authorization and all item/point mutations are
 * re-checked here.
 */
public final class ArmoryService {
	public static final String STARTER_MODEL = "smg";
	public static final String PISTOL_MODEL = "light_pistol";


	public static final double ARMORY_RANGE = 32.0;
	public static final String SEARCH_MARKER = "g2xmc_search";

	private ArmoryService() {
	}

	/** First successful armory opening: one starter SMG and its one-time ammo. */
	public static String open(ServerPlayer player) {
		String bad = validPlayer(player);
		if (bad != null) return bad;
		String denied = requireArmory(player);
		if (denied != null) return denied;
		PlayerProfile profile = Profiles.get(player);
		Armory armory = profile.loadout.armory();
		if (!armory.claimed()) {
			armory.add(GunState.create(STARTER_MODEL, GunState.Origin.STARTER));
			armory.markClaimed();
			armory.setPendingAmmo(starterAmmo());
		}
		claimStarterAmmo(player, armory);
		return "";
	}

	/**
	 * Moves pending starter rounds into the shared reserve for the starter model,
	 * leaving any excess that does not fit under the current cap.
	 */
	private static void claimStarterAmmo(ServerPlayer player, Armory armory) {
		int pending = armory.pendingAmmo();
		if (pending <= 0) return;
		WeaponDefinition def = GameplayData.weapon(STARTER_MODEL);
		if (def == null) return;
		GunState gun = findModel(armory.guns(), STARTER_MODEL);
		if (gun.isEmpty()) return;
		int current = gun.reserve().count(AmmoKind.DEF);
		int room = Math.max(0, WeaponReserve.capacity(player, def)
				- current - gun.loadedForModel(true));
		int stored = Math.min(pending, room);
		if (stored <= 0) return;
		gun.setReserve(gun.reserve().withCount(AmmoKind.DEF, current + stored));
		armory.setPendingAmmo(pending - stored);
	}

	/** Records one field-search gun in the private armory. */
	public static String search(ServerPlayer player, String model) {
		String bad = validPlayer(player);
		if (bad != null) return bad;
		if (model == null || model.isBlank()) return "枪型无效";
		if (GameplayData.weapon(model) == null) return "未知枪型";
		if (ExclusiveSidearms.isExclusiveWeapon(model)) return "专属副武器不会出现在搜索中";
		Profiles.get(player).loadout.armory().add(GunState.create(model, GunState.Origin.SEARCH));
		return "";
	}

	/** Equips (or moves the reference of) a gun from the armory into a legal slot. */
	public static String equip(ServerPlayer player, UUID gunId, int slot) {
		String bad = validPlayer(player);
		if (bad != null) return bad;
		String denied = requireArmory(player);
		if (denied != null) return denied;
		if (gunId == null) return "枪械不存在";
		if (slot < 0 || slot >= WeaponLoadout.MELEE) return "没有这个武器槽";
		PlayerProfile profile = Profiles.get(player);
		WeaponLoadout loadout = profile.loadout;
		if (loadout.onLoan(gunId)) return "随行队员正在使用该枪，请先撤回";
		int equippedSlot = loadout.slotOf(gunId);
		if (equippedSlot == slot) return "";
		GunState gun = equippedSlot >= 0 ? loadout.get(equippedSlot) : loadout.armory().find(gunId);
		if (gun.isEmpty()) return "个人枪库中没有这把枪";
		if (gun.definition() == null) return "未知枪械";
		String refusal = WeaponSlots.refusal(slot, gun, WeaponSlots.allowedSidearms(player));
		if (refusal != null) return refusal;
		if (WeaponLoadout.isMain(slot) && equippedSlot < 0 && gun.model().equals(loadout.get(1 - slot).model())
				&& profile.current().talentLevel("special_098") == 0) return "同时装备同型号主武器需要「情有独钟」";
		profile.loadout = loadout.equip(slot, gun);
		if (slot == WeaponLoadout.SIDEARM && PISTOL_MODEL.equals(gun.model())) {
			profile.loadout.armory().preferLightPistol(gun.id());
		}
		sync(player);
		return "";
	}

	/** Stows an equipped gun into the armory, preserving attachments and unloading. */
	public static String store(ServerPlayer player, UUID gunId) {
		String bad = validPlayer(player);
		if (bad != null) return bad;
		String denied = requireArmory(player);
		if (denied != null) return denied;
		if (gunId == null) return "枪械不存在";
		PlayerProfile profile = Profiles.get(player);
		WeaponLoadout loadout = profile.loadout;
		if (loadout.onLoan(gunId)) return "随行队员正在使用该枪，请先撤回";
		int slot = loadout.slotOf(gunId);
		if (slot < 0) {
			return loadout.armory().find(gunId).isEmpty() ? "未找到该枪" : "该枪已在枪库中";
		}
		GunState gun = loadout.get(slot);
		if (ExclusiveSidearms.isExclusive(gun)) {
			return "专属副武器已锁定，不能归库";
		}
		loadout.store(slot);
		sync(player);
		return "";
	}

	/** Exchanges one eligible search-found duplicate gun for research points. */
	public static String exchange(ServerPlayer player, UUID gunId, int price) {
		String bad = validPlayer(player);
		if (bad != null) return bad;
		String denied = requireArmory(player);
		if (denied != null) return denied;
		if (gunId == null) return "枪械不存在";
		if (price <= 0) return "兑换报价无效";
		PlayerProfile profile = Profiles.get(player);
		WeaponLoadout loadout = profile.loadout;
		if (loadout.onLoan(gunId)) return "随行队员正在使用该枪，请先撤回";
		if (loadout.slotOf(gunId) >= 0) {
			return "已装备的枪不能兑换，请先归库";
		}
		Armory armory = loadout.armory();
		GunState gun = armory.find(gunId);
		if (gun.isEmpty()) return "个人枪库中没有这把枪";
		if (gun.origin() != GunState.Origin.SEARCH) {
			return "只有搜索所得的武器可以兑换";
		}
		long expected = weaponExchangePrice(gun.model());
		if (expected <= 0) return "该武器没有回收价";
		if (price != expected) return "兑换报价已失效，请重新确认";
		if (!gun.attachments().isEmpty() || hasParts(gun.parts())) {
			return "请先卸下安装件再兑换";
		}
		if (!hasAnotherSameModel(armory, gun)) {
			return "至少要保留一把同型号武器";
		}
		if (profile.tech > Long.MAX_VALUE - expected) {
			return "科研点余额已满，无法兑换";
		}
		armory.remove(gunId);
		Economy.add(profile, EconomyRules.Currency.TECH, expected);
		return "";
	}

	/** Exchanges one search-marked attachment stack item for research points. */
	public static String exchangePart(ServerPlayer player, int inventorySlot, int percent) {
		String bad = validPlayer(player);
		if (bad != null) return bad;
		String denied = requireArmory(player);
		if (denied != null) return denied;
		if (inventorySlot < 0 || inventorySlot >= Inventory.INVENTORY_SIZE) {
			return "物品栏位置无效";
		}
		if (percent != partExchangePercent()) {
			return "兑换比例已失效，请重新确认";
		}
		Inventory inventory = player.getInventory();
		ItemStack stack = inventory.getItem(inventorySlot);
		if (stack.isEmpty()) return "该位置没有配件";
		Attachment definition = AttachmentItems.of(stack);
		if (definition == null) return "该物品不是可兑换配件";
		if (!isSearchFound(stack)) return "只有搜索所得的配件可以兑换";
		long value = partExchangeValue(definition, percent);
		if (value <= 0) return "该配件没有回收价或兑换价值不足";
		PlayerProfile profile = Profiles.get(player);
		if (profile.tech > Long.MAX_VALUE - value) {
			return "科研点余额已满，无法兑换";
		}
		Economy.add(profile, EconomyRules.Currency.TECH, value);
		stack.shrink(1);
		if (stack.isEmpty()) {
			inventory.setItem(inventorySlot, ItemStack.EMPTY);
		}
		if (player.containerMenu != null) {
			player.containerMenu.broadcastChanges();
		}
		return "";
	}

	public static int starterAmmo() {
		WeaponDefinition def = GameplayData.weapon(STARTER_MODEL);
		return def == null ? 0 : def.mc().magazine();
	}

	public static int exchangePrice(ServerPlayer player, UUID id) {
		WeaponLoadout loadout = Profiles.get(player).loadout;
		GunState gun = loadout.armory().find(id);
		if (gun.isEmpty() || loadout.onLoan(id) || loadout.slotOf(id) >= 0 || gun.origin() != GunState.Origin.SEARCH
				|| !gun.attachments().isEmpty() || hasParts(gun.parts())
				|| !hasAnotherSameModel(loadout.armory(), gun)) return 0;
		return ArmoryFinds.gunPrice();
	}

	public static int partPrice(ItemStack stack) {
		if (stack.isEmpty() || !isSearchFound(stack)) return 0;
		return Math.toIntExact(partExchangeValue(AttachmentItems.of(stack), partExchangePercent()));
	}

	public static long weaponExchangePrice(String model) {
		return ArmoryFinds.gunPrice();
	}

	public static int partExchangePercent() {
		return ArmoryFinds.partPercent();
	}

	public static long partExchangeValue(Attachment definition, int percent) {
		if (definition == null || percent <= 0) return 0L;
		int techPrice = attachmentTechPrice(definition);
		if (techPrice <= 0) return 0L;
		return (long) techPrice * percent / 100L;
	}

	/**
	 * Switch/login normalization. When {@code switched} is false only exclusive
	 * sidearms are repaired; the light-pistol grant belongs to a successful switch.
	 */
	public static void normalize(ServerPlayer player, String targetId, boolean switched) {
		if (player == null || targetId == null || targetId.isBlank()) return;
		PlayerProfile profile = Profiles.get(player);
		CharacterDefinition def = GameplayData.character(targetId);
		if (def == null) return;
		List<String> allowed = def.sidearm();
		GunState current = profile.loadout.get(WeaponLoadout.SIDEARM);
		if (!current.isEmpty()
				&& WeaponSlots.refusal(WeaponLoadout.SIDEARM, current, allowed) != null) {
			profile.loadout.store(WeaponLoadout.SIDEARM);
			current = profile.loadout.get(WeaponLoadout.SIDEARM);
		}
		String exclusiveModel = ExclusiveSidearms.exclusiveWeapon(targetId);
		if (exclusiveModel != null) {
			if (current.isEmpty() || !exclusiveModel.equals(current.model())) {
				GunState gun = findModel(profile.loadout.armory().guns(), exclusiveModel);
				if (gun.isEmpty()) {
					gun = GunState.create(exclusiveModel, GunState.Origin.EXCLUSIVE);
				}
				profile.loadout = profile.loadout.equip(WeaponLoadout.SIDEARM, gun);
			}
			return;
		}
		if (!current.isEmpty() && PISTOL_MODEL.equals(current.model())) {
			profile.loadout.armory().preferLightPistol(current.id());
			return;
		}
		if (!current.isEmpty() || !switched || !allowed.contains(PISTOL_MODEL)) return;
		GunState pistol = preferredPistol(profile);
		if (pistol.isEmpty()) return;
		profile.loadout = profile.loadout.equip(WeaponLoadout.SIDEARM, pistol);
		profile.loadout.armory().preferLightPistol(pistol.id());
	}

	private static GunState preferredPistol(PlayerProfile profile) {
		Armory armory = profile.loadout.armory();
		UUID preferred = armory.preferredLightPistol();
		if (preferred != null) {
			GunState gun = armory.find(preferred);
			if (!gun.isEmpty() && PISTOL_MODEL.equals(gun.model()) && profile.loadout.slotOf(preferred) < 0) {
				return gun;
			}
		}
		boolean owned = false;
		for (GunState gun : armory.guns()) {
			if (!PISTOL_MODEL.equals(gun.model())) continue;
			if (profile.loadout.slotOf(gun.id()) < 0) return gun;
			owned = true;
		}
		// An existing pistol in a restored main slot must neither move nor mint a second pistol.
		return owned ? GunState.EMPTY : GunState.create(PISTOL_MODEL, GunState.Origin.PISTOL);
	}

	private static String validPlayer(ServerPlayer player) {
		if (player == null) return "玩家无效";
		if (!player.isAlive() || player.isSpectator()) return "当前状态无法使用军械库";
		return null;
	}

	private static String requireArmory(ServerPlayer player) {
		if (!ActionGate.canAct(player) || CombatState.isActive(player.getUUID())) return "请在战斗外使用军械库";
		MinecraftServer server = player.level().getServer();
		if (server == null) return "服务端不可用";
		CampSavedData data = CampPurchases.data(server);
		double max = ARMORY_RANGE * ARMORY_RANGE;
		for (CampSavedData.Camp camp : data.camps()) {
			if (!camp.active() || !camp.dimension().equals(player.level().dimension())) continue;
			if (!data.authorized(camp.campId()).contains(Facility.WEAPON_VAULT)) continue;
			double dx = player.getX() - (camp.x() + 0.5);
			double dy = player.getY() - (camp.y() + 0.5);
			double dz = player.getZ() - (camp.z() + 0.5);
			if (dx * dx + dy * dy + dz * dz <= max) {
				return null;
			}
		}
		return "附近没有已激活并授权的军械库";
	}

	private static boolean hasAnotherSameModel(Armory armory, GunState candidate) {
		for (GunState gun : armory.guns()) {
			if (!gun.isEmpty() && !gun.id().equals(candidate.id())
					&& candidate.model().equals(gun.model())) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasParts(List<ItemStack> parts) {
		return parts.stream().anyMatch(part -> !part.isEmpty());
	}

	private static int attachmentTechPrice(Attachment definition) {
		OptionalInt number = Attachments.originalNumber(definition.id());
		if (number.isEmpty()) return 0;
		int id = number.getAsInt();
		for (AttachmentRules.Entry entry : AttachmentRules.entries()) {
			if (entry.attachId() == id) return entry.techPrice();
		}
		return 0;
	}

	private static boolean isSearchFound(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return false;
		CompoundTag tag = data.copyTag();
		return tag.getBooleanOr(SEARCH_MARKER, false);
	}

	private static GunState findModel(List<GunState> guns, String model) {
		for (GunState gun : guns) {
			if (!gun.isEmpty() && model.equals(gun.model())) {
				return gun;
			}
		}
		return GunState.EMPTY;
	}

	private static void sync(ServerPlayer player) {
		CombatSyncPayload.send(player);
	}
}
