package com.gingewe.control.client.mixin;

import com.gingewe.control.client.ControlClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Non-canceling observer. Watches key presses entering Minecraft's keyboard handler
 * only while Input Scope is armed. Never alters or cancels input.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"))
	private void control$observeKeyPress(long window, int action, KeyEvent keyEvent, CallbackInfo ci) {
		if (action != 1) {
			return; // observe key press only; ignore release and repeat
		}
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.onKeyboardHandlerPress(keyEvent.key(), this.minecraft.screen);
		}
	}
}
