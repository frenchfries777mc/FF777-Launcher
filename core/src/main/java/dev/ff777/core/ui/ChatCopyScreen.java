package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.ChatModule;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;

/** Recent chat messages; click one to copy it to the clipboard. Opened from the button on the chat screen. */
public final class ChatCopyScreen extends UiScreen {
	private static final int HEADER = 30;
	private static final int FOOTER = 30;
	private static final int ROW = 12;
	private static final long FLASH_NANOS = 1_200_000_000L;

	private final List<UiButton> buttons = new ArrayList<UiButton>();
	private List<ChatModule.Entry> entries = new ArrayList<ChatModule.Entry>();
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	/** Lines scrolled up from the bottom (newest) end. */
	private int scroll;
	private int copiedIndex = -1;
	private long copiedAt;

	public ChatCopyScreen(FF777Core core) {
		super(core);
	}

	private String line(ChatModule.Entry e) {
		return e.time + " " + e.text + (e.count > 1 ? ChatModule.countSuffix(e.count) : "");
	}

	@Override
	protected void layout() {
		entries = core.chat().recent();
		panelW = Math.min(520, width - 20);
		panelH = Math.min(320, height - 20);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		buttons.clear();
		int by = panelY + panelH - FOOTER + 6;
		buttons.add(new UiButton(core.lang().t("chatcopy.all"), UiButton.Style.GHOST, new Runnable() {
			@Override
			public void run() {
				StringBuilder all = new StringBuilder();
				for (ChatModule.Entry e : entries) {
					all.append(line(e)).append('\n');
				}
				core.game().setClipboard(all.toString());
				copiedIndex = -2;
				copiedAt = System.nanoTime();
			}
		}).bounds(panelX + 10, by, 100, 18));
		buttons.add(new UiButton(core.lang().t("chatcopy.close"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.host().close();
			}
		}).bounds(panelX + panelW - 10 - 90, by, 90, 18));
	}

	private int visibleRows() {
		return Math.max(1, (panelH - HEADER - FOOTER) / ROW);
	}

	private int maxScroll() {
		return Math.max(0, entries.size() - visibleRows());
	}

	/** Index of the entry drawn in visible row {@code row} (0 = top), or -1. */
	private int entryAtRow(int row) {
		int rows = visibleRows();
		int first = Math.max(0, entries.size() - rows - scroll);
		int index = first + row;
		return row >= 0 && row < rows && index < entries.size() - scroll && index >= 0 ? index : -1;
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		canvas.rect(panelX, panelY, panelW, panelH, Theme.WHITE);
		canvas.outline(panelX, panelY, panelW, panelH, Theme.LINE);
		canvas.rect(panelX, panelY, panelW, 2, Theme.GOLD_500);
		canvas.text(core.lang().t("chatcopy.title"), panelX + 10, panelY + 10, Theme.INK, false);
		long now = System.nanoTime();
		if (entries.isEmpty()) {
			canvas.centeredText(core.lang().t("chatcopy.empty"), panelX + panelW / 2, panelY + panelH / 2 - 4, Theme.INK_MUTED, false);
		}
		int top = panelY + HEADER;
		for (int row = 0; row < visibleRows(); row++) {
			int index = entryAtRow(row);
			if (index < 0) {
				continue;
			}
			int ry = top + row * ROW;
			boolean hover = mx >= panelX + 4 && mx < panelX + panelW - 4 && my >= ry && my < ry + ROW;
			boolean flash = index == copiedIndex && now - copiedAt < FLASH_NANOS;
			if (flash) {
				canvas.rect(panelX + 4, ry, panelW - 8, ROW, Theme.withAlpha(Theme.GOLD_300, 0x88));
			} else if (hover) {
				canvas.rect(panelX + 4, ry, panelW - 8, ROW, Theme.WHITE_1);
			}
			ChatModule.Entry e = entries.get(index);
			String text = flash ? core.lang().t("chatcopy.copied") : line(e);
			canvas.text(canvas.fit(text, panelW - 20), panelX + 10, ry + 2, flash ? Theme.INK : Theme.INK, false);
		}
		if (copiedIndex == -2 && now - copiedAt < FLASH_NANOS) {
			canvas.text(core.lang().t("chatcopy.copiedAll"), panelX + 120, panelY + panelH - FOOTER + 11, Theme.BLUE_700, false);
		}
		for (UiButton b : buttons) {
			b.render(canvas, mx, my);
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		for (UiButton b : buttons) {
			if (button == 0 && b.click(mx, my)) {
				return true;
			}
		}
		if (button == 0 && mx >= panelX + 4 && mx < panelX + panelW - 4 && my >= panelY + HEADER) {
			int index = entryAtRow((int) Math.floor((my - panelY - HEADER) / ROW));
			if (index >= 0) {
				core.game().setClipboard(entries.get(index).text);
				copiedIndex = index;
				copiedAt = System.nanoTime();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll + (amount > 0 ? 3 : -3)));
		return true;
	}
}
