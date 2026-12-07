package dev.ff777.client;

import dev.ff777.client.platform.McGameView;
import dev.ff777.client.platform.McScreenHost;
import dev.ff777.core.FF777Core;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.input.Keyboard;

/**
 * Minecraft 1.8.9 (Legacy Fabric) entry point. 1.8.9 has no Fabric API for HUD, ticks or key bindings,
 * so those hooks are mixins of this mod; the mod needs nothing but the loader.
 */
public final class FF777Client implements ClientModInitializer {
	public static final String CATEGORY = "key.category.ff777client.main";
	/** Created on first use; GameOptionsMixin adds them to the controls list before options are loaded. */
	public static final KeyBinding MENU_KEY = new KeyBinding("key.ff777client.menu", Keyboard.KEY_RSHIFT, CATEGORY);
	public static final KeyBinding ZOOM_KEY = new KeyBinding("key.ff777client.zoom", Keyboard.KEY_C, CATEGORY);

	private static boolean smoothCameraApplied;
	private static boolean smoothCameraBefore;

	@Override
	public void onInitializeClient() {
		String version = FabricLoader.getInstance().getModContainer(FF777Core.MOD_ID)
			.map(c -> c.getMetadata().getVersion().getFriendlyString())
			.orElse("dev");
		FF777Core.init(
			version,
			new McGameView(),
			new McScreenHost(),
			FabricLoader.getInstance().getConfigDir().resolve(FF777Core.MOD_ID + ".json").toFile()
		);
	}

	/** Called at the end of every client tick (MinecraftClientMixin). */
	public static void onEndTick(MinecraftClient mc) {
		FF777Core core = FF777Core.get();
		if (core == null) {
			return;
		}
		while (MENU_KEY.wasPressed()) {
			if (mc.currentScreen == null) {
				core.openMenu();
			}
		}
		updateSmoothCamera(mc, core);
		core.onTick();
	}

	/** Zoom key state as seen by the FOV hook; ignored while any screen is open. */
	public static boolean zoomKeyDown() {
		return MinecraftClient.getInstance().currentScreen == null && ZOOM_KEY.isPressed();
	}

	/** Cinematic camera while zooming (like OptiFine), restoring the player's own setting afterwards. */
	private static void updateSmoothCamera(MinecraftClient mc, FF777Core core) {
		boolean want = core.zoom().isZooming() && core.zoom().smoothCamera();
		if (want && !smoothCameraApplied) {
			smoothCameraBefore = mc.options.smoothCameraEnabled;
			mc.options.smoothCameraEnabled = true;
			smoothCameraApplied = true;
		} else if (!want && smoothCameraApplied) {
			mc.options.smoothCameraEnabled = smoothCameraBefore;
			smoothCameraApplied = false;
		}
	}
}
