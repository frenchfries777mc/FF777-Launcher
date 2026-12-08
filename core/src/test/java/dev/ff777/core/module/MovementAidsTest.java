package dev.ff777.core.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MovementAidsTest {
	@Test
	void freeLookIsOffByDefaultAndNeverTurnsThePlayerWhileOff() {
		FreeLookModule m = new FreeLookModule();
		assertFalse(m.isEnabled());
		assertFalse(m.update(true, 10, 20));
		assertFalse(m.turn(5, 5), "turns go to the player when free look is off");
	}

	@Test
	void freeLookStartsFromThePlayerAndClampsPitch() {
		FreeLookModule m = new FreeLookModule();
		m.setEnabled(true);
		assertTrue(m.update(true, 90, 30));
		assertTrue(m.isLooking());
		assertTrue(m.turn(45, 100));
		assertEquals(135f, m.yaw());
		assertEquals(90f, m.pitch());
		assertFalse(m.update(true, 0, 0), "holding the key is no change");
		assertTrue(m.update(false, 0, 0));
		assertFalse(m.turn(1, 1));
	}

	@Test
	void serverPolicyStopsFreeLookAtOnce() {
		FreeLookModule m = new FreeLookModule();
		m.setEnabled(true);
		m.update(true, 0, 0);
		m.setSuspended(true);
		assertFalse(m.isLooking());
		assertFalse(m.turn(10, 0));
		assertTrue(m.update(true, 0, 0), "the adapter is told to restore the camera");
	}

	@Test
	void toggleSneakOnlyFollowsKeyPresses() {
		ToggleSneakModule m = new ToggleSneakModule();
		assertFalse(m.isEnabled());
		m.onSneakPressed();
		assertFalse(m.sneakDown(false), "off: a press is not remembered");
		m.setEnabled(true);
		assertFalse(m.sneakDown(false), "never sneaks by itself");
		m.onSneakPressed();
		assertTrue(m.sneakDown(false));
		m.onSneakPressed();
		assertFalse(m.sneakDown(false));
		assertTrue(m.sneakDown(true), "holding the key still sneaks");
	}

	@Test
	void toggleSneakIsClearedWhenSuspended() {
		ToggleSneakModule m = new ToggleSneakModule();
		m.setEnabled(true);
		m.onSneakPressed();
		m.setSuspended(true);
		assertFalse(m.sneakDown(false));
		m.setSuspended(false);
		assertFalse(m.sneakDown(false), "coming back does not resume sneaking");
	}
}
