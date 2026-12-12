package dev.ff777.core;

import dev.ff777.core.config.ConfigStore;
import dev.ff777.core.game.GameView;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.module.BlockOutlineModule;
import dev.ff777.core.module.CrosshairModule;
import dev.ff777.core.module.HitboxesModule;
import dev.ff777.core.module.ChatModule;
import dev.ff777.core.module.HudStyleModule;
import dev.ff777.core.module.ScreenshotModule;
import dev.ff777.core.module.TabPingModule;
import dev.ff777.core.module.LowHealthModule;
import dev.ff777.core.module.Module;
import dev.ff777.core.module.ModuleManager;
import dev.ff777.core.module.FreeLookModule;
import dev.ff777.core.module.ToggleSneakModule;
import dev.ff777.core.module.ToggleSprintModule;
import dev.ff777.core.module.FullbrightModule;
import dev.ff777.core.module.OverlaysModule;
import dev.ff777.core.module.ParticlesModule;
import dev.ff777.core.module.ScoreboardModule;
import dev.ff777.core.module.StreamerModule;
import dev.ff777.core.module.OldAnimationsModule;
import dev.ff777.core.module.ZoomModule;
import dev.ff777.core.module.KeyPresetsModule;
import dev.ff777.core.widget.InventoryWidget;
import dev.ff777.core.widget.StopwatchWidget;
import dev.ff777.core.widget.TpsWidget;
import dev.ff777.core.widget.UseBarWidget;
import dev.ff777.core.widget.WaypointsWidget;
import dev.ff777.core.policy.ServerPolicyModule;
import dev.ff777.core.policy.ServerRule;
import dev.ff777.core.session.GameSession;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.ui.ChatCopyScreen;
import dev.ff777.core.ui.MenuScreen;
import dev.ff777.core.ui.ScreenHost;
import dev.ff777.core.widget.ArmorWidget;
import dev.ff777.core.widget.BlockCounterWidget;
import dev.ff777.core.widget.ComboWidget;
import dev.ff777.core.widget.CompassWidget;
import dev.ff777.core.widget.CooldownWidget;
import dev.ff777.core.widget.DeathPointWidget;
import dev.ff777.core.widget.EnvironmentWidget;
import dev.ff777.core.widget.ItemCooldownWidget;
import dev.ff777.core.widget.MemoryWidget;
import dev.ff777.core.widget.ServerInfoWidget;
import dev.ff777.core.widget.EffectsWidget;
import dev.ff777.core.widget.CoordinatesWidget;
import dev.ff777.core.widget.CpsWidget;
import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.HudProfiles;
import dev.ff777.core.widget.HudWidget;
import dev.ff777.core.widget.KeystrokesWidget;
import dev.ff777.core.widget.PingWidget;
import dev.ff777.core.widget.ReachWidget;
import dev.ff777.core.widget.SpeedWidget;
import dev.ff777.core.widget.StatsWidget;
import dev.ff777.core.widget.WarningsWidget;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Version-independent heart of FF777. A version adapter creates it once with its own
 * {@link GameView} and {@link ScreenHost}, then forwards HUD rendering, input and FOV.
 */
public final class FF777Core {
	public static final String MOD_ID = "ff777client";
	private static final Logger LOG = Logger.getLogger("FF777");
	private static FF777Core instance;

	private final String version;
	private final GameView game;
	private final ScreenHost host;
	private final ConfigStore config;
	private final Lang lang = new Lang();
	private final ModuleManager modules = new ModuleManager();
	private final ClickTracker clicks = new ClickTracker();
	private final GameSession session = new GameSession();
	private final Notices notices = new Notices();
	private final ZoomModule zoom;
	private final FreeLookModule freeLook;
	private final ToggleSneakModule toggleSneak;
	private final ToggleSprintModule toggleSprint;
	private final FullbrightModule fullbright;
	private final OverlaysModule overlays;
	private final ParticlesModule particles;
	private final ScoreboardModule scoreboard;
	private final StreamerModule streamer;
	private final OldAnimationsModule oldAnimations;
	private final TpsWidget tps;
	private final StopwatchWidget stopwatch;
	private final WaypointsWidget waypoints;
	private final CrosshairModule crosshair;
	private final EffectsWidget effects;
	private final WarningsWidget warnings;
	private final BlockOutlineModule outline;
	private final ServerPolicyModule policy;
	private final HudStyleModule style;
	private final LowHealthModule lowHealth;
	private final ChatModule chat;
	private final TabPingModule tabPing;
	private final ScreenshotModule screenshots;
	private final HudProfiles profiles = new HudProfiles();
	private boolean editorOpen;
	private String policyHost;
	private Set<String> suspendedIds = Collections.emptySet();

	private FF777Core(String version, GameView game, ScreenHost host, File configFile) {
		this.version = version;
		this.game = game;
		this.host = host;
		this.config = new ConfigStore(configFile);

		style = modules.register(new HudStyleModule());
		modules.register(new FpsWidget());
		modules.register(new PingWidget());
		modules.register(new CpsWidget());
		modules.register(new CoordinatesWidget());
		modules.register(new EnvironmentWidget());
		modules.register(new DeathPointWidget());
		modules.register(new ServerInfoWidget());
		modules.register(new MemoryWidget());
		modules.register(new KeystrokesWidget());
		modules.register(new ArmorWidget());
		modules.register(new StatsWidget());
		effects = modules.register(new EffectsWidget());
		crosshair = modules.register(new CrosshairModule());
		modules.register(new ComboWidget());
		modules.register(new ReachWidget());
		modules.register(new CooldownWidget());
		modules.register(new ItemCooldownWidget());
		lowHealth = modules.register(new LowHealthModule());
		warnings = modules.register(new WarningsWidget());
		modules.register(new HitboxesModule());
		zoom = modules.register(new ZoomModule());
		freeLook = modules.register(new FreeLookModule());
		toggleSneak = modules.register(new ToggleSneakModule());
		toggleSprint = modules.register(new ToggleSprintModule());
		fullbright = modules.register(new FullbrightModule());
		overlays = modules.register(new OverlaysModule());
		particles = modules.register(new ParticlesModule());
		scoreboard = modules.register(new ScoreboardModule());
		streamer = modules.register(new StreamerModule());
		oldAnimations = modules.register(new OldAnimationsModule());
		tps = modules.register(new TpsWidget());
		modules.register(new InventoryWidget());
		modules.register(new UseBarWidget());
		stopwatch = modules.register(new StopwatchWidget());
		waypoints = modules.register(new WaypointsWidget());
		modules.register(new KeyPresetsModule());
		modules.register(new SpeedWidget());
		modules.register(new CompassWidget());
		modules.register(new BlockCounterWidget());
		outline = modules.register(new BlockOutlineModule());
		chat = modules.register(new ChatModule());
		tabPing = modules.register(new TabPingModule());
		screenshots = modules.register(new ScreenshotModule());
		File gameDir = configFile.getAbsoluteFile().getParentFile() == null ? null : configFile.getAbsoluteFile().getParentFile().getParentFile();
		if (gameDir != null) {
			screenshots.setFolder(new File(gameDir, "screenshots"));
		}
		policy = modules.register(new ServerPolicyModule());

		String warning = config.load(modules, profiles);
		style.apply();
		if (warning != null) {
			LOG.warning(warning);
		}
	}

	public static FF777Core init(String version, GameView game, ScreenHost host, File configFile) {
		if (instance != null) {
			throw new IllegalStateException("FF777Core already initialized");
		}
		instance = new FF777Core(version, game, host, configFile);
		return instance;
	}

	public static FF777Core get() {
		return instance;
	}

	public String version() {
		return version;
	}

	public GameView game() {
		return game;
	}

	public ScreenHost host() {
		return host;
	}

	public Lang lang() {
		lang.setLanguage(game.languageCode());
		return lang;
	}

	public ModuleManager modules() {
		return modules;
	}

	public ClickTracker clicks() {
		return clicks;
	}

	public ZoomModule zoom() {
		return zoom;
	}

	public FreeLookModule freeLook() {
		return freeLook;
	}

	public ToggleSneakModule toggleSneak() {
		return toggleSneak;
	}

	public ToggleSprintModule toggleSprint() {
		return toggleSprint;
	}

	public FullbrightModule fullbright() {
		return fullbright;
	}

	public OverlaysModule overlays() {
		return overlays;
	}

	public ParticlesModule particles() {
		return particles;
	}

	public ScoreboardModule scoreboard() {
		return scoreboard;
	}

	public StreamerModule streamer() {
		return streamer;
	}

	public OldAnimationsModule oldAnimations() {
		return oldAnimations;
	}

	/** The server's time update arrived (once per 20 server ticks); only its arrival time is used. */
	public void onTimeUpdate() {
		tps.onTimeUpdate(System.nanoTime());
	}

	/** The stopwatch key was pressed. */
	public void onStopwatchKey() {
		stopwatch.onKey(System.nanoTime());
	}

	public WaypointsWidget waypoints() {
		return waypoints;
	}

	/** Saves the player's position as a waypoint (key or button) and says so on screen. */
	public WaypointsWidget.Waypoint addWaypoint() {
		if (!waypoints.isActive() || !game.inWorld()) {
			return null;
		}
		Lang l = lang();
		WaypointsWidget.Waypoint w = waypoints.add(game, l.t("waypoint.point", waypoints.here(game).size() + 1));
		notices.show(w == null ? l.t("waypoints.full") : l.t("waypoints.added", w.name), System.nanoTime());
		if (w != null) {
			saveConfig();
		}
		return w;
	}

	/** Text as the game should draw it (streamer mode hides the player's own name). */
	public String filterText(String text) {
		if (!streamer.isActive()) {
			return text;
		}
		streamer.setAlias(lang.t("streamer.alias"));
		return streamer.filter(text, game.playerName());
	}

	public GameSession session() {
		return session;
	}

	public ChatModule chat() {
		return chat;
	}

	public TabPingModule tabPing() {
		return tabPing;
	}

	/** Opens the list of recent chat messages to copy from. */
	public void openChatCopy() {
		host.open(new ChatCopyScreen(this));
	}

	public HudProfiles profiles() {
		return profiles;
	}

	/** Shows another HUD layout profile, keeping the current one stored under its own name. */
	public void switchProfile(String slot) {
		profiles.switchTo(slot, modules.widgets());
		saveConfig();
	}

	public ServerPolicyModule policy() {
		return policy;
	}

	/** Normalized host of the current server, or null in singleplayer / outside a world. */
	public String currentHost() {
		return policyHost;
	}

	public void setEditorOpen(boolean editorOpen) {
		this.editorOpen = editorOpen;
	}

	public HudContext hudContext(boolean editing) {
		return new HudContext(game, clicks, lang(), System.nanoTime(), editing, session);
	}

	public void openMenu() {
		host.open(new MenuScreen(this));
	}

	/** Draws all enabled widgets. The adapter skips this when the HUD is hidden (F1) or the debug screen is open. */
	public void renderHud(Canvas canvas) {
		if (editorOpen || !game.inWorld()) {
			return;
		}
		HudContext ctx = hudContext(false);
		try {
			lowHealth.render(canvas, ctx);
		} catch (RuntimeException e) {
			lowHealth.setEnabled(false);
			LOG.log(Level.WARNING, "Disabled the low health warning after an error", e);
		}
		notices.render(canvas, ctx.nowNanos);
		try {
			screenshots.render(canvas, ctx.nowNanos, ctx.lang.t("screenshot.saved"), ctx.lang.t("screenshot.copied"));
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "Screenshot preview failed", e);
		}
		Map<HudWidget, int[]> layout;
		try {
			layout = HudLayout.compute(modules.widgets(), canvas, ctx, canvas.width(), canvas.height());
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "HUD layout failed", e);
			return;
		}
		for (HudWidget widget : modules.widgets()) {
			int[] b = layout.get(widget);
			if (b == null) {
				continue;
			}
			try {
				widget.renderAt(canvas, ctx, b[0], b[1]);
			} catch (RuntimeException e) {
				// A broken widget must never take the whole HUD (or the game) down.
				widget.setEnabled(false);
				LOG.log(Level.WARNING, "Disabled HUD widget '" + widget.id() + "' after an error", e);
			}
		}
	}

	/**
	 * Mouse button pressed, using core's button numbering ({@link ClickTracker#LEFT} = 0,
	 * {@link ClickTracker#RIGHT} = 1, middle = 2). Adapters translate their version's numbering.
	 * Clicks are only counted while playing, not in menus.
	 */
	public void onMousePress(int button, boolean screenOpen) {
		if (!screenOpen) {
			clicks.record(button, System.nanoTime());
		}
	}

	/** Called by the adapter once per client tick (20 per second), also on the title screen. */
	public void onTick() {
		HudContext ctx = hudContext(false);
		try {
			session.tick(game, ctx.nowNanos);
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "Session tracking failed", e);
		}
		applyServerPolicy(ctx);
		try {
			screenshots.poll(ctx.nowNanos);
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "Screenshot check failed", e);
		}
		for (Module module : modules.all()) {
			try {
				module.tick(ctx);
			} catch (RuntimeException e) {
				module.setEnabled(false);
				LOG.log(Level.WARNING, "Disabled module '" + module.id() + "' after an error", e);
			}
		}
	}

	/** Suspends the modules the server rules ask for; the player's own choices are left untouched. */
	private void applyServerPolicy(HudContext ctx) {
		String host = game.inWorld() ? ServerRule.normalizeHost(game.serverAddress()) : null;
		Set<String> ids = policy.disabledOn(host);
		policyHost = host;
		if (ids.equals(suspendedIds)) {
			return;
		}
		List<String> newlyOff = new ArrayList<String>();
		for (Module module : modules.all()) {
			boolean suspend = ids.contains(module.id());
			if (suspend && !module.isSuspended() && module.isEnabled()) {
				newlyOff.add(ctx.lang.t(module.nameKey()));
			}
			module.setSuspended(suspend);
		}
		suspendedIds = ids;
		if (!newlyOff.isEmpty()) {
			List<ServerRule> rules = policy.rulesFor(host);
			String ruleName = rules.isEmpty() ? host : rules.get(0).name;
			String origin = !rules.isEmpty() && rules.get(0).builtIn ? ctx.lang.t("policy.origin.builtin") : ctx.lang.t("policy.origin.user");
			notices.show(ctx.lang.t("policy.notice", ruleName, origin, join(newlyOff)), ctx.nowNanos);
		}
	}

	private static String join(List<String> parts) {
		StringBuilder out = new StringBuilder();
		for (String part : parts) {
			if (out.length() > 0) {
				out.append(", ");
			}
			out.append(part);
		}
		return out.toString();
	}

	/**
	 * The player attacked an entity. {@code entity} is the version's own entity object; {@code distance} is
	 * measured from the eyes to the nearest point of its hitbox. Only observed, never changed.
	 */
	public void onAttack(Object entity, double distance) {
		session.onAttack(entity, distance, game.entityHurtTime(entity));
	}

	public void onBlockPlaced() {
		session.onBlockPlaced();
	}

	public void onBlockBroken() {
		session.onBlockBroken();
	}

	/** The game played the totem animation for the player. */
	public void onTotemUsed() {
		session.onTotemUsed();
		warnings.onTotemUsed();
	}

	/**
	 * Draws the custom crosshair centered on (cx, cy) in place of the vanilla image. Returns false when the
	 * vanilla crosshair should be drawn instead.
	 */
	public boolean renderCrosshair(Canvas canvas, int cx, int cy) {
		if (!crosshair.isActive()) {
			return false;
		}
		try {
			long now = System.nanoTime();
			crosshair.render(canvas, cx, cy, crosshair.currentColor(session.combat.sinceHitNanos(now)));
			return true;
		} catch (RuntimeException e) {
			crosshair.setEnabled(false);
			LOG.log(Level.WARNING, "Disabled the custom crosshair after an error", e);
			return false;
		}
	}

	/** Whether the vanilla status effect icons should be hidden (the effects widget replaces them). */
	public boolean hideVanillaEffects() {
		return effects.hidesVanilla() && game.inWorld();
	}

	/** Block outline color and width multiplier, or null to keep the vanilla outline. */
	public BlockOutlineModule blockOutline() {
		return outline.isActive() ? outline : null;
	}

	/** Returns true when the scroll was consumed (e.g. to change zoom) and must not reach the game. */
	public boolean onScroll(double amount) {
		return zoom.onScroll(amount);
	}

	/** Multiplier for the game's field of view this frame (1 = unchanged). */
	public float fovMultiplier(boolean zoomKeyDown) {
		zoom.setHeld(zoomKeyDown);
		return zoom.fovMultiplier(System.nanoTime());
	}

	public void saveConfig() {
		try {
			config.save(modules, profiles);
		} catch (Exception e) {
			LOG.log(Level.WARNING, "Could not save " + config.file(), e);
		}
	}
}
