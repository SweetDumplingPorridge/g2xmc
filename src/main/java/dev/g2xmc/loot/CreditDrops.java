// src/main/java/dev/g2xmc/loot/CreditDrops.java
package dev.g2xmc.loot;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RewardBonuses;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Daily-commission credit triggers (docs/逻辑实现文档-v0.1.md 7.5):
 * {@code get_ECO_enemy} (kill an infected enemy) and {@code get_ECO_map}
 * (loot credits from a field-site supply chest).
 *
 * <p>Server-authoritative and owner-authorised MC adaptation. The original game
 * drops pickable money; here currency is a {@code PlayerProfile} counter
 * (PLAN.md 8.5), so credits are paid directly and the amount comes from
 * {@code credit_drops.json}. Commission progress uses the amount that actually
 * reached the player, as the plan requires.
 *
 * <p>Two rules keep this from paying the wrong actor:
 * <ul>
 *   <li>kill: only when vanilla's kill credit is a {@link ServerPlayer}, never
 *       from the final damage source and never for a non-player kill;</li>
 *   <li>chest: only when the loot table is generated for a {@link ServerPlayer}.
 *       A hopper or any other ownerless unpack has no player entity, so it pays
 *       nothing. Vanilla clears the container's loot table after the first
 *       generation, so a chest cannot pay twice.</li>
 * </ul>
 */
public final class CreditDrops {
	private static final String RESOURCE = "data/g2xmc/gameplay/credit_drops.json";
	private static final String FIELD_SITE_CHEST = "chests/field_site";

	private record Rules(long small, long elite, long boss, int chestMin, int chestMax) {
		long perKill(EconomyRules.Tier tier) {
			if (tier == null) {
				return 0L;
			}
			return switch (tier) {
				case SMALL -> small;
				case ELITE -> elite;
				case BOSS -> boss;
			};
		}
	}

	private static final Rules RULES = load();
	private static boolean initialized;

	private CreditDrops() {
	}

	/** Registers the field-site chest hook; safe to call more than once. */
	public static synchronized void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
			Identifier table = holder.unwrapKey().map(key -> key.identifier()).orElse(null);
			if (!isFieldSiteChest(table)) {
				return;
			}
			// No player means nobody opened it (hopper, structure load, command):
			// no credits and no commission progress.
			if (!(context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) {
				return;
			}
			if (dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack())) {
				awardChest(player, context.getRandom());
			}
		});
	}

	/** True only for the supply/field-site chest table that carries credit loot. */
	public static boolean isFieldSiteChest(Identifier table) {
		return table != null && table.equals(G2xmc.id(FIELD_SITE_CHEST));
	}

	/** Configured credit payout for one infected kill, before any clamp. */
	public static long killCredits(EconomyRules.Tier tier) {
		return RULES.perKill(tier);
	}

	/** One config-driven field-site chest payout, deterministic for a given random. */
	public static int chestCredits(RandomSource random) {
		if (random == null) {
			throw new IllegalArgumentException("random must not be null");
		}
		int span = RULES.chestMax() - RULES.chestMin();
		return RULES.chestMin() + (span == 0 ? 0 : random.nextInt(span + 1));
	}

	/**
	 * Pays the kill-credit loot for one infected enemy and advances
	 * {@link CommissionBoard.Kind#KILL_ENEMY}.
	 *
	 * @return credits actually added (0 when nothing was paid)
	 */
	public static long onKill(Entity victim, ServerPlayer killer) {
		if (victim == null || killer == null || !(victim instanceof NecromorphMob)) {
			return 0L;
		}
		long amount = killCredits(NecromorphLoot.tierOf(victim));
		amount = RewardBonuses.scaled(amount, RewardBonuses.multiplier(killer, 48));
		if (amount <= 0L) {
			return 0L;
		}
		var profile = Profiles.get(killer);
		long before = profile.credits;
		long paid = Economy.add(profile, EconomyRules.Currency.CREDITS, amount) - before;
		CommissionBoard.progress(killer, CommissionBoard.Kind.KILL_ENEMY, toProgress(paid));
		return paid;
	}

	/**
	 * Pays one field-site chest payout and advances
	 * {@link CommissionBoard.Kind#LOOT_CREDITS}.
	 *
	 * @return credits actually added (0 when nothing was paid)
	 */
	public static long awardChest(ServerPlayer player, RandomSource random) {
		if (player == null) {
			return 0L;
		}
		long amount = RewardBonuses.scaled(chestCredits(random),
				RewardBonuses.multiplier(player, 48));
		if (amount <= 0L) {
			return 0L;
		}
		var profile = Profiles.get(player);
		long before = profile.credits;
		long paid = Economy.add(profile, EconomyRules.Currency.CREDITS, amount) - before;
		CommissionBoard.progress(player, CommissionBoard.Kind.LOOT_CREDITS, toProgress(paid));
		return paid;
	}

	private static int toProgress(long amount) {
		return (int) Math.min((long) Integer.MAX_VALUE, amount);
	}

	private static Rules load() {
		InputStream stream = CreditDrops.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing credit drop resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (!parsed.isJsonObject()) {
				throw new IllegalStateException("credit_drops.json must be a JSON object");
			}
			JsonObject root = parsed.getAsJsonObject();
			int schema = intField(root, "schema", "credit_drops");
			if (schema != 1) {
				throw new IllegalStateException("unsupported credit_drops schema " + schema);
			}
			JsonObject kill = objectField(root, "kill", "credit_drops");
			long small = longField(kill, "small", "credit_drops kill");
			long elite = longField(kill, "elite", "credit_drops kill");
			long boss = longField(kill, "boss", "credit_drops kill");
			JsonObject chest = objectField(root, "field_site_chest", "credit_drops");
			int min = intField(chest, "min", "credit_drops field_site_chest");
			int max = intField(chest, "max", "credit_drops field_site_chest");
			if (small < 0L || elite < 0L || boss < 0L) {
				throw new IllegalStateException("credit_drops kill amounts must be >= 0");
			}
			if (min < 0 || max < min) {
				throw new IllegalStateException(
						"credit_drops field_site_chest must satisfy 0 <= min <= max, got "
								+ min + ".." + max);
			}
			return new Rules(small, elite, boss, min, max);
		} catch (IOException failure) {
			throw new IllegalStateException("cannot read credit drop resource " + RESOURCE, failure);
		}
	}

	private static JsonObject objectField(JsonObject parent, String key, String owner) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonObject()) {
			throw new IllegalStateException(owner + " is missing object " + key);
		}
		return value.getAsJsonObject();
	}

	private static long longField(JsonObject parent, String key, String owner) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing number " + key);
		}
		try {
			return value.getAsJsonPrimitive().getAsBigDecimal().longValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(owner + " " + key + " must be an integer", failure);
		}
	}

	private static int intField(JsonObject parent, String key, String owner) {
		long value = longField(parent, key, owner);
		if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
			throw new IllegalStateException(owner + " " + key + " is out of int range: " + value);
		}
		return (int) value;
	}
}
