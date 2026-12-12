package dev.ff777.core.widget;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.core.FF777Core;
import dev.ff777.core.game.GameView;
import dev.ff777.core.module.HasScreen;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.policy.ServerRule;
import dev.ff777.core.ui.UiScreen;
import dev.ff777.core.ui.WaypointsScreen;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Places the player saved, listed with distance and direction from where they stand.
 * <p>A waypoint is a note of the player's own coordinates at the moment they pressed the key. Nothing about
 * other players or entities is shown, and nothing is drawn in the world. Waypoints belong to the server (or
 * singleplayer world) they were saved on.
 */
public final class WaypointsWidget extends RowsWidget implements HasScreen {
	public static final int LIMIT = 300;
	public static final int PRESET_NAMES = 6;

	public static final class Waypoint {
		public String name;
		public final int x;
		public final int y;
		public final int z;
		/** Dimension id, or null when the version does not tell. */
		public final String dimension;
		public final String scope;

		public Waypoint(String name, int x, int y, int z, String dimension, String scope) {
			this.name = name;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dimension = dimension;
			this.scope = scope;
		}

		public double distance(double px, double pz) {
			double dx = x + 0.5 - px;
			double dz = z + 0.5 - pz;
			return Math.sqrt(dx * dx + dz * dz);
		}
	}

	private final IntSetting maxShown = setting(new IntSetting("maxShown", 5, 1, 10));
	private final List<Waypoint> all = new ArrayList<Waypoint>();

	public WaypointsWidget() {
		super("waypoints", false, Anchor.TOP_LEFT);
	}

	/** Which server or world the player is on: waypoints saved elsewhere are not listed. */
	public static String scope(GameView game) {
		String host = ServerRule.normalizeHost(game.serverAddress());
		if (host != null && !host.isEmpty()) {
			return "mp:" + host;
		}
		String world = game.worldName();
		return "sp:" + (world == null ? "" : world);
	}

	/** Waypoints of the current server or world, in the order they were saved. */
	public List<Waypoint> here(GameView game) {
		String scope = scope(game);
		List<Waypoint> out = new ArrayList<Waypoint>();
		for (Waypoint w : all) {
			if (w.scope.equals(scope)) {
				out.add(w);
			}
		}
		return out;
	}

	public static boolean sameDimension(Waypoint w, GameView game) {
		String d = game.dimension();
		return w.dimension == null || d == null || w.dimension.equals(d);
	}

	/** Saves where the player stands. Returns null when the list is full or there is no world. */
	public Waypoint add(GameView game, String name) {
		if (!game.inWorld() || all.size() >= LIMIT) {
			return null;
		}
		Waypoint w = new Waypoint(name, (int) Math.floor(game.x()), (int) Math.floor(game.y()), (int) Math.floor(game.z()), game.dimension(), scope(game));
		all.add(w);
		return w;
	}

	public void remove(Waypoint waypoint) {
		all.remove(waypoint);
	}

	public int total() {
		return all.size();
	}

	@Override
	protected void rows(final HudContext ctx, List<String[]> out) {
		if (ctx.sample()) {
			out.add(row(ctx.lang.t("waypoint.preset.0"), "128 m \u00B7 " + ctx.lang.t("hud.compass.ne")));
			return;
		}
		List<Waypoint> list = new ArrayList<Waypoint>();
		for (Waypoint w : here(ctx.game)) {
			if (sameDimension(w, ctx.game)) {
				list.add(w);
			}
		}
		if (list.isEmpty()) {
			if (ctx.editing) {
				out.add(row(ctx.lang.t("module.waypoints.name"), ctx.lang.t("hud.waypoints.none")));
			}
			return;
		}
		final double px = ctx.game.x();
		final double pz = ctx.game.z();
		Collections.sort(list, new Comparator<Waypoint>() {
			@Override
			public int compare(Waypoint a, Waypoint b) {
				return Double.compare(a.distance(px, pz), b.distance(px, pz));
			}
		});
		for (int i = 0; i < list.size() && i < maxShown.value(); i++) {
			Waypoint w = list.get(i);
			double[] pos = {w.x + 0.5, w.y, w.z + 0.5};
			out.add(row(w.name, Fmt.distance(w.distance(px, pz)) + " \u00B7 " + ctx.lang.t("hud.compass." + DeathPointWidget.direction(pos, px, pz))));
		}
	}

	@Override
	public String screenButtonKey() {
		return "waypoints.manage";
	}

	@Override
	public UiScreen createScreen(FF777Core core, UiScreen parent) {
		return new WaypointsScreen(core, this, parent);
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		JsonArray points = new JsonArray();
		for (Waypoint w : all) {
			JsonObject o = new JsonObject();
			o.addProperty("n", w.name);
			o.addProperty("x", w.x);
			o.addProperty("y", w.y);
			o.addProperty("z", w.z);
			if (w.dimension != null) {
				o.addProperty("d", w.dimension);
			}
			o.addProperty("s", w.scope);
			points.add(o);
		}
		json.add("points", points);
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		all.clear();
		JsonElement points = json.get("points");
		if (points == null || !points.isJsonArray()) {
			return;
		}
		for (JsonElement e : points.getAsJsonArray()) {
			if (all.size() >= LIMIT) {
				break;
			}
			try {
				JsonObject o = e.getAsJsonObject();
				String name = o.get("n").getAsString();
				if (name.length() > 40) {
					name = name.substring(0, 40);
				}
				all.add(new Waypoint(name, o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(),
					o.has("d") ? o.get("d").getAsString() : null, o.get("s").getAsString()));
			} catch (RuntimeException ignored) {
				// Skip a damaged entry, keep the rest.
			}
		}
	}
}
