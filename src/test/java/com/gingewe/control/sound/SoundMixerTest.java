package com.gingewe.control.sound;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SoundMixerTest {
	@Test
	void stepsInFivePercentIncrementsAndClamps() {
		assertEquals(0.95, SoundMixer.step(1.0, -1), 1e-9);
		assertEquals(0.90, SoundMixer.step(0.95, -1), 1e-9);
		assertEquals(1.0, SoundMixer.step(1.0, 1), 1e-9);
		assertEquals(0.05, SoundMixer.step(0.0, 1), 1e-9);
		assertEquals(0.0, SoundMixer.step(0.0, -1), 1e-9);
		assertEquals(1.0, SoundMixer.step(0.97, 1), 1e-9);
		assertEquals(0.90, SoundMixer.step(0.97, -1), 1e-9);
		assertEquals(0.05, SoundMixer.step(Double.NaN, 1), 1e-9);
		assertEquals(0.05, SoundMixer.step(-1.0, 1), 1e-9);
		assertEquals(1.0, SoundMixer.step(2.0, 1), 1e-9);
	}

	@Test
	void percentRoundTripsAndClamps() {
		assertEquals(95, SoundMixer.percent(0.95));
		assertEquals(5, SoundMixer.percent(0.054));
		assertEquals(100, SoundMixer.percent(1.2));
		assertEquals(0, SoundMixer.percent(-0.1));
		assertEquals(0, SoundMixer.percent(Double.NaN));
		assertEquals("95%", SoundMixer.percentText(0.95));
	}

	@Test
	void effectiveVolumeMatchesVanilla() {
		assertEquals(0.4, SoundMixer.effective(0.5, 0.8, false), 1e-9);
		assertEquals(0.5, SoundMixer.effective(0.5, 0.8, true), 1e-9);
		assertEquals(0.0, SoundMixer.effective(1.0, 0.0, false), 1e-9);
		assertEquals(0.0, SoundMixer.effective(Double.NaN, 1.0, false), 1e-9);
		assertEquals(0.5, SoundMixer.effective(0.5, Double.NaN, true), 1e-9);
	}

	@Test
	void clampHandlesBoundsAndNonFiniteValues() {
		assertEquals(0.0, SoundMixer.clamp(-1.0), 1e-9);
		assertEquals(1.0, SoundMixer.clamp(2.0), 1e-9);
		assertEquals(0.25, SoundMixer.clamp(0.25), 1e-9);
		assertEquals(0.0, SoundMixer.clamp(Double.NaN), 1e-9);
		assertEquals(0.0, SoundMixer.clamp(Double.POSITIVE_INFINITY), 1e-9);
	}
}
