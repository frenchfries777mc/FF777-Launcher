package dev.ff777.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.HudWidget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WidgetScaleTest {
	/** Records transforms and where text lands, to check that a scaled widget is drawn through the transform. */
	static final class RecordingCanvas extends HudLayoutTest.FakeCanvas {
		final List<String> calls = new ArrayList<String>();

		RecordingCanvas() {
			super(400, 200);
		}

		@Override
		public void text(String text, int x, int y, int argb, boolean shadow) {
			calls.add("text@" + x + "," + y);
		}

		@Override
		public void pushTransform(int x, int y, float scale) {
			calls.add("push@" + x + "," + y + "x" + scale);
		}

		@Override
		public void popTransform() {
			calls.add("pop");
		}
	}

	private static HudContext ctx() {
		return new HudContext(new HudLayoutTest.FakeGame(), new ClickTracker(), new Lang(), 0, false);
	}

	@Test
	void scaleIsRoundedAndKeptInRange() {
		FpsWidget w = new FpsWidget();
		assertEquals(1f, w.scale());
		w.setScale(1.26f);
		assertEquals(1.3f, w.scale(), 1e-6);
		w.setScale(5f);
		assertEquals(HudWidget.MAX_SCALE, w.scale(), 1e-6);
		w.setScale(0.1f);
		assertEquals(HudWidget.MIN_SCALE, w.scale(), 1e-6);
		w.setScale(Float.NaN);
		assertEquals(1f, w.scale(), 1e-6);
		// Ten wheel notches up from 1.0 land exactly on 2.0, not 1.9999.
		w.setScale(1f);
		for (int i = 0; i < 10; i++) {
			w.setScale(w.scale() + HudWidget.SCALE_STEP);
		}
		assertEquals(2f, w.scale(), 0f);
	}

	@Test
	void scaleIsSavedOnlyWhenChanged() {
		FpsWidget w = new FpsWidget();
		JsonObject json = new JsonObject();
		w.save(json);
		assertFalse(json.has("scale"));
		w.setScale(1.5f);
		json = new JsonObject();
		w.save(json);
		assertEquals(1.5f, json.get("scale").getAsFloat(), 1e-6);

		FpsWidget loaded = new FpsWidget();
		loaded.load(json);
		assertEquals(1.5f, loaded.scale(), 1e-6);
		json.addProperty("scale", "nonsense");
		loaded.load(json);
		assertEquals(1f, loaded.scale(), 1e-6);
		loaded.setScale(1.5f);
		loaded.reset();
		assertEquals(1f, loaded.scale(), 1e-6);
	}

	@Test
	void layoutUsesTheScaledSize() {
		RecordingCanvas canvas = new RecordingCanvas();
		HudContext ctx = ctx();
		FpsWidget w = new FpsWidget();
		int naturalW = w.width(canvas, ctx);
		int naturalH = w.height(canvas, ctx);
		w.setScale(1.5f);
		Map<HudWidget, int[]> layout = HudLayout.compute(Collections.<HudWidget>singletonList(w), canvas, ctx, 400, 200);
		int[] b = layout.get(w);
		assertEquals((int) Math.ceil(naturalW * 1.5), b[2]);
		assertEquals((int) Math.ceil(naturalH * 1.5), b[3]);
	}

	@Test
	void scaledWidgetsAreDrawnThroughTheTransform() {
		RecordingCanvas plain = new RecordingCanvas();
		FpsWidget w = new FpsWidget();
		w.renderAt(plain, ctx(), 10, 20);
		assertFalse(plain.calls.contains("pop"), "normal size draws directly");

		RecordingCanvas scaled = new RecordingCanvas();
		w.setScale(2f);
		w.renderAt(scaled, ctx(), 10, 20);
		assertEquals("push@10,20x2.0", scaled.calls.get(0));
		assertEquals("pop", scaled.calls.get(scaled.calls.size() - 1));
		// Inside the transform the widget draws from its own origin: the same calls, shifted by (-10, -20).
		List<String> inside = scaled.calls.subList(1, scaled.calls.size() - 1);
		assertEquals(plain.calls.size(), inside.size());
		for (int i = 0; i < inside.size(); i++) {
			String[] a = plain.calls.get(i).substring(5).split(",");
			String[] b = inside.get(i).substring(5).split(",");
			assertEquals(Integer.parseInt(a[0]) - 10, Integer.parseInt(b[0]));
			assertEquals(Integer.parseInt(a[1]) - 20, Integer.parseInt(b[1]));
		}
	}
}
