package com.gingewe.control.perf;

import java.util.Arrays;

/**
 * Bounded, time-based frame-time history for the live graph. A fixed ring of
 * 60 buckets of 250 ms keeps the last 15 seconds regardless of FPS. At very
 * high FPS many frames aggregate into one bucket (the worst frame is kept so
 * spikes stay visible); memory is fixed and there are no per-frame allocations.
 */
public final class FrameHistory {
	public static final int BUCKET_COUNT = 60;
	public static final long BUCKET_NANOS = 250_000_000L;
	public static final double WINDOW_SECONDS = BUCKET_COUNT * BUCKET_NANOS / 1_000_000_000.0;

	private final long[] bucketTicks = new long[BUCKET_COUNT];
	private final long[] bucketMaxNanos = new long[BUCKET_COUNT];
	private long latestTick = -1L;

	public FrameHistory() {
		clear();
	}

	public void clear() {
		Arrays.fill(bucketTicks, Long.MIN_VALUE);
		Arrays.fill(bucketMaxNanos, 0L);
		latestTick = -1L;
	}

	/** Adds one frame sample stamped with its ending monotonic time. */
	public void add(long nowNanos, long sampleNanos) {
		if (sampleNanos <= 0L) {
			return;
		}
		long tick = Math.floorDiv(nowNanos, BUCKET_NANOS);
		int index = (int) Math.floorMod(tick, (long) BUCKET_COUNT);
		if (bucketTicks[index] != tick) {
			bucketTicks[index] = tick;
			bucketMaxNanos[index] = 0L;
		}
		if (sampleNanos > bucketMaxNanos[index]) {
			bucketMaxNanos[index] = sampleNanos;
		}
		if (tick > latestTick) {
			latestTick = tick;
		}
	}

	public long latestTick() {
		return latestTick;
	}

	public static double windowSeconds() {
		return WINDOW_SECONDS;
	}

	/**
	 * Copies the newest buckets oldest-to-newest into {@code dest}. Empty or
	 * expired buckets are written as zero so the graph keeps a stable time axis.
	 * Returns the number of bucket slots written, or zero before any sample.
	 */
	public int copyMax(long[] dest, int max) {
		if (dest == null || max <= 0 || latestTick < 0L) {
			return 0;
		}
		int count = Math.min(Math.min(BUCKET_COUNT, max), dest.length);
		long startTick = latestTick - count + 1L;
		for (int i = 0; i < count; i++) {
			long tick = startTick + i;
			int index = (int) Math.floorMod(tick, (long) BUCKET_COUNT);
			dest[i] = bucketTicks[index] == tick ? bucketMaxNanos[index] : 0L;
		}
		return count;
	}
}
