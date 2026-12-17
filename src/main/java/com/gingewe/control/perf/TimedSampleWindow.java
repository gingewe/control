package com.gingewe.control.perf;

import java.util.Arrays;

/**
 * Bounded, time-based window of recent frame samples for the live cards.
 * Samples older than {@link #WINDOW_SECONDS} relative to the newest sample are
 * ignored, so the window can cover up to 10 s at low and moderate FPS. A fixed
 * maximum sample count keeps memory and statistics work bounded; above about
 * 819 FPS the cap shortens the retained coverage (for example ~1.6 s at
 * ~5000 FPS). Allocation-free while sampling; only {@link #toArray()} allocates.
 */
public final class TimedSampleWindow {
	public static final double WINDOW_SECONDS = 10.0;
	public static final long WINDOW_NANOS = (long) (WINDOW_SECONDS * 1_000_000_000.0);
	public static final int MAX_SAMPLES = 8192;

	private final long[] times = new long[MAX_SAMPLES];
	private final long[] values = new long[MAX_SAMPLES];
	private int head;
	private int size;
	private long dropped;
	private long latestNanos = -1L;

	public void add(long nowNanos, long sampleNanos) {
		if (sampleNanos <= 0L) {
			return;
		}
		times[head] = nowNanos;
		values[head] = sampleNanos;
		head = (head + 1) % MAX_SAMPLES;
		if (size < MAX_SAMPLES) {
			size++;
		} else {
			dropped++;
		}
		if (nowNanos > latestNanos) {
			latestNanos = nowNanos;
		}
	}

	public void clear() {
		head = 0;
		size = 0;
		dropped = 0L;
		latestNanos = -1L;
	}

	public int size() {
		return size;
	}

	public int capacity() {
		return MAX_SAMPLES;
	}

	public long dropped() {
		return dropped;
	}

	public long latestNanos() {
		return latestNanos;
	}

	public static double windowSeconds() {
		return WINDOW_SECONDS;
	}

	private long cutoffNanos() {
		return latestNanos - WINDOW_NANOS;
	}

	/** Number of buffered samples inside the time window. */
	public int recentCount() {
		if (size == 0 || latestNanos < 0L) {
			return 0;
		}
		long cutoff = cutoffNanos();
		int start = size == MAX_SAMPLES ? head : 0;
		int count = 0;
		for (int i = 0; i < size; i++) {
			int index = (start + i) % MAX_SAMPLES;
			if (times[index] >= cutoff) {
				count++;
			}
		}
		return count;
	}

	/** Copies samples inside the time window oldest-to-newest into {@code dest}. */
	public int copyRecent(long[] dest) {
		if (dest == null || size == 0 || latestNanos < 0L) {
			return 0;
		}
		long cutoff = cutoffNanos();
		int start = size == MAX_SAMPLES ? head : 0;
		int count = 0;
		for (int i = 0; i < size && count < dest.length; i++) {
			int index = (start + i) % MAX_SAMPLES;
			if (times[index] >= cutoff) {
				dest[count++] = values[index];
			}
		}
		return count;
	}

	/** Returns a copy of the samples inside the time window, oldest first. */
	public long[] toArray() {
		if (size == 0 || latestNanos < 0L) {
			return new long[0];
		}
		long cutoff = cutoffNanos();
		int start = size == MAX_SAMPLES ? head : 0;
		long[] copy = new long[size];
		int count = 0;
		for (int i = 0; i < size; i++) {
			int index = (start + i) % MAX_SAMPLES;
			if (times[index] >= cutoff) {
				copy[count++] = values[index];
			}
		}
		return count == copy.length ? copy : Arrays.copyOf(copy, count);
	}
}
