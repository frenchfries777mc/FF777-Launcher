package dev.ff777.client.platform;

import dev.ff777.core.ui.UiScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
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
