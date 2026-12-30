package dev.g2xmc.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ErgonomicsDataTest {
	@Test void baseValuesAreComplete() {
		var expected = Map.of("ar",65, "rf",31, "shotgun",65, "light_pistol",100, "pistol_heavy",100,
				"smg",90, "lmg",35, "camera",90, "revolve",75);
		assertEquals(expected.size(), GameplayData.weapons().size());
		expected.forEach((id, value) -> assertEquals(value, GameplayData.weapon(id).mc().ergonomics()));
	}

	@Test void missingFractionAndOutOfRangeAreInvalid() {
		var row = new JsonObject();
		for (Number value : new Number[]{null, 65.5, -1, 101, 4294967296L}) {
			if (value != null) row.addProperty("ergonomics", value);
			assertThrows(IllegalStateException.class, () ->
					GameplayData.boundedInteger(row, "ergonomics", "test", 0, 100));
		}
	}
}
