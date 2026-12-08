package dev.ff777.client.platform;

import dev.ff777.core.ui.Keys;
import dev.ff777.core.ui.UiScreen;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Mouse;

/**
 * Hosts a version-independent {@link UiScreen} inside Minecraft's screen system.
 * LWJGL 2 mouse buttons already match core's numbering (left = 0, right = 1, middle = 2).
 */
public final class CoreScreen extends Screen {
	private final UiScreen ui;
	private boolean closed;
	private int lastMouseX;
	private int lastMouseY;

	public CoreScreen(UiScreen ui) {
		this.ui = ui;
	}

	@Override
	public void init() {
		ui.init(width, height);
	}

	@Override
	public void render(int mouseX, int mouseY, float tickDelta) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		// 1.8.9 has no menu blur; screens that want a backdrop get the vanilla dimmed one.
		if (ui.blurBackground()) {
			renderBackground();
		}
		ui.render(new McCanvas(textRenderer), mouseX, mouseY, tickDelta);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (!ui.mouseClicked(mouseX, mouseY, button)) {
			super.mouseClicked(mouseX, mouseY, button);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int button) {
		if (!ui.mouseReleased(mouseX, mouseY, button)) {
			super.mouseReleased(mouseX, mouseY, button);
		}
	}

	@Override
	protected void mouseDragged(int mouseX, int mouseY, int button, long heldMillis) {
		ui.mouseDragged(mouseX, mouseY, button);
	}

	@Override
	public void handleMouse() {
		super.handleMouse();
		// Screens read the wheel themselves in 1.8.9; one notch is 120.
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) {
			ui.mouseScrolled(lastMouseX, lastMouseY, Math.signum(wheel));
		}
	}

	@Override
	protected void keyPressed(char character, int code) {
		int key = Keys.fromLwjgl2(code);
		if (key != 0 && ui.keyPressed(key, hasShiftDown(), hasControlDown())) {
			return;
		}
		super.keyPressed(character, code);
	}

	@Override
	public void removed() {
		// Called whenever this screen is replaced or closed (Escape, another screen, disconnect).
		if (!closed) {
			closed = true;
			ui.onClose();
		}
		super.removed();
	}

	@Override
	public boolean shouldPauseGame() {
		return false;
	}
}
