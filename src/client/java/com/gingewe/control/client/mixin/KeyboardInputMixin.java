package com.gingewe.control.client.mixin;

import com.gingewe.control.client.ControlClient;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Non-canceling observer that reads the vanilla jump binding state when gameplay input ticks.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
	@Inject(method = "tick()V", at = @At("HEAD"))
	private void control$observeJumpInput(CallbackInfo ci) {
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.onKeyboardInputTick();
		}
	}
}
