package dev.ff777.client.platform;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** Keeps one image file (the latest screenshot) as a texture; loading another file frees the previous one. */
final class ImageCache {
	private static final Identifier ID = new Identifier("ff777client", "dynamic/screenshot_preview");
	private static File file;
	private static long modified;
	private static int width;
	private static int height;
	private static boolean failed;

	private ImageCache() {
	}

	/** Returns {width, height} of the texture for {@code f}, loading it if needed, or null when it cannot be read. */
	static int[] get(File f) {
		if (f.equals(file) && f.lastModified() == modified) {
			return failed ? null : new int[] {width, height};
		}
		release();
		file = f;
		modified = f.lastModified();
		try {
			BufferedImage image = ImageIO.read(f);
			if (image == null) {
				failed = true;
				return null;
			}
			// A small copy is enough for the preview card and keeps texture memory low on old GPUs.
			BufferedImage small = scaled(image, 320);
			width = small.getWidth();
			height = small.getHeight();
			MinecraftClient.getInstance().getTextureManager().loadTexture(ID, new NativeImageBackedTexture(small));
			failed = false;
			return new int[] {width, height};
		} catch (Exception e) {
			failed = true;
			return null;
		}
	}

	static Identifier id() {
		return ID;
	}

	private static BufferedImage scaled(BufferedImage image, int maxWidth) {
		if (image.getWidth() <= maxWidth) {
			return image;
		}
		int h = Math.max(1, image.getHeight() * maxWidth / image.getWidth());
		BufferedImage out = new BufferedImage(maxWidth, h, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = out.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(image, 0, 0, maxWidth, h, null);
		g.dispose();
		return out;
	}

	private static void release() {
		if (file != null && !failed) {
			MinecraftClient.getInstance().getTextureManager().close(ID);
		}
		file = null;
	}
}
