package dev.ff777.core.widget;

public final class WidgetTestAccess {
	private WidgetTestAccess() {
	}

	public static String shorten(String label) {
		return KeystrokesWidget.shorten(label);
	}
}
