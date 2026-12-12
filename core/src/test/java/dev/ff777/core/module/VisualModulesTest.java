package dev.ff777.core.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VisualModulesTest {
	@Test
	void toggleSprintOnlyFollowsKeyPresses() {
		ToggleSprintModule m = new ToggleSprintModule();
		assertFalse(m.isEnabled());
		m.onSprintPressed();
		assertFalse(m.sprintDown(false));
		m.setEnabled(true);
		assertFalse(m.sprintDown(false));
		m.onSprintPressed();
		assertTrue(m.sprintDown(false));
		m.onSprintPressed();
		assertFalse(m.sprintDown(false));
		assertTrue(m.sprintDown(true));
	}

	@Test
	void fullbrightRaisesGammaOnlyWhileOn() {
		FullbrightModule m = new FullbrightModule();
		assertEquals(0.5f, m.gamma(0.5f));
		m.setEnabled(true);
		assertEquals(15f, m.gamma(0.5f));
		m.setSuspended(true);
		assertEquals(0.5f, m.gamma(0.5f));
	}

	@Test
	void overlaysAndParticlesAreVanillaWhileOff() {
		OverlaysModule o = new OverlaysModule();
		assertEquals(0f, o.fireOffset());
		assertEquals(0f, o.shieldOffset());
		o.setEnabled(true);
		assertTrue(o.fireOffset() > 0f && o.fireOffset() <= 0.5f);
		ParticlesModule p = new ParticlesModule();
		assertEquals(1, p.critTimes());
		assertFalse(p.hideBlockBreak());
		p.setEnabled(true);
		assertEquals(2, p.critTimes());
		assertEquals(2, p.enchantTimes());
	}

	@Test
	void scoreTextIsOnlyTheRedNumber() {
		assertTrue(ScoreboardModule.isScoreText("§c15"));
		assertTrue(ScoreboardModule.isScoreText("§c-3"));
		assertFalse(ScoreboardModule.isScoreText("§cKills"));
		assertFalse(ScoreboardModule.isScoreText("§c"));
		assertFalse(ScoreboardModule.isScoreText("15"));
		assertFalse(ScoreboardModule.isScoreText(null));
	}

	@Test
	void streamerModeReplacesOnlyTheOwnName() {
		StreamerModule m = new StreamerModule();
		assertEquals("<Steve> hi", m.filter("<Steve> hi", "Steve"), "off: untouched");
		m.setEnabled(true);
		assertEquals("<You> hi Alex", m.filter("<Steve> hi Alex", "Steve"));
		assertEquals("hello", m.filter("hello", "Steve"));
		assertEquals("ab", m.filter("ab", "ab"), "very short names are left alone");
		m.setAlias("나");
		assertEquals("나 joined", m.filter("Steve joined", "Steve"));
		assertTrue(m.hidesCoords());
	}
}
