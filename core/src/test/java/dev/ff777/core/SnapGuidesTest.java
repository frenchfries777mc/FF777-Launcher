package dev.ff777.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ff777.core.widget.FpsWidget;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.SnapGuides;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SnapGuidesTest {
	private static final List<int[]> NONE = Collections.emptyList();

	@Test
	void snapsToScreenCenterAndEdges() {
		// 40x10 box dragged near the horizontal center of a 400x200 screen.
		SnapGuides.Result r = SnapGuides.snap(182, 50, 40, 10, NONE, 400, 200, 4);
		assertEquals(180, r.x);
		assertEquals(200, r.guideX);
		assertEquals(50, r.y);
		assertEquals(-1, r.guideY);

		r = SnapGuides.snap(5, 197 - 10, 40, 10, NONE, 400, 200, 4);
		assertEquals(HudLayout.MARGIN, r.x);
		assertEquals(200 - HudLayout.MARGIN - 10, r.y);
	}

	@Test
	void doesNotSnapBeyondThreshold() {
		SnapGuides.Result r = SnapGuides.snap(120, 60, 40, 10, NONE, 400, 200, 4);
		assertEquals(120, r.x);
		assertEquals(60, r.y);
		assertEquals(-1, r.guideX);
		assertEquals(-1, r.guideY);
	}

	@Test
	void linesUpWithAndSitsNextToOtherWidgets() {
		int[] other = {100, 40, 50, 20};
		// Left edges line up.
		SnapGuides.Result r = SnapGuides.snap(102, 120, 30, 10, Arrays.asList(other), 400, 200, 4);
		assertEquals(100, r.x);
		assertEquals(100, r.guideX);
		// Just below the other widget, GAP apart.
		r = SnapGuides.snap(260, 40 + 20 + 4, 30, 10, Arrays.asList(other), 400, 200, 4);
		assertEquals(40 + 20 + HudLayout.GAP, r.y);
		assertEquals(60, r.guideY);
		// Just to the right of it.
		r = SnapGuides.snap(100 + 50 + 1, 150, 30, 10, Arrays.asList(other), 400, 200, 4);
		assertEquals(100 + 50 + HudLayout.GAP, r.x);
	}

	@Test
	void picksTheClosestLineAndStaysOnScreen() {
		int[] a = {100, 10, 20, 10};
		int[] b = {103, 30, 20, 10};
		SnapGuides.Result r = SnapGuides.snap(104, 150, 20, 10, Arrays.asList(a, b), 400, 200, 4);
		assertEquals(103, r.x);
		r = SnapGuides.snap(-30, -30, 20, 10, NONE, 400, 200, 4);
		assertEquals(0, r.x);
		assertEquals(0, r.y);
	}

	@Test
	void restoredPositionsMatchWhatWasSaved() {
		FpsWidget widget = new FpsWidget();
		widget.moveTo(100, 50, 400, 200, 40, 10);
		boolean custom = widget.hasCustomPosition();
		float rx = widget.relX();
		float ry = widget.relY();
		widget.resetPosition();
		assertFalse(widget.hasCustomPosition());
		widget.restorePosition(custom, rx, ry);
		assertTrue(widget.hasCustomPosition());
		assertEquals(100, widget.x(400, 40));
		assertEquals(50, widget.y(200, 10));
	}
}
