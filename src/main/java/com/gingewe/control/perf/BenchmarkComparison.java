package com.gingewe.control.perf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Before/after comparison of two manual sessions. Describes differences only. */
public final class BenchmarkComparison {
	public record Row(String metric, double before, double after, double delta, boolean higherIsBetter, String unit) {
		public boolean improved() {
			return higherIsBetter ? delta > 0 : delta < 0;
		}

		public String beforeText() {
			return format(before, unit);
		}

		public String afterText() {
			return format(after, unit);
		}

		public String deltaText() {
			String sign = delta > 0 ? "+" : "";
			return sign + format(delta, unit);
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
		add(rows, "Average FPS", before.avgFps, after.avgFps, true, "fps");
		add(rows, "1% low FPS", before.low1Fps, after.low1Fps, true, "fps");
		add(rows, "5% low FPS", before.low5Fps, after.low5Fps, true, "fps");
		add(rows, "Mean frame", before.meanFrameMs, after.meanFrameMs, false, "ms");
		add(rows, "95th percentile frame", before.p95FrameMs, after.p95FrameMs, false, "ms");
		add(rows, "Spike rate", spikeRatePerMinute(before), spikeRatePerMinute(after), false, "permin");
		add(rows, "Average tick", before.avgTickMs, after.avgTickMs, false, "ms");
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
