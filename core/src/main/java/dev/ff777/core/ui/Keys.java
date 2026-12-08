package dev.ff777.core.ui;

/** Translates the two keyboard numberings Minecraft has used into {@link UiScreen}'s key constants. */
public final class Keys {
	private Keys() {
	}

	/** GLFW key codes (1.13 and later). Returns 0 for keys screens do not use. */
	public static int fromGlfw(int key) {
		switch (key) {
		case 263:
			return UiScreen.KEY_LEFT;
		case 262:
			return UiScreen.KEY_RIGHT;
		case 265:
			return UiScreen.KEY_UP;
		case 264:
			return UiScreen.KEY_DOWN;
		case 90:
			return UiScreen.KEY_Z;
		case 261:
		case 259:
			return UiScreen.KEY_DELETE;
		default:
			return 0;
		}
	}

	/** LWJGL 2 key codes (1.8.9). Returns 0 for keys screens do not use. */
	public static int fromLwjgl2(int key) {
		switch (key) {
		case 203:
			return UiScreen.KEY_LEFT;
		case 205:
			return UiScreen.KEY_RIGHT;
		case 200:
			return UiScreen.KEY_UP;
		case 208:
			return UiScreen.KEY_DOWN;
		case 44:
			return UiScreen.KEY_Z;
		case 211:
		case 14:
			return UiScreen.KEY_DELETE;
		default:
			return 0;
		}
	}
}
