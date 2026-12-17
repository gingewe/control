package com.gingewe.control.perf;

import java.util.Arrays;

/**
 * Frame-time statistics from a bounded sample window.
 * Low percentile FPS = 1e9 / nearest-rank frame-time percentile (low 1% uses p99, low 5% uses p95).
 * A spike is a frame longer than max(2 x median, 33.34 ms).
 */
public record FrameStats(int samples, double windowSeconds, double avgFps, double low1Fps, double low5Fps,
		double meanFrameMs, double medianFrameMs, double p95FrameMs, double p99FrameMs, double maxFrameMs, int spikes) {
	public static FrameStats empty() {
		return new FrameStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
	}

	public static FrameStats from(SampleBuffer buffer) {
		if (buffer == null || buffer.size() == 0) {
			return empty();
		}
		return from(buffer.toArray());
	}

	public static FrameStats from(TimedSampleWindow window) {
		if (window == null) {
			return empty();
		}
		long[] samples = window.toArray();
		return samples.length == 0 ? empty() : from(samples);
	}

	public static FrameStats from(long[] samples) {
		if (samples == null || samples.length == 0) {
			return empty();
		}
		long[] sorted = Arrays.copyOf(samples, samples.length);
		Arrays.sort(sorted);
		int n = sorted.length;
		long sum = 0L;
		for (long sample : sorted) {
			sum += sample;
		}
		double meanNanos = (double) sum / n;
		double median = sorted[n / 2];
		double p95 = sorted[percentileIndex(n, 95)];
		double p99 = sorted[percentileIndex(n, 99)];
		double max = sorted[n - 1];
		long spikeThreshold = Math.max((long) (median * 2.0), 33_333_333L);
		int spikes = 0;
		for (long sample : sorted) {
			if (sample > spikeThreshold) {
				spikes++;
			}
		}
		double meanMs = meanNanos / 1_000_000.0;
		return new FrameStats(
				n,
				sum / 1_000_000_000.0,
				meanNanos > 0 ? 1_000_000_000.0 / meanNanos : 0,
				p99 > 0 ? 1_000_000_000.0 / p99 : 0,
				p95 > 0 ? 1_000_000_000.0 / p95 : 0,
				meanMs,
				median / 1_000_000.0,
				p95 / 1_000_000.0,
				p99 / 1_000_000.0,
				max / 1_000_000.0,
				spikes);
	}

	/** Nearest-rank percentile index for sorted ascending data (1..100). */
	static int percentileIndex(int size, int percentile) {
		int rank = (int) Math.ceil((percentile / 100.0) * size);
		return Math.max(0, Math.min(size - 1, rank - 1));
	}
}
