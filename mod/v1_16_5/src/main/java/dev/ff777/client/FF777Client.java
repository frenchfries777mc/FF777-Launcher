package dev.ff777.client;

import dev.ff777.client.platform.McCanvas;
import dev.ff777.client.platform.McGameView;
import dev.ff777.client.platform.McScreenHost;
import dev.ff777.core.FF777Core;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Minecraft 1.16.5 entry point: wires the version-independent core into the game. */
public final class FF777Client implements ClientModInitializer {
	private static final String CATEGORY = "key.category.ff777client.main";
	private static KeyMapping menuKey;
	private static KeyMapping zoomKey;
	private static boolean smoothCameraApplied;
	private static boolean smoothCameraBefore;

	@Override
	public void onInitializeClient() {
		String version = FabricLoader.getInstance().getModContainer(FF777Core.MOD_ID)
			.map(c -> c.getMetadata().getVersion().getFriendlyString())
			.orElse("dev");
		FF777Core core = FF777Core.init(
			version,
			new McGameView(),
			new McScreenHost(),
			FabricLoader.getInstance().getConfigDir().resolve(FF777Core.MOD_ID + ".json").toFile()
		);

		menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.ff777client.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));
		zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.ff777client.zoom", GLFW.GLFW_KEY_C, CATEGORY));

		HudRenderCallback.EVENT.register((poseStack, tickDelta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.options.hideGui || mc.options.renderDebug) {
				return;
			}
			core.renderHud(new McCanvas(poseStack, mc.font));
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (menuKey.consumeClick()) {
				if (mc.screen == null) {
					core.openMenu();
				}
			}
			updateSmoothCamera(mc, core);
			core.onTick();
		});
	}

	/** Zoom key state as seen by the FOV hook; ignored while any screen is open. */
	public static boolean zoomKeyDown() {
		Minecraft mc = Minecraft.getInstance();
		return zoomKey != null && mc.screen == null && zoomKey.isDown();
	}

	/** Cinematic camera while zooming (like OptiFine), restoring the player's own setting afterwards. */
	private static void updateSmoothCamera(Minecraft mc, FF777Core core) {
		boolean want = core.zoom().isZooming() && core.zoom().smoothCamera();
		if (want && !smoothCameraApplied) {
			smoothCameraBefore = mc.options.smoothCamera;
			mc.options.smoothCamera = true;
			smoothCameraApplied = true;
		} else if (!want && smoothCameraApplied) {
			mc.options.smoothCamera = smoothCameraBefore;
			smoothCameraApplied = false;
		}
	}
}
