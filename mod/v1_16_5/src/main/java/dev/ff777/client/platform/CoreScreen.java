package dev.ff777.client.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.core.ui.Keys;
import dev.ff777.core.ui.UiScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;

/**
 * Hosts a version-independent {@link UiScreen} inside Minecraft's screen system.
 * GLFW mouse buttons already match core's numbering (left = 0, right = 1, middle = 2).
 */
public final class CoreScreen extends Screen {
	private final UiScreen ui;
	private boolean closed;

	public CoreScreen(UiScreen ui) {
		super(new TextComponent("FF777 Client"));
		this.ui = ui;
	}

	@Override
	protected void init() {
		ui.init(width, height);
	}

	@Override
	public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
		// 1.16.5 has no menu blur; screens that want a backdrop get the vanilla dimmed one.
		if (ui.blurBackground()) {
			renderBackground(pose);
		}
		ui.render(new McCanvas(pose, font), mouseX, mouseY, partialTick);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return ui.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		return ui.mouseReleased(mouseX, mouseY, button) || super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
		return ui.mouseDragged(mouseX, mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		return ui.mouseScrolled(mouseX, mouseY, amount) || super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		int key = Keys.fromGlfw(keyCode);
		// GLFW modifier bits: shift = 1, control = 2, super (Command on macOS) = 8.
		if (key != 0 && ui.keyPressed(key, (modifiers & 1) != 0, (modifiers & 10) != 0)) {
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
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
	public boolean isPauseScreen() {
		return false;
	}
}
