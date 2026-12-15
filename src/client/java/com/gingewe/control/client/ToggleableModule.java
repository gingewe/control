package com.gingewe.control.client;

import com.gingewe.control.module.ControlModule;

import java.util.function.Consumer;

public final class ToggleableModule extends ControlModule {
	private final Consumer<Boolean> listener;

	public ToggleableModule(String id, String name, String description, boolean experimental, boolean defaultEnabled, Consumer<Boolean> listener) {
		super(id, name, description, experimental, defaultEnabled);
		this.listener = listener;
	}

	@Override
	protected void onEnabledChanged(boolean enabled) {
		if (listener != null) {
			listener.accept(enabled);
		}
	}
}
