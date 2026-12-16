package com.gingewe.control.perf;

import java.util.Arrays;

/**
 * Streaming session statistics with bounded memory. Every sample is counted,
 * summed and bucketed into a fixed histogram so a full benchmark recording can
 * be summarized accurately without keeping every sample in memory.
 *
 * Frame samples use 1 microsecond buckets up to 100 ms and 100 microsecond
 * buckets from 100 ms to 1 s. Samples outside (0, 1 s] are ignored, matching
 * the live sampler's hang guard.
 */
public final class SampleAccumulator {
	public static final long MAX_SAMPLE_NANOS = 1_000_000_000L;
	private static final long FINE_LIMIT_NANOS = 100_000_000L;
	private static final long FINE_BIN_NANOS = 1_000L;
	private static final int FINE_BINS = (int) (FINE_LIMIT_NANOS / FINE_BIN_NANOS);
	private static final long COARSE_BIN_NANOS = 100_000L;
	private static final int COARSE_BINS = (int) ((MAX_SAMPLE_NANOS - FINE_LIMIT_NANOS) / COARSE_BIN_NANOS);
	private static final int TOTAL_BINS = FINE_BINS + COARSE_BINS;

	private final int[] counts = new int[TOTAL_BINS];
	private long samples;
	private long sumNanos;
	private long maxNanos;

	public void add(long nanos) {
		if (nanos <= 0L || nanos > MAX_SAMPLE_NANOS) {
			return;
		}
		int bin = binIndex(nanos);
		if (counts[bin] != Integer.MAX_VALUE) {
			counts[bin]++;
		}
		samples++;
		sumNanos += nanos;
		if (nanos > maxNanos) {
			maxNanos = nanos;
		}
	}

	public void clear() {
		Arrays.fill(counts, 0);
		samples = 0L;
		sumNanos = 0L;
		maxNanos = 0L;
	}

	public long samples() {
		return samples;
	}

	public long sumNanos() {
		return sumNanos;
	}

	public long maxNanos() {
		return maxNanos;
	}

	public double elapsedSeconds() {
		return sumNanos / 1_000_000_000.0;
	}

	public static int bucketCount() {
		return TOTAL_BINS;
	}

	public FrameStats frameStats() {
		if (samples == 0L) {
			return FrameStats.empty();
		}
		int n = (int) Math.min(Integer.MAX_VALUE, samples);
		double meanNanos = (double) sumNanos / samples;
		double median = valueAtSortedIndex(samples / 2);
		double p95 = valueAtSortedIndex(percentileIndex(samples, 95));
		double p99 = valueAtSortedIndex(percentileIndex(samples, 99));
		long spikeThreshold = Math.max((long) (median * 2.0), 33_333_333L);
		int spikes = countAbove(spikeThreshold);
		return new FrameStats(
				n,
				elapsedSeconds(),
				meanNanos > 0.0 ? 1_000_000_000.0 / meanNanos : 0.0,
				p99 > 0.0 ? 1_000_000_000.0 / p99 : 0.0,
				p95 > 0.0 ? 1_000_000_000.0 / p95 : 0.0,
				meanNanos / 1_000_000.0,
				median / 1_000_000.0,
				p95 / 1_000_000.0,
				p99 / 1_000_000.0,
				maxNanos / 1_000_000.0,
				spikes);
	}

	public TickStats tickStats() {
		if (samples == 0L) {
			return TickStats.empty();
		}
		int n = (int) Math.min(Integer.MAX_VALUE, samples);
		double meanNanos = (double) sumNanos / samples;
		double p95 = valueAtSortedIndex(percentileIndex(samples, 95));
		return new TickStats(n, meanNanos / 1_000_000.0, p95 / 1_000_000.0, maxNanos / 1_000_000.0);
	}

	private static long percentileIndex(long size, int percentile) {
		long rank = (long) Math.ceil((percentile / 100.0) * size);
		return Math.max(0L, Math.min(size - 1L, rank - 1L));
	}

	private long valueAtSortedIndex(long index) {
		long remaining = Math.max(0L, index);
		for (int bin = 0; bin < TOTAL_BINS; bin++) {
			int count = counts[bin];
			if (remaining < count) {
				return binLowNanos(bin);
			}
			remaining -= count;
		}
		return maxNanos;
	}

	private int countAbove(long thresholdNanos) {
		long above = 0L;
		for (int bin = 0; bin < TOTAL_BINS; bin++) {
			int count = counts[bin];
			if (count == 0) {
				continue;
			}
			long low = binLowNanos(bin);
			long high = binHighNanos(bin);
			if (high <= thresholdNanos) {
				continue;
			}
			if (low > thresholdNanos) {
				above += count;
			} else {
				long width = Math.max(1L, high - low);
				double fraction = (high - thresholdNanos) / (double) width;
				above += Math.round(count * fraction);
			}
		}
		return (int) Math.min(Integer.MAX_VALUE, above);
	}

	private static int binIndex(long nanos) {
		if (nanos < FINE_LIMIT_NANOS) {
			return Math.min(FINE_BINS - 1, (int) (nanos / FINE_BIN_NANOS));
		}
		int coarse = (int) ((nanos - FINE_LIMIT_NANOS) / COARSE_BIN_NANOS);
		return FINE_BINS + Math.min(COARSE_BINS - 1, Math.max(0, coarse));
	}

	private static long binLowNanos(int bin) {
		if (bin < FINE_BINS) {
			return bin * FINE_BIN_NANOS;
		}
		return FINE_LIMIT_NANOS + (long) (bin - FINE_BINS) * COARSE_BIN_NANOS;
	}

	private static long binHighNanos(int bin) {
		if (bin >= TOTAL_BINS - 1) {
			return MAX_SAMPLE_NANOS;
		}
		return binLowNanos(bin + 1);
	}
}
