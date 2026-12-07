package dev.ff777.core.session;

/**
 * Horizontal speed from one position sample per game tick.
 * <p>The shown speed is the average over the last {@link #WINDOW} ticks (half a second), which matches how
 * players read "blocks per second" and hides single-tick spikes. Teleports and respawns are dropped.
 * A speed only counts as a record when the whole window was ordinary movement: no flying, gliding,
 * riding or knockback, so records stay comparable between players.
 */
public final class MotionTracker {
	public static final int TICKS_PER_SECOND = 20;
	public static final int WINDOW = 10;
	/** Anything faster than this per tick (50 blocks/s) is a teleport, not movement. */
	public static final double TELEPORT_PER_TICK = 2.5;
	private static final double MOVING_PER_TICK = 0.01;

	private final double[] window = new double[WINDOW];
	private int filled;
	private int next;
	private double sum;
	private int eligibleRun;
	private boolean hasLast;
	private double lastX;
	private double lastZ;

	private double distance;
	private long movingTicks;
	private double current;
	private double best;

	/**
	 * Records the position of one tick.
	 * @param excluded flying, gliding, riding or spectating: shown but never a record
	 * @param knocked  the player was hit this tick (knockback is not the player's own speed)
	 */
	public void sample(double x, double z, boolean excluded, boolean knocked, boolean dead) {
		if (!hasLast || dead) {
			hasLast = !dead;
			lastX = x;
			lastZ = z;
			clearWindow();
			return;
		}
		double dx = x - lastX;
		double dz = z - lastZ;
		lastX = x;
		lastZ = z;
		double d = Math.sqrt(dx * dx + dz * dz);
		if (d > TELEPORT_PER_TICK || Double.isNaN(d)) {
			clearWindow();
			return;
		}
		distance += d;
		if (d > MOVING_PER_TICK) {
			movingTicks++;
		}
		sum -= window[next];
		window[next] = d;
		sum += d;
		next = (next + 1) % WINDOW;
		filled = Math.min(WINDOW, filled + 1);
		current = filled == 0 ? 0 : Math.max(0, sum) / filled * TICKS_PER_SECOND;

		eligibleRun = excluded || knocked ? 0 : eligibleRun + 1;
		if (eligibleRun >= WINDOW && current > best) {
			best = current;
		}
	}

	private void clearWindow() {
		for (int i = 0; i < WINDOW; i++) {
			window[i] = 0;
		}
		filled = 0;
		next = 0;
		sum = 0;
		current = 0;
		eligibleRun = 0;
	}

	/** Forgets everything (new world or server). */
	public void reset() {
		clearWindow();
		hasLast = false;
		distance = 0;
		movingTicks = 0;
		best = 0;
	}

	/** Current speed in blocks per second. */
	public double speed() {
		return current;
	}

	/** Fastest ordinary movement this session, in blocks per second. */
	public double best() {
		return best;
	}

	/** Blocks moved horizontally this session. */
	public double distance() {
		return distance;
	}

	/** Average speed while actually moving, in blocks per second. */
	public double averageMovingSpeed() {
		return movingTicks == 0 ? 0 : distance / movingTicks * TICKS_PER_SECOND;
	}
}
