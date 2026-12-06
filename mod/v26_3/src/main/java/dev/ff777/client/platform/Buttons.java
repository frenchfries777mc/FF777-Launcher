package dev.ff777.client.platform;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Translates 26.x mouse buttons (SDL numbering: left = 1, middle = 2, right = 3)
 * to core's numbering (left = 0, right = 1, middle = 2).
 */
public final class Buttons {
	private Buttons() {
	}

	public static int toCore(int minecraftButton) {
		if (minecraftButton == InputConstants.MOUSE_BUTTON_LEFT) {
			return 0;
		}
		if (minecraftButton == InputConstants.MOUSE_BUTTON_RIGHT) {
			return 1;
		}
		if (minecraftButton == InputConstants.MOUSE_BUTTON_MIDDLE) {
			return 2;
		}
		return -1;
	}
}
