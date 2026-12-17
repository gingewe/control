package com.gingewe.control.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimedSampleWindowTest {
	@Test
	void timeWindowCoversTenSecondsAtLowFps() {
		TimedSampleWindow window = new TimedSampleWindow();
		long frameNanos = 33_333_333L; // 30 FPS
		long start = 1_000_000_000L;
		for (long now = start; now <= start + 20_000_000_000L; now += frameNanos) {
			window.add(now, frameNanos);
		}
		int recent = window.recentCount();
		assertTrue(recent >= 299 && recent <= 302, "10 s at 30 FPS should keep about 300 samples, got " + recent);
		FrameStats stats = FrameStats.from(window);
		assertEquals(recent, stats.samples());
		assertEquals(30.0, stats.avgFps(), 0.5);
		assertEquals(10.0, stats.windowSeconds(), 0.1);
	}

	@Test
	void highFpsUsesTimeWindowAndStaysBounded() {
		TimedSampleWindow window = new TimedSampleWindow();
		long frameNanos = 500_000L; // 2000 FPS
		long start = 5_000_000_000L;
		long frames = 0;
		for (long now = start; now < start + 20_000_000_000L; now += frameNanos) {
			window.add(now, frameNanos);
			frames++;
		}
		assertTrue(frames > 39_000, "simulated high-FPS session has many frames");
		assertEquals(TimedSampleWindow.MAX_SAMPLES, window.capacity());
		assertEquals(TimedSampleWindow.MAX_SAMPLES, window.size());
		assertTrue(window.dropped() > 0, "ring stops growing at the memory bound");
		int recent = window.recentCount();
		assertEquals(TimedSampleWindow.MAX_SAMPLES, recent, "all retained samples are inside the 10 s window");
		assertTrue(recent > 600 * 10, "window covers far more than a fixed 600-frame ring at 2000 FPS");
		FrameStats stats = FrameStats.from(window);
		assertEquals(2000.0, stats.avgFps(), 1.0);
		assertTrue(stats.windowSeconds() < 10.0, "the frame-count cap shortens coverage above ~819 FPS");
		assertTrue(stats.windowSeconds() > 1.0, "the capped window still covers the retained ring");
	}

	@Test
	void oldSamplesExpireRelativeToLatestSample() {
		TimedSampleWindow window = new TimedSampleWindow();
		window.add(1_000_000_000L, 10_000_000L);
		window.add(13_000_000_000L, 20_000_000L);
		assertEquals(1, window.recentCount());
		long[] recent = window.toArray();
		assertArrayEquals(new long[]{20_000_000L}, recent);
	}

	@Test
	void clearAndInvalidSamplesResetWindow() {
		TimedSampleWindow window = new TimedSampleWindow();
		window.add(1_000_000L, 0L);
		window.add(2_000_000L, -5L);
		assertEquals(0, window.recentCount());
		assertEquals(-1L, window.latestNanos());
		assertArrayEquals(new long[0], window.toArray());
		window.add(3_000_000L, 16_000_000L);
		assertEquals(1, window.recentCount());
		window.clear();
		assertEquals(0, window.recentCount());
		assertEquals(0, window.size());
		assertEquals(-1L, window.latestNanos());
	}
}
