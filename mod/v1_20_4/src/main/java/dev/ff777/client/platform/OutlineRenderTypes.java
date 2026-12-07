package dev.ff777.client.platform;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;

/**
 * Copies of vanilla's {@code lines} render type with a fixed, thicker line width for the block outline.
 * Extends RenderType only to reach its protected state shards; it is never instantiated.
 */
public final class OutlineRenderTypes extends RenderType {
	private static final Map<Integer, RenderType> CACHE = new HashMap<>();

	private OutlineRenderTypes() {
		super("ff777_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.LINES, 0, false, false, () -> {}, () -> {});
	}

	/** Vanilla's own width rule (at least 2.5, more on wide windows) times the multiplier. */
	public static RenderType lines(float multiplier) {
		double base = Math.max(2.5, Minecraft.getInstance().getWindow().getWidth() / 1920.0 * 2.5);
		double width = base * multiplier;
		return CACHE.computeIfAbsent((int) Math.round(width * 4), key -> create(
			"ff777_outline_lines",
			DefaultVertexFormat.POSITION_COLOR_NORMAL,
			VertexFormat.Mode.LINES,
			1536,
			RenderType.CompositeState.builder()
				.setShaderState(RENDERTYPE_LINES_SHADER)
				.setLineState(new LineStateShard(OptionalDouble.of(key / 4.0)))
				.setLayeringState(VIEW_OFFSET_Z_LAYERING)
				.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
				.setOutputState(ITEM_ENTITY_TARGET)
				.setWriteMaskState(COLOR_DEPTH_WRITE)
				.setCullState(NO_CULL)
				.createCompositeState(false)));
	}
}
