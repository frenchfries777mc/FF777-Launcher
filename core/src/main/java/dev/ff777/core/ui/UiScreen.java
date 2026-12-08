package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.render.Canvas;

/**
 * A version-independent screen. Each version wraps it in its own Screen class that forwards
 * rendering and mouse input. Escape closes the screen and calls {@link #onClose()}.
 */
public abstract class UiScreen {
	protected final FF777Core core;
	protected int width;
	protected int height;

	protected UiScreen(FF777Core core) {
		this.core = core;
	}

	public final void init(int width, int height) {
		this.width = width;
		this.height = height;
		layout();
	}

	protected void layout() {
	}

	public abstract void render(Canvas canvas, int mouseX, int mouseY, float partialTick);

	public boolean mouseClicked(double x, double y, int button) {
		return false;
	}

	public boolean mouseReleased(double x, double y, int button) {
		return false;
	}

	public boolean mouseDragged(double x, double y, int button) {
		return false;
	}

	public boolean mouseScrolled(double x, double y, double amount) {
		return false;
	}

	/** Keys a screen can react to; each version translates its own key codes into these. */
	public static final int KEY_LEFT = 1;
	public static final int KEY_RIGHT = 2;
	public static final int KEY_UP = 3;
	public static final int KEY_DOWN = 4;
	public static final int KEY_Z = 5;
	public static final int KEY_DELETE = 6;

	/** A key was pressed (not Escape, which closes the screen). Returns true when handled. */
	public boolean keyPressed(int key, boolean shift, boolean ctrl) {
		return false;
	}

	public void onClose() {
	}

	/** Whether the version should draw its usual blurred/dimmed world background behind this screen. */
	public boolean blurBackground() {
		return true;
	}
}
