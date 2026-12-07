package dev.ff777.core.session;

/**
 * Combo counter, last hit distance and hit feedback, from information every client already has.
 * <p>A hit counts when the entity the player just attacked starts its hurt animation (which the server
 * sends to everyone) within {@link #CONFIRM_TICKS}. The combo ends when the player is hurt or lands no hit
 * for {@link #COMBO_TIMEOUT_TICKS}. Nothing here changes an attack; it only watches the result.
 */
public final class CombatTracker {
	/** One second: enough for a hit confirmation even on a high-ping connection. */
	public static final int CONFIRM_TICKS = 20;
	public static final int COMBO_TIMEOUT_TICKS = 60;

	/** Looks up an entity's hurt animation ticks (-1 when gone); implemented by {@code GameView}. */
	public interface HurtLookup {
		int hurtTime(Object entity);
	}

	private Object target;
	private int targetHurt;
	private long attackTick;
	private double pendingDistance;

	private int combo;
	private int bestCombo;
	private long lastHitTick = Long.MIN_VALUE / 2;
	private long lastHitNanos = Long.MIN_VALUE / 2;
	private double lastReach = -1;
	private int hits;
	private int playerHurt;

	/** The player attacked {@code entity} at {@code distance} blocks (eye to the nearest point of its hitbox). */
	public void onAttack(Object entity, double distance, int entityHurtTime, long tick) {
		target = entity;
		targetHurt = Math.max(0, entityHurtTime);
		attackTick = tick;
		pendingDistance = distance;
	}

	public void tick(long tick, long nowNanos, int playerHurtTime, HurtLookup lookup) {
		if (playerHurtTime > playerHurt) {
			combo = 0;
		}
		playerHurt = playerHurtTime;

		if (target != null) {
			int hurt = lookup.hurtTime(target);
			if (hurt < 0 || tick - attackTick > CONFIRM_TICKS) {
				target = null;
			} else if (hurt > targetHurt) {
				confirm(tick, nowNanos);
				target = null;
			} else {
				targetHurt = hurt;
			}
		}
		if (combo > 0 && tick - lastHitTick > COMBO_TIMEOUT_TICKS) {
			combo = 0;
		}
	}

	private void confirm(long tick, long nowNanos) {
		combo++;
		bestCombo = Math.max(bestCombo, combo);
		hits++;
		lastHitTick = tick;
		lastHitNanos = nowNanos;
		lastReach = pendingDistance;
	}

	public void reset() {
		target = null;
		combo = 0;
		bestCombo = 0;
		hits = 0;
		lastReach = -1;
		lastHitTick = Long.MIN_VALUE / 2;
		lastHitNanos = Long.MIN_VALUE / 2;
		playerHurt = 0;
	}

	public int combo() {
		return combo;
	}

	public int bestCombo() {
		return bestCombo;
	}

	public int hits() {
		return hits;
	}

	/** Distance of the last confirmed hit in blocks, or -1 before the first one. */
	public double lastReach() {
		return lastReach;
	}

	/** Nanoseconds since the last confirmed hit (very large before the first). */
	public long sinceHitNanos(long nowNanos) {
		return nowNanos - lastHitNanos;
	}
}
