package dev.ff777.core.ui;

/** Opens and closes FF777 screens using the running version's screen system. */
public interface ScreenHost {
	void open(UiScreen screen);

	void close();
}
