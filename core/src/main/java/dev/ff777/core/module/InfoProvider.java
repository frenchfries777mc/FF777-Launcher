package dev.ff777.core.module;

import dev.ff777.core.FF777Core;
import java.util.List;

/** A module that shows a few lines of status at the top of its settings screen. */
public interface InfoProvider {
	List<String> infoLines(FF777Core core);
}
