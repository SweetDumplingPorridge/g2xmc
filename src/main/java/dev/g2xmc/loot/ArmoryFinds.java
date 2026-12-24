package dev.g2xmc.loot;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.ExclusiveSidearms;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Field-site search finds (batch 5).
 *
 * <p>The first effective opening of a {@code g2xmc:chests/field_site} chest by a
 * player may grant one common gun directly into that player's private armory,
 * with no item entering the chest. The world-side record settles each container
 * once (source and whether a gun was claimed), and the same discovery marker is
 * written into the player's save together with the gun, so closing, reopening,
 * reloading, hopper extraction, extraction without a player or either save order
 * can never grant the same find twice.
 */
public final class ArmoryFinds {
	public static final Identifier FIELD_SITE_LOOT_TABLE = G2xmc.id("chests/field_site");
	private static final String CONFIG_RESOURCE = "/data/g2xmc/gameplay/armory_finds.json";
	private static final String SOURCE_FIELD_SITE = "field_site";
	private static final Config CONFIG = loadConfig();
	private static final List<String> MODELS = loadModels();
	private static boolean registered;

	private ArmoryFinds() {
	}

	public record Config(double fieldSiteProbability, int gunPrice, int partPercent) {
		public Config {
			if (!Double.isFinite(fieldSiteProbability) || fieldSiteProbability < 0.0
					|| fieldSiteProbability > 1.0) {
				throw new IllegalArgumentException(
						"field-site gun probability must be in [0, 1], got " + fieldSiteProbability);
			}
			if (gunPrice < 0) {
				throw new IllegalArgumentException("gun price must be nonnegative, got " + gunPrice);
			}
			if (partPercent < 0 || partPercent > 100) {
				throw new IllegalArgumentException(
						"part exchange percent must be in [0, 100], got " + partPercent);
			}
		}
	}

	public static Config config() {
		return CONFIG;
	}

	public static int gunPrice() {
		return CONFIG.gunPrice();
	}

	public static int partPercent() {
		return CONFIG.partPercent();
	}

	public static List<String> searchableModels() {
		return MODELS;
	}

	/** Registers the single field-site find listener; safe to call twice. */
	public static synchronized void init() {
		if (registered) {
			return;
		}
		registered = true;
		LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
			if (!holder.is(FIELD_SITE_LOOT_TABLE)) {
				return;
			}
			if (!(context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer opener)) {
				return;
			}
			Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);
			if (origin == null) {
				return;
			}
			resolve(opener, context.getRandom(), BlockPos.containing(origin));
		});
	}

	/**
	 * Settles one container position for one player.
	 *
	 * @return true only when a new gun was written into the armory
	 */
	static boolean resolve(ServerPlayer opener, RandomSource random, BlockPos containerPos) {
		Objects.requireNonNull(opener, "opener");
		Objects.requireNonNull(random, "random");
		Objects.requireNonNull(containerPos, "containerPos");
		if (!(opener.level() instanceof ServerLevel level)) {
			return false;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return false;
		}
		FoundData data = server.getDataStorage().computeIfAbsent(FoundData.TYPE);
		UUID discoveryId = discoveryId(level.dimension(), containerPos);
		if (data.resolved(discoveryId)) {
			return false;
		}
		PlayerProfile profile = Profiles.get(opener);
		String marker = playerMarker(discoveryId);
		boolean alreadyOwned = profile.campGifts.contains(marker);
		boolean granted = false;
		if (!alreadyOwned && !MODELS.isEmpty()
				&& random.nextDouble() < CONFIG.fieldSiteProbability()) {
			String model = MODELS.get(random.nextInt(MODELS.size()));
			if (ArmoryService.search(opener, model).isEmpty()) {
				profile.campGifts.add(marker);
				granted = true;
			}
		}
		data.record(discoveryId, SOURCE_FIELD_SITE, granted || alreadyOwned);
		return granted;
	}

	/** Stable identifier of one searched container, independent of save order. */
	static UUID discoveryId(ResourceKey<Level> dimension, BlockPos pos) {
		String key = "armory-find:" + dimension.identifier() + ":"
				+ pos.getX() + ":" + pos.getY() + ":" + pos.getZ();
		return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
	}

	/** Player-side dedupe marker for a discovery; stored with the granted gun. */
	static String playerMarker(UUID discoveryId) {
		return "armory-find:" + discoveryId;
	}

	private static List<String> loadModels() {
		List<String> out = new ArrayList<>();
		for (String id : GameplayData.weapons().keySet()) {
			if (!ExclusiveSidearms.isExclusiveWeapon(id)) {
				out.add(id);
			}
		}
		if (out.isEmpty()) {
			throw new IllegalStateException("no searchable gun models in weapons.json");
		}
		out.sort(String::compareTo);
		return List.copyOf(out);
	}

	private static Config loadConfig() {
		JsonObject root;
		try (InputStream in = ArmoryFinds.class.getResourceAsStream(CONFIG_RESOURCE)) {
			if (in == null) {
				throw new IllegalStateException("missing classpath resource " + CONFIG_RESOURCE);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (parsed == null || !parsed.isJsonObject()) {
					throw new IllegalStateException("armory_finds.json must be a JSON object");
				}
				root = parsed.getAsJsonObject();
			}
		} catch (IOException e) {
			throw new IllegalStateException("could not read " + CONFIG_RESOURCE, e);
		}
		JsonElement schema = root.get("schema");
		if (schema == null || !schema.isJsonPrimitive() || !schema.getAsJsonPrimitive().isNumber()
				|| schema.getAsInt() != 1) {
			throw new IllegalStateException("armory_finds.json schema must be 1");
		}
		double probability = number(root, "field_site_probability");
		int gunPrice = integer(root, "gun_price");
		int partPercent = integer(root, "part_percent");
		try {
			return new Config(probability, gunPrice, partPercent);
		} catch (IllegalArgumentException e) {
			throw new IllegalStateException("armory_finds.json: " + e.getMessage(), e);
		}
	}

	private static double number(JsonObject root, String name) {
		JsonElement element = root.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException("armory_finds.json " + name + " must be numeric");
		}
		return element.getAsDouble();
	}

	private static int integer(JsonObject root, String name) {
		JsonElement element = root.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException("armory_finds.json " + name + " must be an integer");
		}
		try {
			return new java.math.BigDecimal(element.getAsString()).intValueExact();
		} catch (ArithmeticException | NumberFormatException e) {
			throw new IllegalStateException("armory_finds.json " + name + " must be an integer", e);
		}
	}

	/** World-side per-container record: source and whether a gun was claimed. */
	public static final class FoundData extends SavedData {
		public record Entry(String source, boolean claimed) {
			public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
					Codec.STRING.fieldOf("source").forGetter(Entry::source),
					Codec.BOOL.optionalFieldOf("claimed", false).forGetter(Entry::claimed)
			).apply(instance, Entry::new));
		}

		private static final Codec<FoundData> CODEC = Codec.unboundedMap(Codec.STRING, Entry.CODEC)
				.xmap(FoundData::fromMap, FoundData::toMap);

		public static final SavedDataType<FoundData> TYPE = new SavedDataType<>(
				G2xmc.id("armory_finds"), FoundData::new, CODEC, null);

		private final Map<String, Entry> entries = new LinkedHashMap<>();

		public FoundData() {
		}

		private FoundData(Map<String, Entry> entries) {
			this.entries.putAll(entries);
		}

		private static FoundData fromMap(Map<String, Entry> map) {
			return new FoundData(map);
		}

		private Map<String, Entry> toMap() {
			return Map.copyOf(entries);
		}

		public boolean resolved(UUID discoveryId) {
			return entries.containsKey(discoveryId.toString());
		}

		public void record(UUID discoveryId, String source, boolean claimed) {
			Entry next = new Entry(source, claimed);
			if (!next.equals(entries.get(discoveryId.toString()))) {
				entries.put(discoveryId.toString(), next);
				setDirty();
			}
		}
	}
}
