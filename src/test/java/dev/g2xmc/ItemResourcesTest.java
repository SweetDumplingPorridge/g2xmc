package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * 26.2 resolves items through assets/&lt;ns&gt;/items/&lt;id&gt;.json. Without that
 * definition an item renders as the purple/black missing-model cube even when
 * its model and texture exist, so the two folders must stay in sync.
 */
class ItemResourcesTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/g2xmc");

	@Test
	void everyItemModelHasADefinition() throws IOException {
		List<String> models = jsonNames(ASSETS.resolve("models/item"));
		assertTrue(!models.isEmpty(), "no item models found");
		for (String id : models) {
			Path definition = ASSETS.resolve("items/" + id + ".json");
			assertTrue(Files.exists(definition),
					"missing item definition for " + id + " (would render as a missing model)");
		}
	}

	@Test
	void everyDefinitionPointsAtAnExistingModel() throws IOException {
		for (String id : jsonNames(ASSETS.resolve("items"))) {
			assertTrue(Files.exists(ASSETS.resolve("models/item/" + id + ".json")),
					"item definition " + id + " has no matching model");
		}
	}

	private static List<String> jsonNames(Path dir) throws IOException {
		try (Stream<Path> files = Files.list(dir)) {
			return files.map(path -> path.getFileName().toString())
					.filter(name -> name.endsWith(".json"))
					.map(name -> name.substring(0, name.length() - ".json".length()))
					.sorted()
					.toList();
		}
	}
}
