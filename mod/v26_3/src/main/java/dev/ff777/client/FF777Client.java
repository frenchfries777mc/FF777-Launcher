package dev.ff777.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ff777.client.platform.McCanvas;
import dev.ff777.client.platform.McGameView;
import dev.ff777.client.platform.McScreenHost;
import dev.ff777.core.FF777Core;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Minecraft 26.3 entry point: wires the version-independent core into the game. */
public final class FF777Client implements ClientModInitializer {
	private static KeyMapping menuKey;
	private static KeyMapping zoomKey;
	private static KeyMapping freeLookKey;
	private static KeyMapping stopwatchKey;
	private static KeyMapping waypointKey;
	private static boolean cameraApplied;
	private static CameraType cameraBefore;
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
		freeLookKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ff777client.freelook", InputConstants.KEY_LALT, category));
		stopwatchKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ff777client.stopwatch", InputConstants.KEY_K, category));
		waypointKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ff777client.waypoint", InputConstants.KEY_B, category));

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

		// A way into the menu that does not depend on the keyboard: some keyboards, input methods or other mods keep
		// Right Shift from reaching the game. Only on the real pause menu (not F3+Esc, which has no buttons).
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (screen instanceof PauseScreen && !Screens.getWidgets(screen).isEmpty()) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("FF777"), b -> core.openMenu())
					.bounds(8, 8, 64, 20).build());
			}
			if (screen instanceof ChatScreen && core.chat().isActive()) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal(core.lang().t("chat.copyButton")), b -> core.openChatCopy())
					.bounds(width - 52, 4, 48, 16).build());
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (menuKey.consumeClick()) {
				if (mc.gui.screen() == null) {
					core.openMenu();
				}
			}
			// Every sneak press is counted (and drained, so presses never pile up while the module is off).
			while (mc.options.keyShift.consumeClick()) {
				core.toggleSneak().onSneakPressed();
			}
			while (mc.options.keySprint.consumeClick()) {
				core.toggleSprint().onSprintPressed();
			}
			while (stopwatchKey.consumeClick()) {
				core.onStopwatchKey();
			}
			while (waypointKey.consumeClick()) {
				core.addWaypoint();
			}
			updateSmoothCamera(mc, core);
			updateFreeLook(mc, core);
			core.onTick();
		});
	}

	/** Free look: third person while the key is held, then back to the camera the player had. */
	private static void updateFreeLook(Minecraft mc, FF777Core core) {
		LocalPlayer player = mc.player;
		boolean down = freeLookKey != null && player != null && mc.gui.screen() == null && freeLookKey.isDown();
		if (!core.freeLook().update(down, player == null ? 0f : player.getYRot(), player == null ? 0f : player.getXRot())) {
			return;
		}
		if (core.freeLook().isLooking()) {
			cameraBefore = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			cameraApplied = true;
		} else if (cameraApplied) {
			mc.options.setCameraType(cameraBefore);
			cameraApplied = false;
		}
	}

	/** True while free look owns the camera of the local player. */
	public static boolean freeLookCamera() {
		FF777Core core = FF777Core.get();
		Minecraft mc = Minecraft.getInstance();
		return core != null && core.freeLook().isLooking() && mc.player != null && mc.getCameraEntity() == mc.player;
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
