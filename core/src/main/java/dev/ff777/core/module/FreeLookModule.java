package dev.ff777.core.module;

/**
 * Free look: while the key is held, the camera moves to third person and the mouse turns only the camera.
 * <p>The player's own rotation, which is what the server sees and what aiming uses, does not change at all;
 * the camera simply looks around them. Off by default, and server rules can turn it off.
 * The version adapter feeds the key state every tick, routes mouse turns through {@link #turn(float, float)}
 * and uses {@link #yaw()} and {@link #pitch()} for the camera while {@link #isLooking()}.
 */
public final class FreeLookModule extends Module {
	public static final String ID = "freelook";

	private boolean looking;
	private float yaw;
	private float pitch;

	public FreeLookModule() {
		super(ID, Category.UTILITY, false);
	}

	/**
	 * Updates the key state; on the first tick of looking the camera starts from the player's rotation.
	 * Returns true when looking started or stopped, so the adapter can switch the camera mode.
	 */
	public boolean update(boolean keyDown, float playerYaw, float playerPitch) {
		boolean next = isActive() && keyDown;
		if (next == looking) {
			return false;
		}
		looking = next;
		if (next) {
			yaw = playerYaw;
			pitch = clampPitch(playerPitch);
		}
		return true;
	}

	public boolean isLooking() {
		return looking && isActive();
	}

	/**
	 * Turns the camera by degrees (positive pitch looks down, as in the game). Returns true when the turn
	 * was taken by free look and must not reach the player.
	 */
	public boolean turn(float yawDegrees, float pitchDegrees) {
		if (!isLooking()) {
			return false;
		}
		yaw += yawDegrees;
		pitch = clampPitch(pitch + pitchDegrees);
		return true;
	}

	public float yaw() {
		return yaw;
	}

	public float pitch() {
		return pitch;
	}

	private static float clampPitch(float p) {
		return Math.max(-90f, Math.min(90f, p));
	}
}
