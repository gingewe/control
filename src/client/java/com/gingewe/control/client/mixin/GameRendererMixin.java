package com.gingewe.control.client.mixin;

import com.gingewe.control.client.ControlClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Non-canceling observer at the start of every rendered frame. The client
 * HUD callback can be throttled or cached by other mods; GameRenderer.render
 * runs once per frame regardless of HUD throttling, so Performance Lab uses
 * this hook and checks its own active flag before sampling.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V", at = @At("HEAD"))
	private void control$sampleFrame(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.onRenderFrame();
		}
	}
}
