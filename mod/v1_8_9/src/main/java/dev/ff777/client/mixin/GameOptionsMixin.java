package dev.ff777.client.mixin;

import dev.ff777.client.FF777Client;
import java.util.Arrays;
import net.minecraft.client.option.GameOptions;
import org.apache.commons.lang3.ArrayUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds FF777's keys to the controls list before the saved key settings are read (1.8.9 has no key API). */
@Mixin(GameOptions.class)
abstract class GameOptionsMixin {
	@Inject(method = "load", at = @At("HEAD"))
	private void ff777$addKeys(CallbackInfo ci) {
		GameOptions options = (GameOptions) (Object) this;
		if (!Arrays.asList(options.allKeys).contains(FF777Client.MENU_KEY)) {
			options.allKeys = ArrayUtils.addAll(options.allKeys, FF777Client.MENU_KEY, FF777Client.ZOOM_KEY, FF777Client.FREE_LOOK_KEY,
				FF777Client.STOPWATCH_KEY, FF777Client.WAYPOINT_KEY);
		}
	}
}
