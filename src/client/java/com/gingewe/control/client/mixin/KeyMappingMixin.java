package com.gingewe.control.client.mixin;

import com.gingewe.control.client.ControlClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Non-canceling observer for gameplay key mapping state changes.
 * InputScopeService only accepts this stage for a trace started in gameplay.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
	@Inject(method = "set(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)V", at = @At("HEAD"))
	private static void control$observeGameplayKeymap(InputConstants.Key key, boolean down, CallbackInfo ci) {
		if (!down) {
			return;
		}
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.onGameplayKeymap(key.getValue());
		}
	}
}
