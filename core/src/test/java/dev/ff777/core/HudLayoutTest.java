package dev.ff777.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ff777.core.game.EquipSlot;
import dev.ff777.core.game.GameKey;
import dev.ff777.core.game.GameView;
import dev.ff777.core.game.ItemInfo;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.widget.ArmorWidget;
import dev.ff777.core.widget.BlockCounterWidget;
import dev.ff777.core.widget.ComboWidget;
import dev.ff777.core.widget.CooldownWidget;
import dev.ff777.core.widget.EffectsWidget;
import dev.ff777.core.widget.ReachWidget;
import dev.ff777.core.widget.SpeedWidget;
import dev.ff777.core.widget.StatsWidget;
import dev.ff777.core.widget.WarningsWidget;
import dev.ff777.core.widget.CoordinatesWidget;
import dev.ff777.core.widget.CpsWidget;
import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.HudWidget;
import dev.ff777.core.widget.KeystrokesWidget;
import dev.ff777.core.widget.PingWidget;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HudLayoutTest {
	/** 6 px per character, 9 px lines: close enough to Minecraft's font for layout tests. */
	static class FakeCanvas implements Canvas {
		final int w;
		final int h;

		FakeCanvas(int w, int h) {
			this.w = w;
			this.h = h;
		}

		public void fill(int x1, int y1, int x2, int y2, int argb) {
		}

		public void text(String text, int x, int y, int argb, boolean shadow) {
		}

		public int textWidth(String text) {
			return text.length() * 6;
		}

		public int lineHeight() {
			return 9;
		}

		public void item(Object itemHandle, int x, int y) {
		}

		public int width() {
			return w;
		}

		public int height() {
			return h;
		}

		public void enableClip(int x1, int y1, int x2, int y2) {
		}

		public void pushTransform(int x, int y, float scale) {
		}

		public void popTransform() {
		}

		public void disableClip() {
		}
	}

	static class FakeGame implements GameView {
		public int fps() {
			return 144;
		}

		public boolean inWorld() {
			return true;
		}

		public double x() {
			return 1;
		}

		public double y() {
			return 64;
		}

		public double z() {
			return -3;
		}

		public String facing() {
			return "east";
		}

		public int pingMs() {
			return 20;
		}

		public boolean keyDown(GameKey key) {
			return false;
		}

		public String keyLabel(GameKey key) {
			return "W";
		}

		public ItemInfo equipment(EquipSlot slot) {
			return slot == EquipSlot.HEAD ? new ItemInfo("helmet", true, 10, 363, 1) : null;
		}

		public String languageCode() {
			return "en_us";
		}
	}

	private static boolean overlap(int[] a, int[] b) {
		return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
	}

	@Test
	void defaultWidgetsNeverOverlapOnTheSmallestCommonScreen() {
		List<HudWidget> widgets = new ArrayList<HudWidget>(Arrays.asList(
			new FpsWidget(), new PingWidget(), new CpsWidget(), new CoordinatesWidget(), new KeystrokesWidget(), new ArmorWidget()));
		// 854x480 at GUI scale 2 → 427x240: the default window at the default auto scale.
		FakeCanvas canvas = new FakeCanvas(427, 240);
		HudContext ctx = new HudContext(new FakeGame(), new ClickTracker(), new Lang(), 0, false);
		Map<HudWidget, int[]> layout = HudLayout.compute(widgets, canvas, ctx, 427, 240);
		assertEquals(widgets.size(), layout.size());
		List<int[]> boxes = new ArrayList<int[]>(layout.values());
		for (int i = 0; i < boxes.size(); i++) {
			int[] a = boxes.get(i);
			assertTrue(a[0] >= 0 && a[1] >= 0 && a[0] + a[2] <= 427 && a[1] + a[3] <= 240, "on screen: " + Arrays.toString(a));
			for (int j = i + 1; j < boxes.size(); j++) {
				assertFalse(overlap(a, boxes.get(j)), Arrays.toString(a) + " overlaps " + Arrays.toString(boxes.get(j)));
			}
		}
		int[] armor = layout.get(widgets.get(5));
		assertEquals(427 - HudLayout.MARGIN, armor[0] + armor[2], "armor hugs the right edge");
	}

	@Test
	void cooldownBarIsHiddenOnVersionsWithoutCooldown() {
		CooldownWidget cooldown = new CooldownWidget();
		cooldown.setEnabled(true);
		FakeCanvas canvas = new FakeCanvas(427, 240);
		HudContext modern = new HudContext(new FakeGame(), new ClickTracker(), new Lang(), 0, true);
		assertTrue(cooldown.width(canvas, modern) > 0, "shown in the editor where a cooldown exists");
		GameView legacy = new FakeGame() {
			@Override
			public boolean hasAttackCooldown() {
				return false;
			}
		};
		HudContext old = new HudContext(legacy, new ClickTracker(), new Lang(), 0, true);
		assertEquals(0, cooldown.width(canvas, old), "1.8 has no cooldown: nothing to show, even in the editor");
		assertEquals(0, cooldown.height(canvas, old));
	}

	@Test
	void everyWidgetFitsWhenAllAreOn() {
		List<HudWidget> widgets = new ArrayList<HudWidget>(Arrays.asList(
			new FpsWidget(), new PingWidget(), new CpsWidget(), new CoordinatesWidget(), new KeystrokesWidget(), new ArmorWidget(),
			new StatsWidget(), new EffectsWidget(), new ComboWidget(), new ReachWidget(), new CooldownWidget(), new WarningsWidget(),
			new SpeedWidget(), new BlockCounterWidget()));
		for (HudWidget widget : widgets) {
			widget.setEnabled(true);
		}
		FakeCanvas canvas = new FakeCanvas(427, 240);
		// The editor shows every widget, even those that are empty during play.
		HudContext ctx = new HudContext(new FakeGame(), new ClickTracker(), new Lang(), 0, true);
		Map<HudWidget, int[]> layout = HudLayout.compute(widgets, canvas, ctx, 427, 240);
		assertEquals(widgets.size(), layout.size());
		List<int[]> boxes = new ArrayList<int[]>(layout.values());
		for (int i = 0; i < boxes.size(); i++) {
			int[] a = boxes.get(i);
			assertTrue(a[0] >= 0 && a[1] >= 0 && a[0] + a[2] <= 427 && a[1] + a[3] <= 240, "on screen: " + Arrays.toString(a));
			for (int j = i + 1; j < boxes.size(); j++) {
				assertFalse(overlap(a, boxes.get(j)), Arrays.toString(a) + " overlaps " + Arrays.toString(boxes.get(j)));
			}
		}
	}

	@Test
	void customPositionWinsAndDisabledWidgetsAreSkipped() {
		FpsWidget fps = new FpsWidget();
		PingWidget ping = new PingWidget();
		ping.setEnabled(false);
		fps.moveTo(100, 50, 400, 300, 50, 20);
		FakeCanvas canvas = new FakeCanvas(400, 300);
		HudContext ctx = new HudContext(new FakeGame(), new ClickTracker(), new Lang(), 0, false);
		Map<HudWidget, int[]> layout = HudLayout.compute(Arrays.<HudWidget>asList(fps, ping), canvas, ctx, 400, 300);
		assertNull(layout.get(ping));
		int[] b = layout.get(fps);
		assertEquals(fps.x(400, b[2]), b[0]);
		assertEquals(fps.y(300, b[3]), b[1]);
	}
}
