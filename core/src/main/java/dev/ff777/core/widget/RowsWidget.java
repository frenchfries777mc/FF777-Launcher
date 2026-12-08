package dev.ff777.core.widget;

import dev.ff777.core.module.Category;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;

/** A panel of "label  value" rows: labels in light blue on the left, values in white on the right. */
public abstract class RowsWidget extends HudWidget {
	protected static final int PAD = 4;
	protected static final int ROW_GAP = 2;
	protected static final int COLUMN_GAP = 6;

	protected RowsWidget(String id, boolean enabledByDefault, Anchor anchor) {
		this(id, Category.HUD, enabledByDefault, anchor);
	}

	protected RowsWidget(String id, Category category, boolean enabledByDefault, Anchor anchor) {
		super(id, category, enabledByDefault, anchor);
	}

	/** Adds rows as {label, value} pairs. */
	protected abstract void rows(HudContext ctx, List<String[]> out);

	private List<String[]> collect(HudContext ctx) {
		List<String[]> out = new ArrayList<String[]>();
		rows(ctx, out);
		return out;
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		if (collect(ctx).isEmpty()) {
			return 0;
		}
		int labels = 0;
		int values = 0;
		for (String[] row : collect(ctx)) {
			labels = Math.max(labels, canvas.textWidth(row[0]));
			values = Math.max(values, canvas.textWidth(row[1]));
		}
		return PAD + labels + COLUMN_GAP + values + PAD;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		int rows = collect(ctx).size();
		if (rows == 0) {
			return 0;
		}
		return PAD * 2 + rows * canvas.lineHeight() + Math.max(0, rows - 1) * ROW_GAP - 1;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		int w = width(canvas, ctx);
		HudStyle.panel(canvas, x, y, w, height(canvas, ctx));
		int rowY = y + PAD;
		for (String[] row : collect(ctx)) {
			canvas.text(row[0], x + PAD, rowY, HudStyle.label(), HudStyle.shadow());
			int color = row.length > 2 ? Integer.parseInt(row[2]) : HudStyle.value();
			canvas.text(row[1], x + w - PAD - canvas.textWidth(row[1]), rowY, color, HudStyle.shadow());
			rowY += canvas.lineHeight() + ROW_GAP;
		}
	}

	protected static String[] row(String label, String value) {
		return new String[] {label, value};
	}

	/** A row whose value is drawn in {@code argb} instead of white. */
	protected static String[] row(String label, String value, int argb) {
		return new String[] {label, value, String.valueOf(argb)};
	}
}
