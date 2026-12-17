package com.gingewe.control.perf;

/**
 * Pure state gate for the opt-in Performance Lab sampler and manual benchmark
 * recording. Prevents a second start while a recording is already in progress.
 */
public final class SessionGuard {
	private boolean active;
	private boolean recording;

	public void setActive(boolean enabled) {
		active = enabled;
		if (!enabled) {
			recording = false;
		}
	}

	public boolean isActive() {
		return active;
	}

	public boolean isRecording() {
		return recording;
	}

	/** Starts recording only while active and not already recording. */
	public boolean tryStart() {
		if (!active || recording) {
			return false;
		}
		recording = true;
		return true;
	}

	/** Stops recording; returns false when no recording is active. */
	public boolean stop() {
		if (!recording) {
			return false;
		}
		recording = false;
		return true;
	}
}
