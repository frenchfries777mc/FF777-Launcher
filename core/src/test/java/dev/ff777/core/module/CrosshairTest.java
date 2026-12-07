package dev.ff777.core.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class CrosshairTest {
	private static CrosshairModule with(String settings) {
		CrosshairModule m = new CrosshairModule();
		m.load(new JsonParser().parse("{\"settings\":" + settings + "}").getAsJsonObject());
		return m;
	}

	@Test
	void crossIsSymmetricAroundTheCenter() {
		for (int t = 1; t <= 4; t++) {
			CrosshairModule m = with("{\"style\":\"cross\",\"size\":5,\"gap\":2,\"thickness\":" + t + "}");
			List<int[]> rects = m.shape(100, 100);
			assertEquals(4, rects.size());
			int[] right = rects.get(0);
			int[] left = rects.get(1);
			// Distance from the center column to each arm is the same on both sides.
			int ox = 100 - t / 2;
			assertEquals(right[0] - (ox + t), ox - left[2]);
			assertEquals(5, right[2] - right[0]);
			assertEquals(t, right[3] - right[1]);
		}
	}

	@Test
	void tShapeHasNoTopArmAndCenterDotIsOptional() {
		assertEquals(3, with("{\"style\":\"t\"}").shape(0, 0).size());
		assertEquals(4, with("{\"style\":\"t\",\"centerDot\":true}").shape(0, 0).size());
		assertEquals(1, with("{\"style\":\"dot\",\"centerDot\":true}").shape(0, 0).size(), "a dot has no separate center dot");
	}

	@Test
	void circleStaysSmallAndCentered() {
		List<int[]> rects = with("{\"style\":\"circle\",\"size\":12,\"gap\":8,\"thickness\":4}").shape(50, 50);
		assertFalse(rects.isEmpty());
		int minX = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		for (int[] r : rects) {
			minX = Math.min(minX, r[0]);
			maxX = Math.max(maxX, r[2]);
			assertTrue(r[2] > r[0] && r[3] > r[1]);
		}
		assertTrue(maxX - minX <= 2 * 14 + 4 + 2, "radius is capped");
		assertEquals(50 - minX, maxX - 50, 1, "centered");
	}

	@Test
	void hitColorOnlyRightAfterAHit() {
		CrosshairModule m = with("{\"color\":\"#FFFFFFFF\",\"hitColor\":\"#FFEF4444\"}");
		assertEquals(0xFFEF4444, m.currentColor(50_000_000L));
		assertEquals(0xFFFFFFFF, m.currentColor(CrosshairModule.HIT_FLASH_NANOS));
		assertEquals(0xFFFFFFFF, m.currentColor(-1));
		CrosshairModule off = with("{\"hitFlash\":false}");
		assertEquals(0xFFFFFFFF, off.currentColor(0));
	}
}
