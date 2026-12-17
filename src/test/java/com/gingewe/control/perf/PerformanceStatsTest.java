package com.gingewe.control.perf;

import com.gingewe.control.config.ConfigStore;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceStatsTest {
	@TempDir
	Path tempDir;

	@Test
	void frameStatsUseNearestRankPercentilesAndDefineSpikes() {
		long ms = 1_000_000L;
		long[] samples = {
				10 * ms, 20 * ms, 10 * ms, 10 * ms, 10 * ms, 10 * ms, 10 * ms, 10 * ms, 10 * ms, 100 * ms
		};
		FrameStats stats = FrameStats.from(samples);
		assertEquals(10, stats.samples());
		assertEquals(20.0, stats.meanFrameMs(), 0.001);
		assertEquals(10.0, stats.medianFrameMs(), 0.001);
		assertEquals(100.0, stats.p99FrameMs(), 0.001);
		assertEquals(100.0, stats.p95FrameMs(), 0.001);
		assertEquals(100.0, stats.maxFrameMs(), 0.001);
		assertEquals(50.0, stats.avgFps(), 0.001);
		assertEquals(10.0, stats.low1Fps(), 0.001);
		assertEquals(1, stats.spikes(), "only the 100 ms frame exceeds max(2 x median, 33.34 ms)");
		assertEquals(0.2, stats.windowSeconds(), 0.001);
	}

	@Test
	void ringBufferKeepsNewestValuesWithoutAllocating() {
		SampleBuffer buffer = new SampleBuffer(3);
		buffer.add(1);
		buffer.add(2);
		buffer.add(3);
		buffer.add(4);
		assertEquals(3, buffer.size());
		assertEquals(1, buffer.dropped());
		assertArrayEquals(new long[]{2, 3, 4}, buffer.toArray());
		long[] copy = new long[3];
		assertEquals(3, buffer.copyChronological(copy, 0, 3));
		assertArrayEquals(new long[]{2, 3, 4}, copy);
		buffer.add(-5);
		assertEquals(3, buffer.size(), "non-positive samples are ignored");
		buffer.clear();
		assertEquals(0, buffer.size());
	}

	@Test
	void tickStatsAndComparisonDescribeDifferencesWithoutCausality() {
		TickStats ticks = TickStats.from(new long[]{1_000_000L, 2_000_000L, 10_000_000L});
		assertEquals(3, ticks.samples());
		assertEquals(4.333, ticks.avgMs(), 0.001);
		assertEquals(10.0, ticks.p95Ms(), 0.001);
		assertEquals(10.0, ticks.maxMs(), 0.001);

		BenchmarkSession before = BenchmarkSession.from("Before", 1000L,
				FrameStats.from(new long[]{16_666_667L, 20_000_000L, 60_000_000L}), ticks, 512, 2048);
		BenchmarkSession after = BenchmarkSession.from("After", 2000L,
				FrameStats.from(new long[]{15_000_000L, 16_000_000L, 20_000_000L}), ticks, 500, 2048);
		List<BenchmarkComparison.Row> rows = BenchmarkComparison.compare(before, after);
		assertFalse(rows.isEmpty());
		BenchmarkComparison.Row avg = rows.stream().filter(row -> row.metric().equals("Avg FPS")).findFirst().orElseThrow();
		assertTrue(avg.after() > avg.before());
		assertTrue(avg.improved());
		assertTrue(avg.deltaText().startsWith("+"));
		BenchmarkComparison.Row spikes = rows.stream().filter(row -> row.metric().equals("Spike rate")).findFirst().orElseThrow();
		assertTrue(spikes.beforeText().endsWith("/min"));
		assertTrue(spikes.improved());
	}

	@Test
	void spikeRateNormalizesBySessionWindowLength() {
		BenchmarkSession shortWindow = new BenchmarkSession();
		shortWindow.windowSeconds = 10.0;
		shortWindow.spikes = 4;
		BenchmarkSession longWindow = new BenchmarkSession();
		longWindow.windowSeconds = 20.0;
		longWindow.spikes = 4;
		BenchmarkComparison.Row row = BenchmarkComparison.compare(shortWindow, longWindow).stream()
				.filter(candidate -> candidate.metric().equals("Spike rate")).findFirst().orElseThrow();
		assertEquals(24.0, row.before(), 0.001);
		assertEquals(12.0, row.after(), 0.001);
		assertTrue(row.improved(), "same spike count over a longer window is a lower spike rate");
		assertEquals("24.0 /min", row.beforeText());
		assertEquals("-12.0 /min", row.deltaText());

		BenchmarkSession emptyWindow = new BenchmarkSession();
		assertEquals(0.0, BenchmarkComparison.spikeRatePerMinute(emptyWindow), 0.001);
	}

	@Test
	void comparisonDeltasMatchDisplayedRounding() {
		BenchmarkSession before = new BenchmarkSession();
		before.avgFps = 60.04;
		before.meanFrameMs = 16.664;
		BenchmarkSession after = new BenchmarkSession();
		after.avgFps = 60.03;
		after.meanFrameMs = 16.664;
		List<BenchmarkComparison.Row> rows = BenchmarkComparison.compare(before, after);
		BenchmarkComparison.Row avg = rows.stream().filter(row -> row.metric().equals("Avg FPS")).findFirst().orElseThrow();
		assertEquals("60.0 fps", avg.beforeText());
		assertEquals("60.0 fps", avg.afterText());
		assertEquals("0.0 fps", avg.deltaText());
		assertFalse(avg.changed(), "values that display identically are not a change");
		assertFalse(avg.improved());
		BenchmarkComparison.Row mean = rows.stream().filter(row -> row.metric().equals("Mean frame")).findFirst().orElseThrow();
		assertEquals("16.66 ms", mean.beforeText());
		assertEquals("16.66 ms", mean.afterText());
		assertEquals("0.00 ms", mean.deltaText());
		assertFalse(mean.changed());
		BenchmarkSession worse = new BenchmarkSession();
		worse.avgFps = 59.94;
		BenchmarkComparison.Row delta = BenchmarkComparison.compare(before, worse).stream()
				.filter(row -> row.metric().equals("Avg FPS")).findFirst().orElseThrow();
		assertEquals("60.0 fps", delta.beforeText());
		assertEquals("59.9 fps", delta.afterText());
		assertEquals("-0.1 fps", delta.deltaText());
		assertTrue(delta.changed());
		assertFalse(delta.improved());
	}

	@Test
	void exportIsLocalAggregateJsonWithoutPrivateFields() {
		BenchmarkSession session = BenchmarkSession.from("Test", 1000L,
				FrameStats.from(new long[]{16_666_667L, 16_666_667L, 40_000_000L}), TickStats.empty(), 256, 2048);
		String json = PerformanceExport.toJson("0.2.0-alpha", "1.21.11", "0.20.1",
				Map.of("rendererBackend", "OpenGL", "renderer", "Test GPU"), List.of("Sodium 0.8.15"),
				FrameStats.from(new long[]{16_666_667L}), TickStats.empty(), List.of(session), 512, 2048);
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		assertEquals("0.2.0-alpha", root.get("control").getAsString());
		assertTrue(root.get("privacyNote").getAsString().contains("No player"));
		assertEquals(1, root.getAsJsonArray("sessions").size());
		assertFalse(json.toLowerCase().contains("accesstoken"));
		assertFalse(json.toLowerCase().contains("serveraddress"));
		assertFalse(json.contains("C:\\\\"));
	}

	@Test
	void sessionStoreRoundTripsAndBoundsList() throws Exception {
		Path file = tempDir.resolve("sessions.json");
		List<BenchmarkSession> sessions = new ArrayList<>();
		for (int i = 0; i < 15; i++) {
			sessions.add(BenchmarkSession.from("S" + i, i, FrameStats.empty(), TickStats.empty(), 0, 1));
		}
		assertTrue(SessionStore.save(file, sessions));
		List<BenchmarkSession> loaded = SessionStore.load(file);
		assertEquals(SessionStore.MAX_SESSIONS, loaded.size());
		assertEquals("S3", loaded.get(0).label);
		assertEquals("S14", loaded.get(loaded.size() - 1).label);
		assertFalse(Files.exists(tempDir.resolve("sessions.json.tmp")));
		Files.writeString(file, "not json");
		assertTrue(SessionStore.load(file).isEmpty());
	}

	@Test
	void sessionStoreLoadKeepsTheNewestTwelveSessions() throws Exception {
		Path file = tempDir.resolve("oversized-sessions.json");
		List<BenchmarkSession> sessions = new ArrayList<>();
		for (int i = 0; i < 15; i++) {
			sessions.add(BenchmarkSession.from("S" + i, i, FrameStats.empty(), TickStats.empty(), 0, 1));
		}
		Files.writeString(file, ConfigStore.GSON.toJson(sessions));
		List<BenchmarkSession> loaded = SessionStore.load(file);
		assertEquals(SessionStore.MAX_SESSIONS, loaded.size());
		assertEquals("S3", loaded.get(0).label);
		assertEquals("S14", loaded.get(loaded.size() - 1).label);
	}
}
