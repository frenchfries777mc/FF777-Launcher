package dev.ff777.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.ff777.core.config.ConfigStore;
import dev.ff777.core.module.HudStyleModule;
import dev.ff777.core.module.ModuleManager;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.ChoiceSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import dev.ff777.core.widget.CoordinatesWidget;
import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.HudProfiles;
import dev.ff777.core.widget.HudWidget;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HudStyleProfileTest {
	@AfterEach
	void resetStyle() {
		HudStyle.reset();
	}

	@Test
	void styleFollowsSettingsAndResetsWhenOff() {
		HudStyleModule style = new HudStyleModule();
		((ChoiceSetting) style.settings().get(0)).set("light");
		((IntSetting) style.settings().get(1)).set(100);
		((BoolSetting) style.settings().get(2)).set(true);
		style.apply();
		assertEquals(Theme.WHITE, HudStyle.panel());
		assertEquals(Theme.INK, HudStyle.value());
		assertTrue(HudStyle.shadow());
		((IntSetting) style.settings().get(1)).set(0);
		style.apply();
		assertEquals(0, HudStyle.panel() >>> 24, "0% opacity is fully clear");
		style.setEnabled(false);
		assertEquals(Theme.HUD_PANEL, HudStyle.panel());
		assertFalse(HudStyle.shadow());
	}

	@Test
	void roundedBoxSkipsCorners() {
		final List<int[]> fills = new ArrayList<int[]>();
		HudLayoutTest.FakeCanvas canvas = new HudLayoutTest.FakeCanvas(100, 100) {
			@Override
			public void fill(int x1, int y1, int x2, int y2, int argb) {
				fills.add(new int[] {x1, y1, x2, y2});
			}
		};
		HudStyle.set(0xFF000000, 0, 0, 0, 0, 0, 0, 0, false, true);
		HudStyle.panel(canvas, 10, 10, 20, 10);
		for (int[] f : fills) {
			boolean coversTopLeft = f[0] <= 10 && 10 < f[2] && f[1] <= 10 && 10 < f[3];
			assertFalse(coversTopLeft, "corner pixel stays empty");
		}
	}

	@Test
	void alignedEdgeStaysPutWhenWidthChanges() {
		FpsWidget fps = new FpsWidget();
		fps.moveTo(300, 50, 400, 300, 60, 20); // right edge at 360
		fps.setAlign(HudWidget.Align.RIGHT);
		assertEquals(300, fps.x(400, 60));
		assertEquals(320, fps.x(400, 40), "narrower content keeps the right edge at 360");
		fps.setAlign(HudWidget.Align.LEFT);
		assertEquals(300, fps.x(400, 40));
		fps.setAlign(HudWidget.Align.CENTER);
		assertEquals(310, fps.x(400, 40));
		assertEquals(280, fps.x(400, 100), "wider content grows both ways from the center");
		assertEquals(0, fps.x(400, 700), "clamped to the screen");

		fps.setAlign(HudWidget.Align.AUTO);
		fps.moveTo(380, 10, 400, 300, 20, 10); // against the right edge
		assertEquals(HudWidget.Align.RIGHT, fps.effectiveAlign());
		assertEquals(370, fps.x(400, 30));

		JsonObject json = fps.saveLayout();
		FpsWidget copy = new FpsWidget();
		copy.loadLayout(json);
		assertEquals(370, copy.x(400, 30));
	}

	@Test
	void profilesKeepSeparateLayouts() throws Exception {
		ModuleManager modules = new ModuleManager();
		FpsWidget fps = modules.register(new FpsWidget());
		CoordinatesWidget coords = modules.register(new CoordinatesWidget());
		HudProfiles profiles = new HudProfiles();

		fps.moveTo(10, 10, 400, 300, 40, 10);
		profiles.switchTo("pvp", modules.widgets());
		assertEquals("pvp", profiles.active());
		assertTrue(fps.hasCustomPosition(), "a new profile starts as a copy");
		fps.setScale(1.5f);
		coords.setEnabled(false);

		profiles.switchTo("default", modules.widgets());
		assertEquals(1f, fps.scale(), 1e-6);
		assertTrue(coords.isEnabled());
		profiles.switchTo("pvp", modules.widgets());
		assertEquals(1.5f, fps.scale(), 1e-6);
		assertFalse(coords.isEnabled());

		File file = Files.createTempFile("ff777", ".json").toFile();
		file.deleteOnExit();
		new ConfigStore(file).save(modules, profiles);

		ModuleManager modules2 = new ModuleManager();
		FpsWidget fps2 = modules2.register(new FpsWidget());
		CoordinatesWidget coords2 = modules2.register(new CoordinatesWidget());
		HudProfiles profiles2 = new HudProfiles();
		new ConfigStore(file).load(modules2, profiles2);
		assertEquals("pvp", profiles2.active());
		assertEquals(1.5f, fps2.scale(), 1e-6);
		profiles2.switchTo("default", modules2.widgets());
		assertEquals(1f, fps2.scale(), 1e-6);
		assertTrue(coords2.isEnabled());
	}
}
