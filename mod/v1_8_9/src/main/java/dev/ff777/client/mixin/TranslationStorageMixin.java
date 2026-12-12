package dev.ff777.client.mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.resource.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Names for FF777's keys in the controls screen. Without Legacy Fabric API, 1.8.9 does not read language
 * files from mod jars, so the few names the game itself shows are added here (the rest of the UI is core's).
 */
@Mixin(TranslationStorage.class)
abstract class TranslationStorageMixin {
	@Shadow
	Map<String, String> translations;

	@Inject(method = "load(Lnet/minecraft/resource/ResourceManager;Ljava/util/List;)V", at = @At("TAIL"))
	private void ff777$keyNames(ResourceManager resourceManager, List<String> languages, CallbackInfo ci) {
		boolean korean = !languages.isEmpty() && languages.get(languages.size() - 1).equalsIgnoreCase("ko_KR");
		translations.put("key.category.ff777client.main", "FF777 Client");
		translations.put("key.ff777client.menu", korean ? "FF777 메뉴 열기" : "Open FF777 menu");
		translations.put("key.ff777client.zoom", korean ? "줌" : "Zoom");
		translations.put("key.ff777client.freelook", korean ? "자유 시점" : "Free look");
		translations.put("key.ff777client.stopwatch", korean ? "스톱워치 시작 / 정지 / 초기화" : "Stopwatch: start / stop / reset");
		translations.put("key.ff777client.waypoint", korean ? "현재 위치를 웨이포인트로 저장" : "Save waypoint here");
	}
}
