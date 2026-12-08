package dev.ff777.core.session;

import dev.ff777.core.game.GameView;

/**
 * Everything measured since the player entered the current world or server: time, movement, blocks,
 * deaths and combat. Starts over whenever the player leaves to the title screen.
 */
public final class GameSession {
	public final MotionTracker motion = new MotionTracker();
	public final CombatTracker combat = new CombatTracker();

	private boolean inWorld;
	private long startNanos;
	private long ticks;
	private int placed;
	private int broken;
	private int deaths;
	private int totems;
	private boolean wasDead;
	private double[] deathPos;
	private String deathDimension;

	public void tick(final GameView game, long nowNanos) {
		if (!game.inWorld()) {
			inWorld = false;
			return;
		}
		if (!inWorld) {
			inWorld = true;
			reset(nowNanos);
		}
		ticks++;
		boolean dead = game.dead();
		if (dead && !wasDead) {
			deaths++;
			deathPos = new double[] {game.x(), game.y(), game.z()};
			deathDimension = game.dimension();
		}
		wasDead = dead;
		int hurt = game.hurtTime();
		motion.sample(game.x(), game.z(), game.flying() || game.riding() || game.spectator(), hurt > 0, dead);
		combat.tick(ticks, nowNanos, hurt, new CombatTracker.HurtLookup() {
			@Override
			public int hurtTime(Object entity) {
				return game.entityHurtTime(entity);
			}
		});
	}

	public void reset(long nowNanos) {
		startNanos = nowNanos;
		ticks = 0;
		placed = 0;
		broken = 0;
		deaths = 0;
		totems = 0;
		wasDead = false;
		deathPos = null;
		deathDimension = null;
		motion.reset();
		combat.reset();
	}

	public void onAttack(Object entity, double distance, int entityHurtTime) {
		combat.onAttack(entity, distance, entityHurtTime, ticks);
	}

	public void onBlockPlaced() {
		placed++;
	}

	public void onBlockBroken() {
		broken++;
	}

	public void onTotemUsed() {
		totems++;
	}

	/** Where the player last died in this session ({x, y, z}), or null. */
	public double[] deathPos() {
		return deathPos == null ? null : deathPos.clone();
	}

	public String deathDimension() {
		return deathDimension;
	}

	public void clearDeathPos() {
		deathPos = null;
		deathDimension = null;
	}

	public boolean inWorld() {
		return inWorld;
	}

	public long ticks() {
		return ticks;
	}

	public long playNanos(long nowNanos) {
		return inWorld ? nowNanos - startNanos : 0;
	}

	public int placed() {
		return placed;
	}

	public int broken() {
		return broken;
	}

	public int deaths() {
		return deaths;
	}

	public int totems() {
		return totems;
	}
}
