package com.gingewe.control.module;

/**
 * Minimal module lifecycle: metadata, toggle state and a change callback.
 */
public abstract class ControlModule {
	private final String id;
	private final String name;
	private final String description;
	private final boolean experimental;
	private boolean enabled;

	protected ControlModule(String id, String name, String description, boolean experimental, boolean defaultEnabled) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.experimental = experimental;
		this.enabled = defaultEnabled;
	}

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String description() {
		return description;
	}

	public boolean experimental() {
		return experimental;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		if (this.enabled == enabled) {
			return;
		}
		this.enabled = enabled;
		onEnabledChanged(enabled);
	}

	protected void onEnabledChanged(boolean enabled) {
	}
}
