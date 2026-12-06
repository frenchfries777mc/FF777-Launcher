package dev.ff777.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ff777.core.config.ConfigStore;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.module.ModuleManager;
import dev.ff777.core.module.ZoomModule;
import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.KeystrokesWidget;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoreTest {
	private static final long SECOND = 1_000_000_000L;

	@Test
	void cpsCountsOnlyTheLastSecond() {
		ClickTracker clicks = new ClickTracker();
		clicks.record(ClickTracker.LEFT, 0);
		clicks.record(ClickTracker.LEFT, SECOND / 2);
		clicks.record(ClickTracker.RIGHT, SECOND / 2);
		assertEquals(2, clicks.cps(ClickTracker.LEFT, SECOND / 2));
		assertEquals(1, clicks.cps(ClickTracker.RIGHT, SECOND / 2));
		// The first click falls out of the window exactly one second later.
		assertEquals(1, clicks.cps(ClickTracker.LEFT, SECOND));
		assertEquals(0, clicks.cps(ClickTracker.LEFT, 2 * SECOND));
		assertEquals(0, clicks.cps(2, 0), "other buttons are ignored");
	}

	@Test
	void widgetPositionIsRelativeAndClamped() {
		FpsWidget widget = new FpsWidget();
		widget.moveTo(300, 50, 400, 300, 100, 20); // free space 300 x 280
		assertEquals(1f, widget.relX(), 1e-6);
		assertEquals(300, widget.x(400, 100));
		// On a bigger screen the widget stays against the right edge.
		assertEquals(700, widget.x(800, 100));

		widget.moveTo(-50, 9999, 400, 300, 100, 20);
		assertEquals(0f, widget.relX(), 1e-6);
		assertEquals(1f, widget.relY(), 1e-6);

		// A widget wider than the screen does not divide by zero.
		widget.moveTo(10, 10, 50, 50, 80, 80);
		assertEquals(0, widget.x(50, 80));
	}

	@Test
	void configRoundTrip(@TempDir File dir) throws Exception {
		File file = new File(dir, "ff777client.json");
		ModuleManager modules = new ModuleManager();
		FpsWidget fps = modules.register(new FpsWidget());
		ZoomModule zoom = modules.register(new ZoomModule());
		fps.setEnabled(false);
		fps.moveTo(50, 25, 200, 100, 100, 50);
		assertTrue(fps.hasCustomPosition());
		zoom.setSmoothCamera(false);
		new ConfigStore(file).save(modules);

		ModuleManager loaded = new ModuleManager();
		FpsWidget fps2 = loaded.register(new FpsWidget());
		ZoomModule zoom2 = loaded.register(new ZoomModule());
		assertNull(new ConfigStore(file).load(loaded));
		assertFalse(fps2.isEnabled());
		assertTrue(fps2.hasCustomPosition());
		assertEquals(0.5f, fps2.relX(), 1e-6);
		assertEquals(0.5f, fps2.relY(), 1e-6);
		assertFalse(zoom2.smoothCamera());
		assertFalse(new File(dir, "ff777client.json.tmp").exists(), "temp file is moved into place");
	}

	@Test
	void untouchedWidgetsStayAutoPlacedAfterSaveAndReset(@TempDir File dir) throws Exception {
		File file = new File(dir, "ff777client.json");
		ModuleManager modules = new ModuleManager();
		FpsWidget fps = modules.register(new FpsWidget());
		new ConfigStore(file).save(modules);
		ModuleManager loaded = new ModuleManager();
		FpsWidget fps2 = loaded.register(new FpsWidget());
		new ConfigStore(file).load(loaded);
		assertFalse(fps2.hasCustomPosition(), "auto placement is not frozen into the config");

		fps.moveTo(10, 10, 100, 100, 20, 20);
		fps.resetPosition();
		assertFalse(fps.hasCustomPosition());
	}

	@Test
	void corruptConfigIsBackedUpAndDefaultsKept(@TempDir File dir) throws Exception {
		File file = new File(dir, "ff777client.json");
		Files.write(file.toPath(), "{ this is not json".getBytes(StandardCharsets.UTF_8));
		ModuleManager modules = new ModuleManager();
		FpsWidget fps = modules.register(new FpsWidget());
		String warning = new ConfigStore(file).load(modules);
		assertNotNull(warning);
		assertTrue(fps.isEnabled(), "defaults survive");
		assertFalse(file.exists());
		String[] backups = dir.list((d, name) -> name.startsWith("ff777client.json.broken-"));
		assertEquals(1, backups.length);
	}

	@Test
	void badValuesDoNotDiscardOtherSettings(@TempDir File dir) throws Exception {
		File file = new File(dir, "ff777client.json");
		String json = "{\"modules\":{\"fps\":{\"enabled\":false,\"x\":\"NaN-ish\"},\"zoom\":{\"enabled\":false},\"unknown\":{}}}";
		Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
		ModuleManager modules = new ModuleManager();
		FpsWidget fps = modules.register(new FpsWidget());
		ZoomModule zoom = modules.register(new ZoomModule());
		assertNull(new ConfigStore(file).load(modules));
		assertFalse(fps.isEnabled());
		assertFalse(zoom.isEnabled());
	}

	@Test
	void zoomSmoothsTowardsTargetAndScrollAdjustsLevel() {
		ZoomModule zoom = new ZoomModule();
		assertEquals(1f, zoom.fovMultiplier(0), 1e-6);
		assertFalse(zoom.onScroll(1), "scroll passes through when not zooming");

		zoom.setHeld(true);
		float halfway = zoom.fovMultiplier(SECOND / 20);
		assertTrue(halfway < 1f && halfway > 1f / ZoomModule.DEFAULT_LEVEL, "eases in, not instant");
		float settled = 0;
		for (int i = 2; i < 200; i++) {
			settled = zoom.fovMultiplier(i * SECOND / 20);
		}
		assertEquals(1f / ZoomModule.DEFAULT_LEVEL, settled, 1e-4);

		assertTrue(zoom.onScroll(1));
		assertTrue(zoom.level() > ZoomModule.DEFAULT_LEVEL);
		for (int i = 0; i < 100; i++) {
			zoom.onScroll(1);
		}
		assertEquals(ZoomModule.MAX_LEVEL, zoom.level(), 1e-4);

		zoom.setHeld(false);
		assertEquals(ZoomModule.DEFAULT_LEVEL, zoom.level(), 1e-6, "level resets on release");

		zoom.setEnabled(false);
		zoom.setHeld(true);
		assertFalse(zoom.isZooming(), "disabled module ignores the key");
	}

	@Test
	void zoomIgnoresHugeFrameGaps() {
		ZoomModule zoom = new ZoomModule();
		zoom.fovMultiplier(0);
		zoom.setHeld(true);
		// A 10-second hitch must not jump straight to the target (dt is capped).
		float after = zoom.fovMultiplier(10 * SECOND);
		assertTrue(after > 1f / ZoomModule.DEFAULT_LEVEL + 0.05f);
	}

	@Test
	void langFallsBackToEnglishAndKey() {
		Lang lang = new Lang();
		lang.setLanguage("ko_kr");
		assertEquals("좌표", lang.t("module.coordinates.name"));
		lang.setLanguage("fr_fr");
		assertEquals("Coordinates", lang.t("module.coordinates.name"));
		assertEquals("no.such.key", lang.t("no.such.key"));
	}

	@Test
	void keyLabelsAreShortened() {
		assertEquals("W", KeystrokesWidgetAccess.shorten("w"));
		assertEquals("LEF", KeystrokesWidgetAccess.shorten("Left Shift"));
		assertEquals("?", KeystrokesWidgetAccess.shorten(""));
	}

	/** Bridges to the package-private helper without widening its visibility. */
	static final class KeystrokesWidgetAccess {
		static String shorten(String s) {
			return dev.ff777.core.widget.WidgetTestAccess.shorten(s);
		}
	}
}
