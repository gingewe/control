package com.gingewe.control.perf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Before/after comparison of two manual sessions. Describes differences only. */
public final class BenchmarkComparison {
	public record Row(String metric, double before, double after, double delta, boolean higherIsBetter, String unit) {
		/** True when the difference survives display rounding. */
		public boolean changed() {
			return displayDelta() != 0.0;
		}

		public boolean improved() {
			double difference = displayDelta();
			return higherIsBetter ? difference > 0.0 : difference < 0.0;
		}

		public String beforeText() {
			return format(displayValue(before), unit);
		}

		public String afterText() {
			return format(displayValue(after), unit);
		}

		public String deltaText() {
			double difference = displayDelta();
			if (difference == 0.0) {
				return format(0.0, unit);
			}
			String sign = difference > 0.0 ? "+" : "";
			return sign + format(difference, unit);
		}

		private double displayValue(double value) {
			if (!Double.isFinite(value)) {
				return 0.0;
			}
			return switch (unit) {
				case "fps", "permin" -> Math.round(value * 10.0) / 10.0;
				case "ms" -> Math.round(value * 100.0) / 100.0;
				default -> Math.round(value);
			};
		}

		/** Delta based on displayed values so the table stays self-consistent. */
		private double displayDelta() {
			double difference = displayValue(after) - displayValue(before);
			return Math.abs(difference) < 1.0e-9 ? 0.0 : difference;
		}

		private static String format(double value, String unit) {
			if ("fps".equals(unit)) {
				return String.format(Locale.ROOT, "%.1f fps", value);
			}
			if ("ms".equals(unit)) {
				return String.format(Locale.ROOT, "%.2f ms", value);
			}
			if ("permin".equals(unit)) {
				return String.format(Locale.ROOT, "%.1f /min", value);
			}
			return String.format(Locale.ROOT, "%.0f", value);
		}
	}

	private BenchmarkComparison() {
	}

	public static List<Row> compare(BenchmarkSession before, BenchmarkSession after) {
		if (before == null || after == null) {
			return List.of();
		}
		List<Row> rows = new ArrayList<>();
		add(rows, "Avg FPS", before.avgFps, after.avgFps, true, "fps");
		add(rows, "1% low FPS", before.low1Fps, after.low1Fps, true, "fps");
		add(rows, "5% low FPS", before.low5Fps, after.low5Fps, true, "fps");
		add(rows, "Mean frame", before.meanFrameMs, after.meanFrameMs, false, "ms");
		add(rows, "95th pct", before.p95FrameMs, after.p95FrameMs, false, "ms");
		add(rows, "Spike rate", spikeRatePerMinute(before), spikeRatePerMinute(after), false, "permin");
		add(rows, "Avg tick", before.avgTickMs, after.avgTickMs, false, "ms");
		return List.copyOf(rows);
	}

	/** Spikes per minute, so sessions with different windows can be compared honestly. */
	static double spikeRatePerMinute(BenchmarkSession session) {
		if (session == null || !(session.windowSeconds > 0.0) || session.spikes <= 0) {
			return 0.0;
		}
		return session.spikes * 60.0 / session.windowSeconds;
	}

	private static void add(List<Row> rows, String metric, double before, double after, boolean higherIsBetter, String unit) {
		rows.add(new Row(metric, before, after, after - before, higherIsBetter, unit));
	}
}
