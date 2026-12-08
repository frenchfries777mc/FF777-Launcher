package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.IntSetting;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Chat helpers: a time in front of each message, repeated messages folded into one line with a count, a longer
 * history, and a list of recent messages to copy from. Only changes how received chat is shown; nothing is sent.
 */
public final class ChatModule extends Module {
	public static final int VANILLA_HISTORY = 100;
	private static final int RECENT = 300;

	private final BoolSetting timestamps = setting(new BoolSetting("timestamps", true));
	private final BoolSetting clock24 = setting(new BoolSetting("clock24", true));
	private final BoolSetting stack = setting(new BoolSetting("stack", true));
	private final IntSetting history = setting(new IntSetting("history", 500, 100, 2000).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return String.valueOf(value);
		}
	}));

	private final List<Entry> recent = new ArrayList<Entry>();
	private String last;
	private int lastCount;

	/** One received message as shown, for the copy list. */
	public static final class Entry {
		public final String time;
		public final String text;
		public final int count;

		Entry(String time, String text, int count) {
			this.time = time;
			this.text = text;
			this.count = count;
		}
	}

	public ChatModule() {
		super("chat", Category.UTILITY, true);
		clock24.visibleWhen(new dev.ff777.core.module.setting.Setting.Visibility() {
			@Override
			public boolean visible() {
				return timestamps.on();
			}
		});
	}

	public boolean timestamps() {
		return isActive() && timestamps.on();
	}

	/** "[14:05] " (or "[2:05 PM] ") for {@code millis}. */
	public String timestamp(long millis) {
		String pattern = clock24.on() ? "HH:mm" : "h:mm a";
		return "[" + new SimpleDateFormat(pattern, Locale.ROOT).format(new Date(millis)) + "] ";
	}

	/** Lines kept in the chat history (vanilla keeps 100). */
	public int historyLimit() {
		return isActive() ? history.value() : VANILLA_HISTORY;
	}

	/**
	 * A message arrived. Returns how many times in a row it has now been received: 1 for a new message, 2 or more
	 * when it repeats the previous one, in which case the adapter removes the previous line and shows the count.
	 * Messages are compared as plain text.
	 */
	public synchronized int onMessage(String plain, long millis) {
		String text = plain == null ? "" : plain;
		int count = 1;
		if (isActive() && stack.on() && text.equals(last) && !text.trim().isEmpty()) {
			count = lastCount + 1;
			if (!recent.isEmpty()) {
				recent.remove(recent.size() - 1);
			}
		}
		last = text;
		lastCount = count;
		recent.add(new Entry(timestamp(millis).trim(), text, count));
		while (recent.size() > RECENT) {
			recent.remove(0);
		}
		return count;
	}

	/** Forgets the previous message (chat cleared, world left), so the next one never folds into an old line. */
	public synchronized void onChatCleared() {
		last = null;
		lastCount = 0;
	}

	/** Recent messages, oldest first. */
	public synchronized List<Entry> recent() {
		return Collections.unmodifiableList(new ArrayList<Entry>(recent));
	}

	/** " (x3)" for a repeated message. */
	public static String countSuffix(int count) {
		return " (x" + count + ")";
	}
}
