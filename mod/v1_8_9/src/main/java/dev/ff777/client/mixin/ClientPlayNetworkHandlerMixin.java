package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The time update the server sends every 20 ticks: its arrival time feeds the TPS estimate. */
@Mixin(ClientPlayNetworkHandler.class)
abstract class ClientPlayNetworkHandlerMixin {
	// TAIL, not HEAD: the first call on the network thread leaves early to run again on the client thread.
	@Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
	private void ff777$timeUpdate(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null) {
			core.onTimeUpdate();
		}
	}
}
