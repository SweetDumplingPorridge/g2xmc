package dev.g2xmc.client;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Dumps baked vanilla mob models (part hierarchy, pivots, rotations, cubes) to
 * JSON so they can be rebuilt and edited in Blender.
 *
 * <p>Enabled with {@code G2XMC_EXPORT=1}; output goes to {@code g2xmc_export/}
 * relative to the run directory.
 */
public final class G2ModelExporter {
	private static boolean done;

	private G2ModelExporter() {
	}

	public static void tick() {
		if (done || !"1".equals(System.getenv("G2XMC_EXPORT"))) {
			return;
		}
		// Entity layers are only baked once a world is loading.
		if (Minecraft.getInstance().level == null) {
			return;
		}
		done = true;
		EntityModelSet models = Minecraft.getInstance().getEntityModels();
		dump(models, "zombie", ModelLayers.ZOMBIE);
		dump(models, "skeleton", ModelLayers.SKELETON);
		dump(models, "spider", ModelLayers.SPIDER);
		dump(models, "creeper", ModelLayers.CREEPER);
		dump(models, "enderman", ModelLayers.ENDERMAN);
		dump(models, "player", ModelLayers.PLAYER);
	}

	private static void dump(EntityModelSet models, String name, ModelLayerLocation layer) {
		ModelPart root = models.bakeLayer(layer);
		StringBuilder json = new StringBuilder();
		json.append("{\n  \"model\": \"").append(name).append("\",\n  \"parts\": [\n");
		boolean[] first = { true };
		try {
			writePart(json, "root", null, root, first);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		json.append("\n  ]\n}\n");
		try {
			Path dir = Path.of("g2xmc_export");
			Files.createDirectories(dir);
			Files.writeString(dir.resolve(name + ".json"), json.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void writePart(StringBuilder json, String name, String parent, ModelPart part, boolean[] first)
			throws ReflectiveOperationException {
		if (!first[0]) {
			json.append(",\n");
		}
		first[0] = false;
		json.append("    {\"name\": \"").append(name).append('"');
		if (parent != null) {
			json.append(", \"parent\": \"").append(parent).append('"');
		}
		json.append(", \"pivot\": [").append(part.x).append(", ").append(part.y).append(", ").append(part.z).append(']');
		json.append(", \"rot\": [").append(part.xRot).append(", ").append(part.yRot).append(", ")
				.append(part.zRot).append(']');
		json.append(", \"cubes\": [");
		boolean firstCube = true;
		for (Object cube : cubes(part)) {
			if (!firstCube) {
				json.append(", ");
			}
			firstCube = false;
			json.append('[')
					.append(readFloat(cube, "minX")).append(", ")
					.append(readFloat(cube, "minY")).append(", ")
					.append(readFloat(cube, "minZ")).append(", ")
					.append(readFloat(cube, "maxX")).append(", ")
					.append(readFloat(cube, "maxY")).append(", ")
					.append(readFloat(cube, "maxZ")).append(']');
		}
		json.append("]}");

		for (Map.Entry<String, ModelPart> entry : children(part).entrySet()) {
			writePart(json, entry.getKey(), name, entry.getValue(), first);
		}
	}

	@SuppressWarnings("unchecked")
	private static Map<String, ModelPart> children(ModelPart part) throws ReflectiveOperationException {
		Field field = ModelPart.class.getDeclaredField("children");
		field.setAccessible(true);
		return (Map<String, ModelPart>) field.get(part);
	}

	@SuppressWarnings("unchecked")
	private static List<Object> cubes(ModelPart part) throws ReflectiveOperationException {
		Field field = ModelPart.class.getDeclaredField("cubes");
		field.setAccessible(true);
		return (List<Object>) field.get(part);
	}

	private static float readFloat(Object cube, String name) throws ReflectiveOperationException {
		Field field = cube.getClass().getField(name);
		return field.getFloat(cube);
	}
}
