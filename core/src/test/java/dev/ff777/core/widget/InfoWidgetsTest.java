package dev.ff777.core.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.ff777.core.game.KeyBindingInfo;
import dev.ff777.core.game.UseKind;
import dev.ff777.core.module.KeyPresetsModule;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class InfoWidgetsTest {
	private static final long SECOND = 1_000_000_000L;

	@Test
	void tpsComesFromTheTimeUpdateInterval() {
		TpsWidget tps = new TpsWidget();
		assertEquals(-1, tps.tps(), 0.001);
		long t = 1000;
		tps.onTimeUpdate(t);
		assertEquals(-1, tps.tps(), 0.001);
		for (int i = 0; i < 5; i++) {
			t += 2 * SECOND;
			tps.onTimeUpdate(t);
		}
		assertEquals(10.0, tps.tps(), 0.01);
		// A healthy server never reads above 20, and a long stall is not averaged in.
		TpsWidget fast = new TpsWidget();
		fast.onTimeUpdate(1);
		fast.onTimeUpdate(1 + SECOND / 2);
		assertEquals(20.0, fast.tps(), 0.001);
		fast.onTimeUpdate(1 + 30 * SECOND);
		assertEquals(20.0, fast.tps(), 0.001);
		assertEquals(0, fast.stalledNanos(1 + 31 * SECOND));
		assertEquals(4 * SECOND, fast.stalledNanos(1 + 34 * SECOND));
	}

	@Test
	void chargeFollowsTheGameCurves() {
		assertEquals(1f, UseBarWidget.charge(UseKind.BOW, 20, 25, true), 0.001f);
		assertEquals((0.25f + 1f) / 3f, UseBarWidget.charge(UseKind.BOW, 10, 25, true), 0.001f);
		assertEquals(0.4f, UseBarWidget.charge(UseKind.CROSSBOW, 10, 25, true), 0.001f);
		assertEquals(1f, UseBarWidget.charge(UseKind.TRIDENT, 10, 25, true), 0.001f);
		assertEquals(0.4f, UseBarWidget.charge(UseKind.SHIELD, 2, 25, true), 0.001f);
		assertEquals(1f, UseBarWidget.charge(UseKind.SHIELD, 0, 25, false), 0.001f);
		assertEquals(0f, UseBarWidget.charge(UseKind.OTHER, 30, 25, true), 0.001f);
	}

	@Test
	void stopwatchStartsStopsAndClears() {
		StopwatchWidget s = new StopwatchWidget();
		s.onKey(5 * SECOND);
		assertFalse(s.isRunning(), "off by default: the key does nothing");
		s.setEnabled(true);
		s.onKey(5 * SECOND);
		assertTrue(s.isRunning());
		assertEquals(3 * SECOND, s.elapsedNanos(8 * SECOND));
		s.onKey(75 * SECOND + 340_000_000L);
		assertFalse(s.isRunning());
		assertEquals("1:10.34", StopwatchWidget.format(s.elapsedNanos(999 * SECOND)));
		s.onKey(100 * SECOND);
		assertEquals(0, s.elapsedNanos(100 * SECOND));
		assertEquals("0:00.00", StopwatchWidget.format(0));
	}

	@Test
	void shareCodeRoundTripsAndRejectsOtherText() {
		List<HudWidget> a = Arrays.<HudWidget>asList(new FpsWidget(), new StopwatchWidget());
		a.get(0).moveTo(100, 50, 400, 300, 40, 12);
		a.get(0).setScale(1.5f);
		a.get(1).setEnabled(true);
		String code = HudShareCode.encode(a);
		assertTrue(code.startsWith(HudShareCode.PREFIX));

		List<HudWidget> b = Arrays.<HudWidget>asList(new FpsWidget(), new StopwatchWidget());
		assertEquals(2, HudShareCode.apply("  " + code + "\n", b));
		assertTrue(b.get(0).hasCustomPosition());
		assertEquals(a.get(0).relX(), b.get(0).relX(), 0.0001f);
		assertEquals(1.5f, b.get(0).scale(), 0.0001f);
		assertTrue(b.get(1).isEnabled());

		assertThrows(IllegalArgumentException.class, () -> HudShareCode.decode(null));
		assertThrows(IllegalArgumentException.class, () -> HudShareCode.decode("hello"));
		assertThrows(IllegalArgumentException.class, () -> HudShareCode.decode(HudShareCode.PREFIX + "!!!"));
		assertThrows(IllegalArgumentException.class, () -> HudShareCode.decode(HudShareCode.PREFIX + "AAAA"));
		assertThrows(IllegalArgumentException.class, () -> HudShareCode.apply(code, new ArrayList<HudWidget>()));
	}

	@Test
	void keyPresetsStoreCompareAndFindConflicts() {
		List<KeyBindingInfo> keys = Arrays.asList(
			new KeyBindingInfo("key.forward", "Forward", "w", "W"),
			new KeyBindingInfo("key.map", "Map", "w", "W"),
			new KeyBindingInfo("key.jump", "Jump", "space", "Space"),
			new KeyBindingInfo("key.none", "Nothing", "", ""),
			new KeyBindingInfo("key.none2", "Nothing 2", "", ""));
		List<String[]> conflicts = KeyPresetsModule.conflicts(keys);
		assertEquals(1, conflicts.size());
		assertEquals("W", conflicts.get(0)[0]);
		assertEquals("Forward, Map", conflicts.get(0)[1]);

		KeyPresetsModule m = new KeyPresetsModule();
		assertNull(m.preset(0));
		m.store(0, keys);
		m.store(9, keys);
		assertEquals(0, KeyPresetsModule.differences(m.preset(0), keys));
		List<KeyBindingInfo> changed = Arrays.asList(new KeyBindingInfo("key.forward", "Forward", "up", "Up"), new KeyBindingInfo("key.new", "New", "n", "N"));
		assertEquals(1, KeyPresetsModule.differences(m.preset(0), changed));

		JsonObject json = new JsonObject();
		m.save(json);
		KeyPresetsModule loaded = new KeyPresetsModule();
		loaded.load(json);
		assertEquals("space", loaded.preset(0).get("key.jump"));
		assertNull(loaded.preset(1));
	}

	@Test
	void waypointsSurviveSaveAndLoad() {
		WaypointsWidget w = new WaypointsWidget();
		JsonObject json = new JsonObject();
		w.save(json);
		JsonObject point = new JsonObject();
		point.addProperty("n", "Home");
		point.addProperty("x", -12);
		point.addProperty("y", 64);
		point.addProperty("z", 300);
		point.addProperty("s", "mp:example.org");
		json.get("points").getAsJsonArray().add(point);
		json.get("points").getAsJsonArray().add(new JsonObject());
		WaypointsWidget loaded = new WaypointsWidget();
		loaded.load(json);
		assertEquals(1, loaded.total());
		JsonObject again = new JsonObject();
		loaded.save(again);
		assertEquals("Home", again.get("points").getAsJsonArray().get(0).getAsJsonObject().get("n").getAsString());
	}
}
