package dev.ff777.core;

import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Short messages from FF777 itself (e.g. a server rule was applied), shown near the top of the screen. */
public final class Notices {
	private static final long SHOW_NANOS = 6_000_000_000L;
	private static final long FADE_NANOS = 500_000_000L;
	private static final int MAX = 3;

	private static final class Notice {
		final String text;
		final long until;

		Notice(String text, long until) {
			this.text = text;
			this.until = until;
		}
	}

	private final List<Notice> notices = new ArrayList<Notice>();

	public synchronized void show(String text, long nowNanos) {
		notices.add(new Notice(text, nowNanos + SHOW_NANOS));
		while (notices.size() > MAX) {
			notices.remove(0);
		}
	}

	public synchronized void render(Canvas canvas, long nowNanos) {
		int y = Math.max(24, canvas.height() / 6);
		for (Iterator<Notice> it = notices.iterator(); it.hasNext();) {
			Notice notice = it.next();
			long left = notice.until - nowNanos;
			if (left <= 0) {
				it.remove();
				continue;
			}
			float alpha = Math.min(1f, left / (float) FADE_NANOS);
			String text = canvas.fit(notice.text, canvas.width() - 40);
			int w = canvas.textWidth(text) + 16;
			int x = (canvas.width() - w) / 2;
			int h = canvas.lineHeight() + 8;
			canvas.rect(x, y, w, h, Theme.withAlpha(Theme.BLUE_900, Math.round(0xCC * alpha)));
			canvas.rect(x, y, 2, h, Theme.withAlpha(Theme.GOLD_500, Math.round(0xFF * alpha)));
			canvas.text(text, x + 9, y + 5, Theme.withAlpha(Theme.WHITE, Math.max(0x10, Math.round(0xFF * alpha))), false);
			y += h + 2;
		}
	}
}
