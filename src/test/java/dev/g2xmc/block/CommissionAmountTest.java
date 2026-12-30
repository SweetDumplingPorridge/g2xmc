package dev.g2xmc.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class CommissionAmountTest {
	@Test void clampBeforeAdding() {
		assertEquals(75, dev.g2xmc.data.WorkstationRules.Job.advance(0, 2000, 75));
		assertEquals(525, dev.g2xmc.data.WorkstationRules.Job.advance(75, 2000, 450));
		assertEquals(4000, dev.g2xmc.data.WorkstationRules.Job.advance(3999, 4000, Long.MAX_VALUE));
		assertEquals(75, dev.g2xmc.data.WorkstationRules.Job.advance(75, 2000, -1));
	}

	@Test void originalPayoutsAndUnavailableJobs() {
		var jobs = dev.g2xmc.data.WorkstationRules.COMMISSION.jobs();
		assertEquals(java.util.Set.of(4101, 4201, 4401, 4501, 4502, 4503, 4801, 4802, 4803, 4901, 4902, 4903), jobs.keySet());
		for (int future : new int[]{4301, 4601, 4701, 4704, 4705, 4706, 4708, 4709, 4710, 4711, 4712, 4713, 4714, 4715, 4716, 47031, 47032})
			org.junit.jupiter.api.Assertions.assertFalse(jobs.containsKey(future));
		int[][] expected = {
			{4101, 1, 500, 1000, 300, 500, 2, 1},
			{4101, 2, 1000, 2000, 600, 1000, 3, 1},
			{4101, 3, 1500, 3000, 900, 1500, 4, 1},
			{4201, 1, 0, 0, 0, 1000, 3, 1},
			{4201, 2, 0, 0, 0, 2000, 3, 2},
			{4201, 3, 0, 0, 0, 3000, 3, 3},
			{4401, 1, 500, 1000, 300, 500, 2, 1},
			{4401, 2, 1000, 2000, 600, 1000, 3, 1},
			{4401, 3, 1500, 3000, 900, 1500, 4, 1},
			{4501, 1, 700, 1500, 150, 500, 2, 1},
			{4502, 1, 1400, 2000, 300, 1000, 2, 2},
			{4503, 1, 2100, 2500, 450, 1500, 3, 3},
			{4801, 1, 250, 2000, 100, 0, 1, 1},
			{4802, 1, 500, 4000, 200, 0, 2, 1},
			{4803, 1, 750, 6000, 300, 0, 3, 1},
			{4901, 1, 250, 0, 100, 1000, 1, 1},
			{4902, 1, 500, 0, 200, 2000, 2, 1},
			{4903, 1, 750, 0, 300, 3000, 3, 1},
		};
		for (var r : expected) {
			var job = jobs.get(r[0]);
			assertEquals(new dev.g2xmc.data.WorkstationRules.Reward(r[2], r[3], r[4], r[5], r[6], r[7]),
					job.reward(r[1]), "payout for " + r[0] + " tier " + r[1]);
		}
	}
}
