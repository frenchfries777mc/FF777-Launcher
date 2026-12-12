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
	public static final KeyBinding FREE_LOOK_KEY = new KeyBinding("key.ff777client.freelook", Keyboard.KEY_LMENU, CATEGORY);
	public static final KeyBinding STOPWATCH_KEY = new KeyBinding("key.ff777client.stopwatch", Keyboard.KEY_K, CATEGORY);
	public static final KeyBinding WAYPOINT_KEY = new KeyBinding("key.ff777client.waypoint", Keyboard.KEY_B, CATEGORY);

	private static boolean smoothCameraApplied;
	private static boolean smoothCameraBefore;
	private static boolean perspectiveApplied;
	private static int perspectiveBefore;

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
		// Every sneak press is counted (and drained, so presses never pile up while the module is off).
		while (mc.options.sneakKey.wasPressed()) {
			core.toggleSneak().onSneakPressed();
		}
		while (mc.options.sprintKey.wasPressed()) {
			core.toggleSprint().onSprintPressed();
		}
		while (STOPWATCH_KEY.wasPressed()) {
			core.onStopwatchKey();
		}
		while (WAYPOINT_KEY.wasPressed()) {
			core.addWaypoint();
		}
		updateSmoothCamera(mc, core);
		updateFreeLook(mc, core);
		core.onTick();
	}

	/** Free look: third person while the key is held, then back to the view the player had. */
	private static void updateFreeLook(MinecraftClient mc, FF777Core core) {
		boolean down = mc.player != null && mc.currentScreen == null && FREE_LOOK_KEY.isPressed();
		if (!core.freeLook().update(down, mc.player == null ? 0f : mc.player.yaw, mc.player == null ? 0f : mc.player.pitch)) {
			return;
		}
		if (core.freeLook().isLooking()) {
			perspectiveBefore = mc.options.perspective;
			mc.options.perspective = 1;
			perspectiveApplied = true;
		} else if (perspectiveApplied) {
			mc.options.perspective = perspectiveBefore;
			perspectiveApplied = false;
		}
	}

	/** True while free look owns the camera of the local player. */
	public static boolean freeLookCamera(Object entity) {
		FF777Core core = FF777Core.get();
		MinecraftClient mc = MinecraftClient.getInstance();
		return core != null && core.freeLook().isLooking() && mc.player != null && entity == mc.player;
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
