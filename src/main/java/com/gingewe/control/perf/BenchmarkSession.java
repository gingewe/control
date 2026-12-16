package com.gingewe.control.perf;

/**
 * One manual benchmark window. Values are measured locally and stored as plain aggregates.
 */
public final class BenchmarkSession {
	public String label = "";
	public long createdAtMillis;
	public int samples;
	/** Active recorded time (sum of frame intervals); paused time is excluded. */
	public double windowSeconds;
	/** Wall-clock time from start to stop, including paused time. */
	public double elapsedSeconds;
	public double avgFps;
	public double low1Fps;
	public double low5Fps;
	public double meanFrameMs;
	public double medianFrameMs;
	public double p95FrameMs;
	public double maxFrameMs;
	public int spikes;
	public double avgTickMs;
	public double p95TickMs;
	public long usedMemoryMb;
	public long maxMemoryMb;

	public BenchmarkSession() {
	}

	public BenchmarkSession(String label, long createdAtMillis, int samples, double windowSeconds, double avgFps,
			double low1Fps, double low5Fps, double meanFrameMs, double medianFrameMs, double p95FrameMs, double maxFrameMs, int spikes,
			double avgTickMs, double p95TickMs, long usedMemoryMb, long maxMemoryMb) {
		this(label, createdAtMillis, samples, windowSeconds, windowSeconds, avgFps, low1Fps, low5Fps, meanFrameMs,
				medianFrameMs, p95FrameMs, maxFrameMs, spikes, avgTickMs, p95TickMs, usedMemoryMb, maxMemoryMb);
	}

	public BenchmarkSession(String label, long createdAtMillis, int samples, double windowSeconds, double elapsedSeconds,
			double avgFps, double low1Fps, double low5Fps, double meanFrameMs, double medianFrameMs, double p95FrameMs,
			double maxFrameMs, int spikes, double avgTickMs, double p95TickMs, long usedMemoryMb, long maxMemoryMb) {
		this.label = label;
		this.createdAtMillis = createdAtMillis;
		this.samples = samples;
		this.windowSeconds = windowSeconds;
		this.elapsedSeconds = elapsedSeconds;
		this.avgFps = avgFps;
		this.low1Fps = low1Fps;
		this.low5Fps = low5Fps;
		this.meanFrameMs = meanFrameMs;
		this.medianFrameMs = medianFrameMs;
		this.p95FrameMs = p95FrameMs;
		this.maxFrameMs = maxFrameMs;
		this.spikes = spikes;
		this.avgTickMs = avgTickMs;
		this.p95TickMs = p95TickMs;
		this.usedMemoryMb = usedMemoryMb;
		this.maxMemoryMb = maxMemoryMb;
	}

	public static BenchmarkSession from(String label, long createdAtMillis, FrameStats frames, TickStats ticks,
			long usedMemoryMb, long maxMemoryMb) {
		return from(label, createdAtMillis, frames, ticks, Double.NaN, usedMemoryMb, maxMemoryMb);
	}

	public static BenchmarkSession from(String label, long createdAtMillis, FrameStats frames, TickStats ticks,
			double elapsedSeconds, long usedMemoryMb, long maxMemoryMb) {
		FrameStats safeFrames = frames == null ? FrameStats.empty() : frames;
		TickStats safeTicks = ticks == null ? TickStats.empty() : ticks;
		double elapsed = Double.isFinite(elapsedSeconds) && elapsedSeconds > 0.0
				? elapsedSeconds : finite(safeFrames.windowSeconds());
		BenchmarkSession session = new BenchmarkSession(
				cleanLabel(label),
				Math.max(0L, createdAtMillis),
				Math.max(0, safeFrames.samples()),
				finite(safeFrames.windowSeconds()),
				finite(elapsed),
				finite(safeFrames.avgFps()),
				finite(safeFrames.low1Fps()),
				finite(safeFrames.low5Fps()),
				finite(safeFrames.meanFrameMs()),
				finite(safeFrames.medianFrameMs()),
				finite(safeFrames.p95FrameMs()),
				finite(safeFrames.maxFrameMs()),
				Math.max(0, safeFrames.spikes()),
				finite(safeTicks.avgMs()),
				finite(safeTicks.p95Ms()),
				Math.max(0L, usedMemoryMb),
				Math.max(0L, maxMemoryMb));
		return session;
	}

	public boolean sanitize() {
		boolean changed = false;
		String clean = cleanLabel(label);
		if (!clean.equals(label)) {
			label = clean;
			changed = true;
		}
		if (createdAtMillis < 0) {
			createdAtMillis = 0;
			changed = true;
		}
		if (samples < 0) {
			samples = 0;
			changed = true;
		}
		if (!Double.isFinite(avgFps) || avgFps < 0) {
			avgFps = 0;
			changed = true;
		}
		if (!Double.isFinite(low1Fps) || low1Fps < 0) {
			low1Fps = 0;
			changed = true;
		}
		if (!Double.isFinite(low5Fps) || low5Fps < 0) {
			low5Fps = 0;
			changed = true;
		}
		if (!Double.isFinite(meanFrameMs) || meanFrameMs < 0) {
			meanFrameMs = 0;
			changed = true;
		}
		if (!Double.isFinite(medianFrameMs) || medianFrameMs < 0) {
			medianFrameMs = 0;
			changed = true;
		}
		if (!Double.isFinite(p95FrameMs) || p95FrameMs < 0) {
			p95FrameMs = 0;
			changed = true;
		}
		if (!Double.isFinite(maxFrameMs) || maxFrameMs < 0) {
			maxFrameMs = 0;
			changed = true;
		}
		if (!Double.isFinite(windowSeconds) || windowSeconds < 0) {
			windowSeconds = 0;
			changed = true;
		}
		if (!Double.isFinite(elapsedSeconds) || elapsedSeconds < 0) {
			elapsedSeconds = windowSeconds;
			changed = true;
		} else if (elapsedSeconds < windowSeconds) {
			elapsedSeconds = windowSeconds;
			changed = true;
		}
		if (spikes < 0) {
			spikes = 0;
			changed = true;
		}
		if (!Double.isFinite(avgTickMs) || avgTickMs < 0) {
			avgTickMs = 0;
			changed = true;
		}
		if (!Double.isFinite(p95TickMs) || p95TickMs < 0) {
			p95TickMs = 0;
			changed = true;
		}
		if (usedMemoryMb < 0) {
			usedMemoryMb = 0;
			changed = true;
		}
		if (maxMemoryMb < 0) {
			maxMemoryMb = 0;
			changed = true;
		}
		return changed;
	}

	private static String cleanLabel(String value) {
		if (value == null) {
			return "Session";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		if (cleaned.isEmpty()) {
			return "Session";
		}
		return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
	}

	private static double finite(double value) {
		return Double.isFinite(value) && value > 0 ? value : 0;
	}
}
