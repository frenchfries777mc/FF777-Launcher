package dev.ff777.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 1.16.5 keeps the frame rate in a private static field with no getter. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Accessor("fps")
	static int ff777$fps() {
		throw new AssertionError();
	}
}
