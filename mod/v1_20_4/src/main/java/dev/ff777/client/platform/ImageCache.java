package dev.ff777.client.platform;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Keeps one image file (the latest screenshot) as a texture; loading another file frees the previous one. */
final class ImageCache {
	private static final ResourceLocation ID = new ResourceLocation("ff777client", "dynamic/screenshot_preview");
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
			InputStream in = new FileInputStream(f);
			NativeImage image;
			try {
				image = NativeImage.read(in);
			} finally {
				in.close();
			}
			width = image.getWidth();
			height = image.getHeight();
			Minecraft.getInstance().getTextureManager().register(ID, new DynamicTexture(image));
			failed = false;
			return new int[] {width, height};
		} catch (Exception e) {
			failed = true;
			return null;
		}
	}

	static ResourceLocation id() {
		return ID;
	}

	private static void release() {
		if (file != null && !failed) {
			Minecraft.getInstance().getTextureManager().release(ID);
		}
		file = null;
	}
}
