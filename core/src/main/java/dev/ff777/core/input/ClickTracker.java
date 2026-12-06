package dev.ff777.core.input;

import java.util.ArrayDeque;
import java.util.Deque;

/** Counts mouse clicks in a sliding one-second window (CPS). Thread-confined to the render thread. */
public final class ClickTracker {
	public static final int LEFT = 0;
	public static final int RIGHT = 1;
	private static final long WINDOW_NANOS = 1_000_000_000L;

	private final Deque<Long> left = new ArrayDeque<Long>();
	private final Deque<Long> right = new ArrayDeque<Long>();

	public void record(int button, long nowNanos) {
		Deque<Long> clicks = queue(button);
		if (clicks != null) {
			clicks.addLast(nowNanos);
			prune(clicks, nowNanos);
		}
	}

	public int cps(int button, long nowNanos) {
		Deque<Long> clicks = queue(button);
		if (clicks == null) {
			return 0;
		}
		prune(clicks, nowNanos);
		return clicks.size();
	}

	private Deque<Long> queue(int button) {
		if (button == LEFT) {
			return left;
		}
		if (button == RIGHT) {
			return right;
		}
		return null;
	}

	private static void prune(Deque<Long> clicks, long nowNanos) {
		while (!clicks.isEmpty() && nowNanos - clicks.peekFirst() >= WINDOW_NANOS) {
			clicks.removeFirst();
		}
	}
}
