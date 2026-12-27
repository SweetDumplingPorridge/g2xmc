package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BlockModelFacesTest {
	private static final List<String> SIDES = List.of("west", "east", "down", "up", "north", "south");

	@Test
	void stationAndMarkerCuboidsNeverDrawTheSameFaceTwice() throws IOException {
		var conflicts = new ArrayList<String>();
		for (var name : List.of("camp_terminal", "commission_board", "warehouse", "raccoon_market",
				"armor_bench", "weapon_bench", "ammo_press", "weapon_vault", "disassembly_machine",
				"member_station", "travel_beacon", "respec_station", "marker", "marker_off", "necro_spawner")) {
			var file = Path.of("src/main/resources/assets/g2xmc/models/block", name + ".json");
			var elements = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("elements");
			for (int i = 0; i < elements.size(); i++) {
				var a = elements.get(i).getAsJsonObject();
				for (int j = 0; j < i; j++) {
					var b = elements.get(j).getAsJsonObject();
					for (int face = 0; face < SIDES.size(); face++) {
						String side = SIDES.get(face);
						if (!a.getAsJsonObject("faces").has(side) || !b.getAsJsonObject("faces").has(side)) continue;
						String end = face % 2 == 0 ? "from" : "to";
						int axis = face / 2;
						if (coord(a, end, axis) == coord(b, end, axis)
								&& overlaps(a, b, (axis + 1) % 3) && overlaps(a, b, (axis + 2) % 3)) {
							conflicts.add(name + "[" + j + "," + i + "]." + side);
						}
					}
				}
			}
		}
		assertTrue(conflicts.isEmpty(), () -> conflicts.size() + " coplanar face pairs: " + conflicts);
	}

	// Sharing an edge is valid. Only positive area on the same outward plane can flicker.
	private static boolean overlaps(JsonObject a, JsonObject b, int axis) {
		return coord(a, "from", axis) < coord(b, "to", axis) && coord(b, "from", axis) < coord(a, "to", axis);
	}

	private static float coord(JsonObject box, String end, int axis) {
		return box.getAsJsonArray(end).get(axis).getAsFloat();
	}
}
