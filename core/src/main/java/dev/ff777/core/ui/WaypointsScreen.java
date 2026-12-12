package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.StreamerModule;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import dev.ff777.core.widget.Fmt;
import dev.ff777.core.widget.WaypointsWidget;
import dev.ff777.core.widget.WaypointsWidget.Waypoint;
import java.util.ArrayList;
import java.util.List;

/** The waypoints of the current server or world: add the current position, rename by clicking, delete. */
public final class WaypointsScreen extends UiScreen {
	private static final int HEADER = 30;
	private static final int FOOTER = 30;
	private static final int ROW = 16;
	private static final int DELETE_W = 40;

	private final WaypointsWidget waypoints;
	private final UiScreen parent;
	private final List<UiButton> buttons = new ArrayList<UiButton>();
	private List<Waypoint> list = new ArrayList<Waypoint>();
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int scroll;

	public WaypointsScreen(FF777Core core, WaypointsWidget waypoints, UiScreen parent) {
		super(core);
		this.waypoints = waypoints;
		this.parent = parent;
	}

	@Override
	protected void layout() {
		list = waypoints.here(core.game());
		panelW = Math.min(420, width - 20);
		panelH = Math.min(280, height - 20);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		buttons.clear();
		int by = panelY + panelH - FOOTER + 6;
		buttons.add(new UiButton(core.lang().t("waypoints.addHere"), UiButton.Style.ACCENT, new Runnable() {
			@Override
			public void run() {
				core.addWaypoint();
				list = waypoints.here(core.game());
				scroll = maxScroll();
			}
		}).bounds(panelX + 10, by, 120, 18));
		buttons.add(new UiButton(core.lang().t("settings.back"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.saveConfig();
				if (parent != null) {
					core.host().open(parent);
				} else {
					core.host().close();
				}
			}
		}).bounds(panelX + panelW - 10 - 90, by, 90, 18));
		scroll = Math.max(0, Math.min(maxScroll(), scroll));
	}

	private int visibleRows() {
		return Math.max(1, (panelH - HEADER - FOOTER) / ROW);
	}

	private int maxScroll() {
		return Math.max(0, list.size() - visibleRows());
	}

	/** The next name when a waypoint's name is clicked: through the preset names, then back to "Point N". */
	static String nextName(FF777Core core, String current, int number) {
		for (int i = 0; i < WaypointsWidget.PRESET_NAMES; i++) {
			if (core.lang().t("waypoint.preset." + i).equals(current)) {
				return i + 1 < WaypointsWidget.PRESET_NAMES ? core.lang().t("waypoint.preset." + (i + 1)) : core.lang().t("waypoint.point", number);
			}
		}
		return core.lang().t("waypoint.preset.0");
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		canvas.rect(panelX, panelY, panelW, panelH, Theme.WHITE);
		canvas.outline(panelX, panelY, panelW, panelH, Theme.LINE);
		canvas.rect(panelX, panelY, panelW, 2, Theme.GOLD_500);
		canvas.text(core.lang().t("module.waypoints.name"), panelX + 10, panelY + 10, Theme.INK, false);
		String hint = core.lang().t("waypoints.hint");
		canvas.text(canvas.fit(hint, panelW - 150), panelX + panelW - 10 - Math.min(canvas.textWidth(hint), panelW - 150), panelY + 10, Theme.INK_MUTED, false);
		if (list.isEmpty()) {
			canvas.centeredText(core.lang().t("waypoints.empty"), panelX + panelW / 2, panelY + panelH / 2 - 4, Theme.INK_MUTED, false);
		}
		boolean hideCoords = StreamerModule.coordsHidden();
		double px = core.game().x();
		double pz = core.game().z();
		int top = panelY + HEADER;
		for (int row = 0; row < visibleRows(); row++) {
			int index = scroll + row;
			if (index >= list.size()) {
				break;
			}
			Waypoint w = list.get(index);
			int ry = top + row * ROW;
			boolean hover = mx >= panelX + 4 && mx < panelX + panelW - 4 && my >= ry && my < ry + ROW;
			if (hover) {
				canvas.rect(panelX + 4, ry, panelW - 8, ROW, Theme.WHITE_1);
			}
			boolean here = WaypointsWidget.sameDimension(w, core.game());
			int ty = ry + (ROW - canvas.lineHeight()) / 2 + 1;
			canvas.text(canvas.fit(w.name, 110), panelX + 10, ty, Theme.BLUE_700, false);
			String coords = hideCoords ? StreamerModule.HIDDEN : w.x + " " + w.y + " " + w.z;
			canvas.text(coords, panelX + 130, ty, here ? Theme.INK : Theme.INK_MUTED, false);
			String far = here ? Fmt.distance(w.distance(px, pz)) : core.lang().t("hud.death.otherDimension");
			int deleteX = panelX + panelW - 10 - DELETE_W;
			canvas.text(far, deleteX - 8 - canvas.textWidth(far), ty, Theme.INK_MUTED, false);
			boolean overDelete = hover && mx >= deleteX;
			canvas.rect(deleteX, ry + 2, DELETE_W, ROW - 4, overDelete ? Theme.DANGER : Theme.WHITE);
			canvas.outline(deleteX, ry + 2, DELETE_W, ROW - 4, overDelete ? Theme.DANGER : Theme.LINE);
			canvas.centeredText(core.lang().t("waypoints.delete"), deleteX + DELETE_W / 2, ty, overDelete ? Theme.WHITE : Theme.INK, false);
		}
		canvas.rect(panelX, panelY + panelH - FOOTER, panelW, 1, Theme.LINE);
		for (UiButton b : buttons) {
			b.render(canvas, mx, my);
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0) {
			return false;
		}
		for (UiButton b : buttons) {
			if (b.click(mx, my)) {
				return true;
			}
		}
		int top = panelY + HEADER;
		if (mx >= panelX + 4 && mx < panelX + panelW - 4 && my >= top && my < top + visibleRows() * ROW) {
			int index = scroll + (int) ((my - top) / ROW);
			if (index >= 0 && index < list.size()) {
				Waypoint w = list.get(index);
				if (mx >= panelX + panelW - 10 - DELETE_W) {
					waypoints.remove(w);
					list = waypoints.here(core.game());
					scroll = Math.max(0, Math.min(maxScroll(), scroll));
				} else if (mx < panelX + 126) {
					w.name = nextName(core, w.name, index + 1);
				}
				core.saveConfig();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll + (amount > 0 ? -2 : 2)));
		return true;
	}

	@Override
	public void onClose() {
		core.saveConfig();
	}
}
