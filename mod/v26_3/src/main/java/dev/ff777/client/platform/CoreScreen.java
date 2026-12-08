package dev.ff777.client.platform;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ff777.core.ui.UiScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Hosts a version-independent {@link UiScreen} inside Minecraft's screen system. */
public final class CoreScreen extends Screen {
	private final UiScreen ui;
	private boolean closed;

	public CoreScreen(UiScreen ui) {
		super(Component.literal("FF777 Client"));
		this.ui = ui;
	}

	@Override
	protected void init() {
		ui.init(width, height);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		ui.render(new McCanvas(graphics, font), mouseX, mouseY, partialTick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if (ui.blurBackground()) {
			super.extractBackground(graphics, mouseX, mouseY, partialTick);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return ui.mouseClicked(event.x(), event.y(), Buttons.toCore(event.button())) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return ui.mouseReleased(event.x(), event.y(), Buttons.toCore(event.button())) || super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return ui.mouseDragged(event.x(), event.y(), Buttons.toCore(event.button())) || super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		return ui.mouseScrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = toCoreKey(event.key());
		if (key != 0 && ui.keyPressed(key, event.hasShiftDown(), event.hasControlDown())) {
			return true;
		}
		return super.keyPressed(event);
	}

	/** 26.x uses SDL key codes, not GLFW ones. */
	private static int toCoreKey(int key) {
		switch (key) {
		case InputConstants.KEY_LEFT:
			return UiScreen.KEY_LEFT;
		case InputConstants.KEY_RIGHT:
			return UiScreen.KEY_RIGHT;
		case InputConstants.KEY_UP:
			return UiScreen.KEY_UP;
		case InputConstants.KEY_DOWN:
			return UiScreen.KEY_DOWN;
		case InputConstants.KEY_Z:
			return UiScreen.KEY_Z;
		case InputConstants.KEY_DELETE:
		case InputConstants.KEY_BACKSPACE:
			return UiScreen.KEY_DELETE;
		default:
			return 0;
		}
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
