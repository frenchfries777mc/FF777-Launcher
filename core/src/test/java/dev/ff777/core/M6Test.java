package dev.ff777.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ff777.core.config.ConfigStore;
import dev.ff777.core.game.EffectInfo;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.Module;
import dev.ff777.core.module.ModuleManager;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.ChoiceSetting;
import dev.ff777.core.module.setting.ColorSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.policy.ServerPolicyModule;
import dev.ff777.core.policy.ServerRule;
import dev.ff777.core.session.CombatTracker;
import dev.ff777.core.session.MotionTracker;
import dev.ff777.core.widget.Fmt;
import dev.ff777.core.widget.SpeedWidget;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class M6Test {
	static final class Sample extends Module {
		final BoolSetting flag = setting(new BoolSetting("flag", true));
		final IntSetting size = setting(new IntSetting("size", 5, 1, 12));
		final ChoiceSetting style = setting(new ChoiceSetting("style", "cross", "cross", "dot", "circle"));
		final ColorSetting color = setting(new ColorSetting("color", 0xFFFFFFFF));
		int enables;
		int disables;

		Sample() {
			super("sample", Category.PVP, true);
		}

		@Override
		protected void onEnable() {
			enables++;
		}

		@Override
		protected void onDisable() {
			disables++;
		}
	}

	// ---- Settings ----

	@Test
	void settingsSurviveSaveAndLoad(@TempDir File dir) throws Exception {
		File file = new File(dir, "ff777client.json");
		ModuleManager modules = new ModuleManager();
		Sample a = modules.register(new Sample());
		a.flag.set(false);
		a.size.set(9);
		a.style.set("circle");
		a.color.set(0x80FF0000);
		new ConfigStore(file).save(modules);

		ModuleManager modules2 = new ModuleManager();
		Sample b = modules2.register(new Sample());
		assertNull(new ConfigStore(file).load(modules2));
		assertFalse(b.flag.on());
		assertEquals(9, b.size.value());
		assertEquals("circle", b.style.get());
		assertEquals(0x80FF0000, b.color.argb());
	}

	@Test
	void badSettingValuesAreRepairedNotFatal() {
		Sample s = new Sample();
		JsonObject json = new JsonParser().parse("{\"enabled\":true,\"settings\":{"
			+ "\"flag\":\"yes\",\"size\":999,\"style\":\"triangle\",\"color\":\"not a color\"}}").getAsJsonObject();
		s.load(json);
		assertTrue(s.flag.on(), "a string is not a boolean: keep the value");
		assertEquals(12, s.size.value(), "numbers are clamped into range");
		assertEquals("cross", s.style.get(), "unknown options fall back to the default");
		assertEquals(0xFFFFFFFF, s.color.argb());

		s.style.set("dot");
		s.style.cycle(1);
		assertEquals("circle", s.style.get());
		s.style.cycle(1);
		assertEquals("cross", s.style.get(), "cycling wraps around");
		s.style.cycle(-1);
		assertEquals("circle", s.style.get());
	}

	@Test
	void colorsParseInBothForms() {
		assertEquals(Integer.valueOf(0xFF2563EB), ColorSetting.parse("#2563eb"));
		assertEquals(Integer.valueOf(0x802563EB), ColorSetting.parse("802563EB"));
		assertNull(ColorSetting.parse("#12345"));
		assertNull(ColorSetting.parse("#GGGGGG"));
		assertEquals("#FF2563EB", ColorSetting.toHex(0xFF2563EB));
	}

	@Test
	void sliderFractionMapsToWholeSteps() {
		IntSetting s = new IntSetting("t", 2, 1, 6);
		s.setFraction(0f);
		assertEquals(1, s.value());
		s.setFraction(1f);
		assertEquals(6, s.value());
		s.setFraction(0.5f);
		assertEquals(4, s.value());
		s.setFraction(7f);
		assertEquals(6, s.value());
	}

	// ---- Suspension (server policy) ----

	@Test
	void suspensionTurnsAModuleOffWithoutChangingTheChoice() {
		Sample s = new Sample();
		assertTrue(s.isActive());
		s.setSuspended(true);
		assertTrue(s.isEnabled(), "the player's choice is kept");
		assertFalse(s.isActive());
		assertEquals(1, s.disables);
		s.setEnabled(false);
		s.setSuspended(false);
		assertFalse(s.isActive(), "disabled stays disabled after the server");
		assertEquals(1, s.disables, "no second onDisable for a module that was already inactive");
		s.setEnabled(true);
		assertEquals(1, s.enables);
	}

	@Test
	void serverAddressesAreNormalized() {
		assertEquals("mc.hypixel.net", ServerRule.normalizeHost(" MC.Hypixel.NET:25565 "));
		assertEquals("hypixel.net", ServerRule.normalizeHost("hypixel.net."));
		assertEquals("::1", ServerRule.normalizeHost("[::1]:25565"));
		assertEquals("2001:db8::1", ServerRule.normalizeHost("2001:db8::1"));
		assertNull(ServerRule.normalizeHost("  "));
	}

	@Test
	void rulesMatchSubdomainsButNotLookalikes() {
		ServerRule rule = new ServerRule("Example", Arrays.asList("example.net"), Arrays.asList("reach"), true);
		assertTrue(rule.matches("example.net"));
		assertTrue(rule.matches("mc.example.net"));
		assertFalse(rule.matches("notexample.net"), "a different domain that only ends the same way");
		assertFalse(rule.matches("example.net.evil.com"));
	}

	@Test
	void policyCombinesBuiltInAndUserRules() {
		ServerRule preset = new ServerRule("Example", Arrays.asList("example.net"), Arrays.asList("reach", ServerPolicyModule.ID), true);
		ServerPolicyModule policy = new ServerPolicyModule(Collections.singletonList(preset));
		assertEquals(Collections.singleton("reach"), policy.disabledOn("play.example.net"), "the policy never suspends itself");

		JsonObject json = new JsonParser().parse("{\"enabled\":true,\"rules\":["
			+ "{\"name\":\"Mine\",\"hosts\":[\"*.my.server\"],\"disable\":[\"combo\"]},"
			+ "{\"hosts\":[],\"disable\":[\"x\"]},"
			+ "{\"hosts\":[\"localhost\"],\"disable\":[\"x\"]}]}").getAsJsonObject();
		policy.load(json);
		assertEquals(1, policy.userRules().size(), "rules without a real domain are dropped");
		assertEquals(Collections.singleton("combo"), policy.disabledOn("pvp.my.server"));

		policy.setEnabled(false);
		assertTrue(policy.disabledOn("play.example.net").isEmpty(), "turning the module off disables every rule");

		policy.setEnabled(true);
		JsonObject noBuiltIn = new JsonParser().parse("{\"settings\":{\"builtin\":false}}").getAsJsonObject();
		policy.load(noBuiltIn);
		assertTrue(policy.disabledOn("play.example.net").isEmpty());
		assertEquals(Collections.singleton("combo"), policy.disabledOn("pvp.my.server"), "user rules still apply");
	}

	@Test
	void shippedPresetsAreFewAndConservative() {
		ServerPolicyModule policy = new ServerPolicyModule();
		assertFalse(policy.presets().isEmpty());
		for (ServerRule rule : policy.presets()) {
			assertTrue(rule.builtIn);
			assertFalse(rule.disable.contains(ServerPolicyModule.ID));
		}
		assertEquals(new java.util.LinkedHashSet<String>(Arrays.asList("reach", "freelook")), policy.disabledOn("mc.hypixel.net"));
		assertTrue(policy.disabledOn("example.org").isEmpty());
	}

	// ---- Speed ----

	@Test
	void speedIsAveragedAndTeleportsAreIgnored() {
		MotionTracker m = new MotionTracker();
		for (int i = 0; i <= 20; i++) {
			m.sample(i * 0.28, 0, false, false, false); // 5.6 blocks per second
		}
		assertEquals(5.6, m.speed(), 1e-9);
		assertEquals(5.6, m.best(), 1e-9);
		assertEquals(20 * 0.28, m.distance(), 1e-9);

		m.sample(1000, 0, false, false, false); // /tp
		assertEquals(0, m.speed(), 1e-9);
		assertEquals(20 * 0.28, m.distance(), 1e-9, "teleports do not count as distance");
		assertEquals(5.6, m.best(), 1e-9);
	}

	@Test
	void flyingAndKnockbackNeverSetARecord() {
		MotionTracker m = new MotionTracker();
		double x = 0;
		for (int i = 0; i < 40; i++) {
			x += 1.0; // 20 b/s while flying
			m.sample(x, 0, true, false, false);
		}
		assertEquals(20, m.speed(), 1e-9, "shown live");
		assertEquals(0, m.best(), 1e-9, "but never a record");

		for (int i = 0; i < 9; i++) {
			x += 0.3;
			m.sample(x, 0, false, false, false);
		}
		assertEquals(0, m.best(), 1e-9, "the window still holds flight");
		for (int i = 0; i < 20; i++) {
			x += 0.3;
			m.sample(x, 0, false, i == 15, false); // one knockback tick
		}
		assertEquals(6.0, m.best(), 1e-9);
	}

	@Test
	void speedRecordIsKeptAndSanityChecked() {
		SpeedWidget w = new SpeedWidget();
		JsonObject json = new JsonParser().parse("{\"record\":7.5}").getAsJsonObject();
		w.load(json);
		assertEquals(7.5, w.record(), 1e-9);
		JsonObject saved = new JsonObject();
		w.save(saved);
		assertEquals(7.5, saved.get("record").getAsDouble(), 1e-9);

		SpeedWidget edited = new SpeedWidget();
		edited.load(new JsonParser().parse("{\"record\":9999}").getAsJsonObject());
		assertEquals(0, edited.record(), 1e-9, "impossible records from a hand-edited file are ignored");
	}

	// ---- Combat ----

	static final class Hurt implements CombatTracker.HurtLookup {
		final Map<Object, Integer> values = new HashMap<Object, Integer>();

		@Override
		public int hurtTime(Object entity) {
			Integer v = values.get(entity);
			return v == null ? -1 : v;
		}
	}

	@Test
	void comboCountsConfirmedHitsOnly() {
		CombatTracker c = new CombatTracker();
		Hurt hurt = new Hurt();
		Object target = new Object();
		hurt.values.put(target, 0);

		c.onAttack(target, 2.91, 0, 1);
		c.tick(1, 0, 0, hurt);
		assertEquals(0, c.combo(), "the server has not confirmed yet");
		hurt.values.put(target, 10);
		c.tick(3, 0, 0, hurt);
		assertEquals(1, c.combo());
		assertEquals(2.91, c.lastReach(), 1e-9);

		// A swing that the server never confirms (missed, blocked or out of range) does not count.
		hurt.values.put(target, 4);
		c.onAttack(target, 3.4, 4, 10);
		for (long t = 10; t < 10 + CombatTracker.CONFIRM_TICKS + 2; t++) {
			hurt.values.put(target, Math.max(0, 4 - (int) (t - 10)));
			c.tick(t, 0, 0, hurt);
		}
		assertEquals(1, c.combo());
		assertEquals(2.91, c.lastReach(), 1e-9, "unconfirmed distances are not shown");

		c.onAttack(target, 3.0, 0, 40);
		hurt.values.put(target, 10);
		c.tick(41, 0, 0, hurt);
		assertEquals(2, c.combo());

		c.tick(42, 0, 10, hurt); // the player got hit
		assertEquals(0, c.combo());
		assertEquals(2, c.bestCombo());
	}

	@Test
	void comboEndsAfterATimeout() {
		CombatTracker c = new CombatTracker();
		Hurt hurt = new Hurt();
		Object target = new Object();
		hurt.values.put(target, 0);
		c.onAttack(target, 2.5, 0, 0);
		hurt.values.put(target, 10);
		c.tick(1, 0, 0, hurt);
		assertEquals(1, c.combo());
		c.tick(1 + CombatTracker.COMBO_TIMEOUT_TICKS, 0, 0, hurt);
		assertEquals(1, c.combo());
		c.tick(2 + CombatTracker.COMBO_TIMEOUT_TICKS, 0, 0, hurt);
		assertEquals(0, c.combo());
	}

	// ---- Formatting ----

	@Test
	void formatting() {
		assertEquals("0:05", Fmt.duration(5_000_000_000L));
		assertEquals("1:02:03", Fmt.duration(3723_000_000_000L));
		assertEquals("523 m", Fmt.distance(523.4));
		assertEquals("1.24 km", Fmt.distance(1240));
		assertEquals("Speed II", new EffectInfo(null, "Speed", 1, 100, false, true).displayName());
		assertEquals("Haste", new EffectInfo(null, "Haste", 0, 100, false, true).displayName());
		assertEquals("1:30", new EffectInfo(null, "x", 0, 1800, false, true).time());
		assertEquals("XIV", EffectInfo.roman(14));
	}
}
