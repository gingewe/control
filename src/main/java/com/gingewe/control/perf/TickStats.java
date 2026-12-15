package com.gingewe.control.perf;

import java.util.Arrays;

/** Client tick timing from a bounded sample window. */
public record TickStats(int samples, double avgMs, double p95Ms, double maxMs) {
	public static TickStats empty() {
		return new TickStats(0, 0, 0, 0);
	}

	public static TickStats from(SampleBuffer buffer) {
		if (buffer == null || buffer.size() == 0) {
			return empty();
		}
		return from(buffer.toArray());
	}

	public static TickStats from(long[] samples) {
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
		double p95 = sorted[FrameStats.percentileIndex(n, 95)];
		double max = sorted[n - 1];
		return new TickStats(n, (sum / (double) n) / 1_000_000.0, p95 / 1_000_000.0, max / 1_000_000.0);
	}
}
