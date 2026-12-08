package dev.ff777.core.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ff777.core.module.LowHealthModule;
import org.junit.jupiter.api.Test;

class NewWidgetsTest {
	@Test
	void compassBearingFromMinecraftYaw() {
		assertEquals(180f, CompassWidget.bearing(0f), 1e-4);   // yaw 0 looks south
		assertEquals(270f, CompassWidget.bearing(90f), 1e-4);  // west
		assertEquals(0f, CompassWidget.bearing(180f), 1e-4);   // north
		assertEquals(90f, CompassWidget.bearing(-90f), 1e-4);  // east
		assertEquals(90f, CompassWidget.bearing(270f + 720f), 1e-4);
	}

	@Test
	void cooldownSecondsFromHowFastItGoesDown() {
		assertEquals(-1f, ItemCooldownWidget.secondsLeft(1f, 0.995f, 0.05f), 0f, "too little change yet");
		// A 20-second cooldown: after 5 s, 75% is left -> 15 s.
		assertEquals(15f, ItemCooldownWidget.secondsLeft(1f, 0.75f, 5f), 1e-3);
		// Seen first half-way: 0.5 -> 0.25 in 2.5 s means 10 s per whole, 2.5 s left.
		assertEquals(2.5f, ItemCooldownWidget.secondsLeft(0.5f, 0.25f, 2.5f), 1e-3);
	}

	@Test
	void deathPointDirection() {
		double[] north = {0, 64, -100};
		assertEquals("n", DeathPointWidget.direction(north, 0, 0));
		assertEquals("e", DeathPointWidget.direction(new double[] {50, 64, 0}, 0, 0));
		assertEquals("sw", DeathPointWidget.direction(new double[] {-50, 64, 50}, 0, 0));
		assertEquals(100.0, DeathPointWidget.horizontal(north, 0, 0), 1e-9);
	}

	@Test
	void lowHealthIntensity() {
		LowHealthModule m = new LowHealthModule();
		assertEquals(0f, m.intensity(20f, 0f, false), 0f);
		assertEquals(0f, m.intensity(4f, 4f, false), 0f, "absorption hearts count");
		assertTrue(m.intensity(2f, 0f, false) > m.intensity(5f, 0f, false));
		assertEquals(0f, m.intensity(0f, 0f, true), 0f, "nothing on the death screen");
	}
}
