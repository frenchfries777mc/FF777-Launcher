package dev.ff777.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ff777.client.platform.McCanvas;
import dev.ff777.client.platform.McGameView;
import dev.ff777.client.platform.McScreenHost;
import dev.ff777.core.FF777Core;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Minecraft 26.3 entry point: wires the version-independent core into the game. */
public final class FF777Client implements ClientModInitializer {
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

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(FF777Core.MOD_ID, "main"));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ff777client.menu", InputConstants.KEY_RSHIFT, category));
		zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ff777client.zoom", InputConstants.KEY_C, category));

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(FF777Core.MOD_ID, "hud"), (graphics, deltaTracker) -> {
			Minecraft mc = Minecraft.getInstance();
			// Only the F3 screen itself hides the HUD. showDebugScreen() is also true while any debug entry is
			// pinned (e.g. hitboxes from F3+B), which must not hide FF777.
			if (mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible()) {
				return;
			}
			core.renderHud(new McCanvas(graphics, mc.font));
		});
		// The effects widget can stand in for the vanilla effect icons in the top-right corner.
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, vanilla -> (graphics, deltaTracker) -> {
			if (!core.hideVanillaEffects()) {
				vanilla.extractRenderState(graphics, deltaTracker);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (menuKey.consumeClick()) {
				if (mc.gui.screen() == null) {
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
		return zoomKey != null && mc.gui.screen() == null && zoomKey.isDown();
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
