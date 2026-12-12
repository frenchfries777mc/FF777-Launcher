package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notices the totem animation the server triggers for the player (the same moment vanilla shows it). */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "handleEntityEvent", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/GameRenderer;displayItemActivation(Lnet/minecraft/world/item/ItemStack;)V"))
	private void ff777$totemUsed(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null) {
			core.onTotemUsed();
		}
	}

	/** The time update the server sends every 20 ticks: its arrival time feeds the TPS estimate. */
	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void ff777$timeUpdate(ClientboundSetTimePacket packet, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null) {
			core.onTimeUpdate();
		}
	}
}
