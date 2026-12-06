package dev.ff777.core.module;

import dev.ff777.core.widget.HudWidget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ModuleManager {
	private final List<Module> modules = new ArrayList<Module>();
	private final List<HudWidget> widgets = new ArrayList<HudWidget>();

	public <T extends Module> T register(T module) {
		if (byId(module.id()) != null) {
			throw new IllegalArgumentException("Duplicate module id: " + module.id());
		}
		modules.add(module);
		if (module instanceof HudWidget) {
			widgets.add((HudWidget) module);
		}
		return module;
	}

	public List<Module> all() {
		return Collections.unmodifiableList(modules);
	}

	/** Widgets in draw order (later entries are drawn on top). */
	public List<HudWidget> widgets() {
		return Collections.unmodifiableList(widgets);
	}

	public Module byId(String id) {
		for (Module module : modules) {
			if (module.id().equals(id)) {
				return module;
			}
		}
		return null;
	}
}
