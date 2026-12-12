package dev.ff777.core.module;

import dev.ff777.core.FF777Core;
import dev.ff777.core.ui.UiScreen;

/** A module with a screen of its own (a list to manage), opened by a button on its settings screen. */
public interface HasScreen {
	/** Language key of the button that opens the screen. */
	String screenButtonKey();

	UiScreen createScreen(FF777Core core, UiScreen parent);
}
