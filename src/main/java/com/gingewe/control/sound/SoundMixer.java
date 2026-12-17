package com.gingewe.control.sound;

/**
 * Pure helpers for the sound channel mixer. Values match vanilla sound
 * sliders: 0.0 to 1.0 in 5% steps.
 */
public final class SoundMixer {
	public static final double STEP = 0.05;
	private static final int STEP_COUNT = 20;

	private SoundMixer() {
	}

	public static double clamp(double value) {
		if (!Double.isFinite(value)) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(1.0, value));
	}

	/** Moves one 5% slider step up (+1) or down (-1) and clamps to 0..1. */
	public static double step(double value, int direction) {
		long current = Math.round(clamp(value) / STEP);
		long next = Math.max(0L, Math.min(STEP_COUNT, current + Integer.signum(direction)));
		return next / (double) STEP_COUNT;
	}

	public static int percent(double value) {
		return (int) Math.round(clamp(value) * 100.0);
	}

	public static String percentText(double value) {
		return percent(value) + "%";
	}

	/** Effective volume follows vanilla: non-master channels also multiply by master. */
	public static double effective(double channelValue, double masterValue, boolean master) {
		double channel = clamp(channelValue);
		return master ? channel : channel * clamp(masterValue);
	}
}
