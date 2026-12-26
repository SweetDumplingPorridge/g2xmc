package dev.g2xmc.attachment;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.AttachmentRules;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Field-site chest attachment loot (MC adaptation).
 *
 * <p>Only {@code g2xmc:chests/field_site} is targeted. A player opening
 * the chest can find one extra marked attachment alongside the regular loot. The chance comes from the independent
 * {@code attachment_chest_loot.json} config.
 */
public final class AttachmentChestLoot {
	public static final Identifier FIELD_SITE_LOOT_TABLE = G2xmc.id("chests/field_site");
	private static final String CONFIG_RESOURCE = "/data/g2xmc/gameplay/attachment_chest_loot.json";
	private static final Config CONFIG = loadConfig();
	private static final List<Item> CHOICES = loadChoices();
	private static boolean registered;

	private AttachmentChestLoot() {
	}

	public record Config(double fieldSiteProbability) {
		public Config {
			if (!Double.isFinite(fieldSiteProbability) || fieldSiteProbability < 0.0
					|| fieldSiteProbability > 1.0) {
				throw new IllegalArgumentException(
						"field-site attachment probability must be in [0, 1], got " + fieldSiteProbability);
			}
		}
	}

	public static Config config() {
		return CONFIG;
	}

	/** The active decoded attachment items that can actually be dropped. */
	public static List<Item> choices() {
		return CHOICES;
	}

	/** Registers the single additional field-site loot listener; safe to call twice. */
	public static synchronized void init() {
		if (registered) {
			return;
		}
		registered = true;
		LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
			if (!holder.is(FIELD_SITE_LOOT_TABLE)) {
				return;
			}
			if (!(context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer opener)
					|| !permittedOpener(opener)) {
				return;
			}
			appendDrops(drops::add, context.getRandom(), CONFIG);
		});
	}

	/** No player means no bonus. Respect the server switch for attachment access. */
	static boolean permittedOpener(ServerPlayer opener) {
		return AttachmentNetwork.clientEntryAllowed(opener);
	}

	/** Rolls one usable attachment stack, or empty when the configured chance misses. */
	static ItemStack roll(RandomSource random, Config config) {
		List<Item> choices = CHOICES;
		if (choices.isEmpty() || random.nextDouble() >= config.fieldSiteProbability()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = new ItemStack(choices.get(random.nextInt(choices.size())));
		CompoundTag marker = new CompoundTag();
		marker.putBoolean("g2xmc_search", true);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(marker));
		return stack;
	}

	/** Appends at most one roll result without touching any existing drop. */
	static boolean appendDrops(Consumer<ItemStack> sink, RandomSource random, Config config) {
		Objects.requireNonNull(sink, "sink");
		Objects.requireNonNull(random, "random");
		Objects.requireNonNull(config, "config");
		ItemStack bonus = roll(random, config);
		if (bonus.isEmpty()) {
			return false;
		}
		sink.accept(bonus);
		return true;
	}

	private static List<Item> loadChoices() {
		List<Item> out = new ArrayList<>();
		for (AttachmentMarket.Offer offer : AttachmentMarket.offers()) {
			Item item = AttachmentItems.item(Attachments.byId(offer.itemId()));
			if (item != null) {
				out.add(item);
			}
		}
		if (out.isEmpty()) {
			throw new IllegalStateException("no usable attachment items for field-site chest loot");
		}
		return List.copyOf(out);
	}

	private static Config loadConfig() {
		JsonObject root;
		try (InputStream in = AttachmentChestLoot.class.getResourceAsStream(CONFIG_RESOURCE)) {
			if (in == null) {
				throw new IllegalStateException("missing classpath resource " + CONFIG_RESOURCE);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (parsed == null || !parsed.isJsonObject()) {
					throw new IllegalStateException("attachment_chest_loot.json must be a JSON object");
				}
				root = parsed.getAsJsonObject();
			}
		} catch (IOException e) {
			throw new IllegalStateException("could not read " + CONFIG_RESOURCE, e);
		}

		JsonElement schema = root.get("schema");
		if (schema == null || !schema.isJsonPrimitive() || !schema.getAsJsonPrimitive().isNumber()
				|| schema.getAsInt() != 1) {
			throw new IllegalStateException("attachment_chest_loot.json schema must be 1");
		}
		JsonElement probability = root.get("field_site_probability");
		if (probability == null || !probability.isJsonPrimitive()
				|| !probability.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(
					"attachment_chest_loot.json field_site_probability must be numeric");
		}
		double value = probability.getAsDouble();
		if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
			throw new IllegalStateException(
					"attachment_chest_loot.json field_site_probability must be in [0, 1]");
		}
		if (AttachmentRules.dropChance() < 0.0 || AttachmentRules.dropChance() > 1.0) {
			throw new IllegalStateException("attachment_rules.json field-site probability is invalid");
		}
		return new Config(value);
	}
}
