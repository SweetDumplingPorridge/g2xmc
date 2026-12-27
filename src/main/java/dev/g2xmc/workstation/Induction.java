package dev.g2xmc.workstation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.Progression;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** One tutorial ledger per player/world. No timers or daily rerolls. */
public final class Induction {
	private Induction() {}

	public enum Visit { AMMO, ROSTER, STORAGE }

	record State(int step, int visits, long seed, Map<String, Integer> issued) {
		static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.intRange(0, 4).fieldOf("step").forGetter(State::step),
				Codec.intRange(0, 7).fieldOf("visits").forGetter(State::visits),
				Codec.LONG.fieldOf("seed").forGetter(State::seed),
				Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 4095)).fieldOf("issued").forGetter(State::issued)
		).apply(i, State::new));

		boolean visited(Visit v) { return (visits & (1 << v.ordinal())) != 0; }
	}

	private static final AttachmentType<State> LEDGER = AttachmentRegistry.<State>builder()
			.persistent(State.CODEC).copyOnDeath().initializer(() -> new State(0, 0, 0, Map.of()))
			.buildAndRegister(G2xmc.id("induction"));

	static void init() {}

	static State state(ServerPlayer player) {
		return player.getAttachedOrCreate(LEDGER, () -> new State(0, 0, 0, Map.of()));
	}

	public static void visit(ServerPlayer player, Visit v) {
		State old = state(player);
		if (old.step == 0 || old.step == 4 || old.visited(v)) return;
		player.setAttached(LEDGER, new State(old.step, old.visits | (1 << v.ordinal()), old.seed, old.issued));
	}

	/** Same set as the starter camp, including a new terminal for the second site. */
	static List<Block> stations() {
		return List.of(G2Blocks.CAMP_TERMINAL, WorkstationBlocks.BOARD, WorkstationBlocks.WAREHOUSE,
				WorkstationBlocks.MARKET, WorkstationBlocks.ARMOR, WorkstationBlocks.WEAPON,
				WorkstationBlocks.RESPEC, G2Blocks.DISASSEMBLY_MACHINE, G2Blocks.AMMO_PRESS,
				G2Blocks.MEMBER_STATION, G2Blocks.WEAPON_VAULT, G2Blocks.TRAVEL_BEACON);
	}

	private static long cost(ServerPlayer player) {
		return CampPurchases.data(player.level().getServer()).standardFee() * Facility.values().length;
	}

	public static boolean complete(ServerPlayer player) { return state(player).step == 4; }

	static int size(ServerPlayer player) { return state(player).step == 4 ? 0 : 1; }

	static int displayProgress(ServerPlayer player, int index) {
		if (index != 0) return -1;
		var state = state(player);
		return switch (state.step) {
			case 1 -> Profiles.get(player).campVisited && Profiles.get(player).loadout.armory().claimed() ? 100 : 0;
			case 2 -> state.visited(Visit.AMMO) ? 100 : 0;
			case 3 -> (state.visited(Visit.ROSTER) ? 50 : 0) + (state.visited(Visit.STORAGE) ? 50 : 0);
			default -> -1;
		};
	}

	static Component label(ServerPlayer player, int index) {
		if (index != 0) return Component.empty();
		var state = state(player);
		return Component.literal(switch (state.step) {
			case 0 -> "新手引导：初到营地 · 接取后到通讯台开通三项设施，放置在附近。 · 奖励 全套主武器、建站物资与六人灰装";
			case 1 -> "01：领取武器 · 激活通讯台，在附近放置并打开已授权的军械库。 · 奖励 首开冲锋枪，引导补发霰弹枪和突击步枪";
			case 2 -> "02：熟悉补给 · 打开营地的弹药台，查看主武器备弹。 · 奖励 狙击枪、轻机枪";
			case 3 -> "03：安顿小队 · " + (state.visited(Visit.ROSTER) ? "已查看" : "打开") + "队员站，"
					+ (state.visited(Visit.STORAGE) ? "已查看" : "打开") + "仓库。预留 " + stations().size()
					+ " 个空格。 · 奖励 第二套工作站、" + cost(player) + " 信用点与每人一套含盾灰装";
			default -> "";
		});
	}

	static boolean apply(ServerPlayer player, int index) {
		var before = state(player);
		var profile = Profiles.get(player);
		if (index != 0 || before.step == 4 || profile.quarantined()
				|| (before.step != 0 && displayProgress(player, index) != 100)) return false;
		var rack = profile.loadout.armory();
		switch (before.step) {
			case 1, 2 -> {
				var models = before.step == 1 ? List.of("shotgun", "ar") : List.of("rf", "lmg");
				for (String model : models) rack.add(GunState.create(model, GunState.Origin.STARTER));
			}
			case 3 -> {
				var blocks = stations();
				long credits = cost(player);
				if (credits < 0 || profile.credits > Long.MAX_VALUE - credits || freeSlots(player) < blocks.size()) {
					player.sendSystemMessage(Component.literal("需要 " + blocks.size() + " 个背包空格和足额信用点余额空间，报酬已保留。"));
					return false;
				}
				for (Block block : blocks) store(player, new ItemStack(block));
				Economy.add(profile, EconomyRules.Currency.CREDITS, credits);
			}
		}
		player.setAttached(LEDGER, new State(before.step + 1, before.visits,
				before.step == 0 ? player.getRandom().nextLong() : before.seed, before.issued));
		deliverKit(player);
		Progression.publish(player);
		return true;
	}

	private static long freeSlots(ServerPlayer player) {
		return player.getInventory().getNonEquipmentItems().stream().filter(ItemStack::isEmpty).count();
	}

	private static void store(ServerPlayer player, ItemStack stack) {
		var inv = player.getInventory();
		inv.setItem(inv.getFreeSlot(), stack);
	}

	// Pick once per slot, never from one combined list (119 of 186 gray entries are paint).
	static List<Integer> roll(long seed) {
		Random random = new Random(seed);
		int[] chosen = new int[GearSlots.SIZE + 4];
		int[] counts = new int[chosen.length];
		for (int id = 1; id <= 666; id++) {
			var entry = GameplayData.items().get(id);
			if (entry.quality() != 1 || entry.levelNeed() > 1) continue;
			int slot = GearSlots.custom(entry);
			if (slot < 0) slot = GearSlots.SIZE + switch (GearSlots.vanilla(entry)) {
				case HEAD -> 0;
				case CHEST -> 1;
				case LEGS -> 2;
				case FEET -> 3;
				default -> throw new IllegalStateException("Invalid starter slot " + id);
			};
			if (random.nextInt(++counts[slot]) == 0) chosen[slot] = id;
		}
		for (int id : chosen) if (id == 0) throw new IllegalStateException("Missing gray equipment pool");
		return java.util.Arrays.stream(chosen).boxed().toList();
	}

	private static boolean occupied(ServerPlayer player, int id) {
		var entry = GameplayData.items().get(id);
		int slot = GearSlots.custom(entry);
		return !(slot < 0 ? player.getItemBySlot(GearSlots.vanilla(entry)) : GearSlots.get(player).stack(slot)).isEmpty();
	}

	// A deterministic roll plus a bit per slot lets a full bag defer just the overflow.
	public static boolean deliverKit(ServerPlayer player) {
		State old = state(player);
		if (old.step != 4) return false;
		var profile = Profiles.get(player);
		int before = old.issued.getOrDefault(profile.active, 0);
		final int complete = (1 << (GearSlots.SIZE + 4)) - 1;
		if (profile.quarantined() || before == complete) return false;
		long seed = old.seed ^ profile.active.hashCode();
		var ids = roll(seed);
		int delivered = before;
		for (int i = 0; i < ids.size(); i++) {
			if ((before & (1 << i)) != 0) continue;
			int id = ids.get(i);
			boolean taken = occupied(player, id);
			if (taken && player.getInventory().getFreeSlot() < 0) continue;
			var entry = GameplayData.items().get(id);
			ItemStack stack = GearFactory.create(id, seed + id);
			EquipmentQuality.BAD.setOn(stack);
			int slot = GearSlots.custom(entry);
			if (taken) store(player, stack);
			else if (slot < 0) player.setItemSlot(GearSlots.vanilla(entry), stack);
			else if (!GearSlots.replace(player, slot, stack)) throw new IllegalStateException("Invalid gray kit " + id);
			delivered |= 1 << i;
		}
		if (delivered != complete) {
			int pending = Integer.bitCount(complete ^ delivered);
			player.sendSystemMessage(Component.literal("还有 " + pending + " 件灰装暂存。腾出空格后重开任务板或切回本角色。"));
		}
		if (before == delivered) return false;
		var issued = new HashMap<>(old.issued);
		issued.put(profile.active, delivered);
		player.setAttached(LEDGER, new State(4, old.visits, old.seed, Map.copyOf(issued)));
		player.getInventory().setChanged();
		if (delivered == complete) player.sendSystemMessage(Component.literal("已领取本角色的 12 件灰装。已有穿戴已保留。"));
		return true;
	}
}
