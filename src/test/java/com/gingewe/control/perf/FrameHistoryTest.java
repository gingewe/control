package com.gingewe.control.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FrameHistoryTest {
	@Test
	void highFpsIsAggregatedIntoBoundedTimeBuckets() {
		FrameHistory history = new FrameHistory();
		long start = 100_000_000_000L;
		long frameNanos = 714_285L; // ~1400 FPS
		long frames = 0;
		for (long now = start; now < start + 20_000_000_000L; now += frameNanos) {
			history.add(now, frameNanos);
			frames++;
		}
		assertTrue(frames > 20_000, "simulated high-FPS session has many frames");
		assertEquals(FrameHistory.BUCKET_COUNT, history.copyMax(new long[FrameHistory.BUCKET_COUNT],
				FrameHistory.BUCKET_COUNT));
		long[] buckets = new long[FrameHistory.BUCKET_COUNT];
		int count = history.copyMax(buckets, buckets.length);
		assertEquals(FrameHistory.BUCKET_COUNT, count);
		int filled = 0;
		for (long bucket : buckets) {
			if (bucket > 0L) {
				filled++;
				assertEquals(frameNanos, bucket);
			}
		}
		assertEquals(FrameHistory.BUCKET_COUNT, filled);
		assertEquals(15.0, FrameHistory.windowSeconds(), 0.0001);
	}

	@Test
	void worstFramePerBucketAndStaleExpiredBuckets() {
		FrameHistory history = new FrameHistory();
		long start = 1_000_000_000L;
		history.add(start, 5_000_000L);
		history.add(start + 100_000_000L, 25_000_000L);
		history.add(start + 200_000_000L, 8_000_000L);
		long[] buckets = new long[FrameHistory.BUCKET_COUNT];
		int count = history.copyMax(buckets, buckets.length);
		assertEquals(FrameHistory.BUCKET_COUNT, count);
		assertEquals(25_000_000L, buckets[buckets.length - 1]);

		history.add(start + 60 * FrameHistory.BUCKET_NANOS, 10_000_000L);
		count = history.copyMax(buckets, buckets.length);
		assertEquals(FrameHistory.BUCKET_COUNT, count);
		assertEquals(0L, buckets[buckets.length - 2], "bucket older than the 15 s window is expired");
		assertEquals(10_000_000L, buckets[buckets.length - 1]);
	}

	@Test
	void clearAndEmptyHistoryReturnNoSamples() {
		FrameHistory history = new FrameHistory();
		long[] buckets = new long[FrameHistory.BUCKET_COUNT];
		assertEquals(0, history.copyMax(buckets, buckets.length));
		history.add(1_000_000L, 16_000_000L);
		assertTrue(history.copyMax(buckets, buckets.length) > 0);
		history.clear();
		assertEquals(0, history.copyMax(buckets, buckets.length));
		history.add(1_000_000L, 0L);
		assertEquals(-1L, history.latestTick());
	}
}
