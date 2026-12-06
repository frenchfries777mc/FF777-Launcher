package dev.ff777.core;

import dev.ff777.core.config.ConfigStore;
import dev.ff777.core.game.GameView;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.module.ModuleManager;
import dev.ff777.core.module.ZoomModule;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.ui.MenuScreen;
import dev.ff777.core.ui.ScreenHost;
import dev.ff777.core.widget.ArmorWidget;
import dev.ff777.core.widget.CoordinatesWidget;
import dev.ff777.core.widget.CpsWidget;
import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.HudWidget;
import dev.ff777.core.widget.KeystrokesWidget;
import dev.ff777.core.widget.PingWidget;
import java.io.File;
import java.util.Map;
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
	private final ZoomModule zoom;
	private boolean editorOpen;

	private FF777Core(String version, GameView game, ScreenHost host, File configFile) {
		this.version = version;
		this.game = game;
		this.host = host;
		this.config = new ConfigStore(configFile);

		modules.register(new FpsWidget());
		modules.register(new PingWidget());
		modules.register(new CpsWidget());
		modules.register(new CoordinatesWidget());
		modules.register(new KeystrokesWidget());
		modules.register(new ArmorWidget());
		zoom = modules.register(new ZoomModule());

		String warning = config.load(modules);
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

	public void setEditorOpen(boolean editorOpen) {
		this.editorOpen = editorOpen;
	}

	public HudContext hudContext(boolean editing) {
		return new HudContext(game, clicks, lang(), System.nanoTime(), editing);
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
				widget.render(canvas, ctx, b[0], b[1]);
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
			config.save(modules);
		} catch (Exception e) {
			LOG.log(Level.WARNING, "Could not save " + config.file(), e);
		}
	}
}
