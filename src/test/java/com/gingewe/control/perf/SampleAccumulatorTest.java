package com.gingewe.control.perf;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SampleAccumulatorTest {

	@Test
	void accumulatorKeepsFullSessionStatisticsBeyondLiveWindow() {
		SampleAccumulator accumulator = new SampleAccumulator();
		// 1200 fast frames (10 ms) followed by 1000 slow frames (50 ms).
		// The live window is capped at 600 samples, so on its own it would see only the slow tail.
		for (int i = 0; i < 1200; i++) {
			accumulator.add(10_000_000L);
		}
		for (int i = 0; i < 1000; i++) {
			accumulator.add(50_000_000L);
		}
		FrameStats stats = accumulator.frameStats();
		assertEquals(2200, stats.samples());
		assertEquals(28.18, stats.meanFrameMs(), 0.01, "mean covers both halves of the recording");
		assertEquals(35.48, stats.avgFps(), 0.1, "average FPS uses all 2200 frames, not the last 600");
		assertEquals(62.0, stats.windowSeconds(), 0.01, "recorded time is the full 62 s");
		assertEquals(10.0, stats.medianFrameMs(), 0.01);
		assertEquals(50.0, stats.p95FrameMs(), 0.01);
		assertEquals(50.0, stats.p99FrameMs(), 0.01);
		assertEquals(50.0, stats.maxFrameMs(), 0.001);
		assertEquals(1000, stats.spikes(), "all 50 ms frames exceed max(2 x median, 33.34 ms)");
	}

	@Test
	void accumulatorApproximatesPercentilesWithinBucketResolution() {
		SampleAccumulator accumulator = new SampleAccumulator();
		List<Long> samples = new ArrayList<>();
		for (int i = 0; i < 1200; i++) {
			long sample = 5_000_000L + (i % 40) * 250_000L;
			samples.add(sample);
			accumulator.add(sample);
		}
		long[] input = samples.stream().mapToLong(Long::longValue).toArray();
		FrameStats exact = FrameStats.from(input);
		FrameStats streamed = accumulator.frameStats();
		assertEquals(exact.samples(), streamed.samples());
		assertEquals(exact.avgFps(), streamed.avgFps(), 0.01);
		assertEquals(exact.meanFrameMs(), streamed.meanFrameMs(), 0.0001);
		assertEquals(exact.medianFrameMs(), streamed.medianFrameMs(), 0.01);
		assertEquals(exact.p95FrameMs(), streamed.p95FrameMs(), 0.01);
		assertEquals(exact.p99FrameMs(), streamed.p99FrameMs(), 0.01);
		assertEquals(exact.maxFrameMs(), streamed.maxFrameMs(), 0.0001);
		assertEquals(exact.spikes(), streamed.spikes());
		assertEquals(exact.windowSeconds(), streamed.windowSeconds(), 0.0001);
	}

	@Test
	void accumulatorTickStatsAndBounds() {
		SampleAccumulator accumulator = new SampleAccumulator();
		accumulator.add(1_000_000L);
		accumulator.add(2_000_000L);
		accumulator.add(10_000_000L);
		TickStats ticks = accumulator.tickStats();
		assertEquals(3, ticks.samples());
		assertEquals(4.333, ticks.avgMs(), 0.001);
		assertEquals(10.0, ticks.p95Ms(), 0.001);
		assertEquals(10.0, ticks.maxMs(), 0.001);

		SampleAccumulator invalid = new SampleAccumulator();
		invalid.add(0L);
		invalid.add(-5L);
		invalid.add(SampleAccumulator.MAX_SAMPLE_NANOS + 1L);
		assertEquals(0, invalid.samples());
		assertEquals(FrameStats.empty(), invalid.frameStats());
		assertEquals(TickStats.empty(), invalid.tickStats());

		invalid.add(SampleAccumulator.MAX_SAMPLE_NANOS);
		assertEquals(1, invalid.samples());
		assertEquals(1.0, invalid.elapsedSeconds(), 0.0001);
		invalid.clear();
		assertEquals(0, invalid.samples());
		assertEquals(0L, invalid.sumNanos());
		assertEquals(0L, invalid.maxNanos());
		assertTrue(SampleAccumulator.bucketCount() < 200_000, "bounded histogram size");
	}

	@Test
	void oldSessionsWithoutElapsedFieldStillLoadAndSanitize() {
		String oldJson = "[{\"label\":\"Old\",\"createdAtMillis\":1000,\"samples\":10,\"windowSeconds\":20.0,"
				+ "\"avgFps\":60.0,\"low1Fps\":50.0,\"low5Fps\":55.0,\"meanFrameMs\":16.6,\"medianFrameMs\":16.6,"
				+ "\"p95FrameMs\":18.0,\"maxFrameMs\":40.0,\"spikes\":1,\"avgTickMs\":2.0,\"p95TickMs\":3.0,"
				+ "\"usedMemoryMb\":100,\"maxMemoryMb\":2048}]";
		BenchmarkSession parsed = ConfigStore.GSON.fromJson(oldJson, BenchmarkSession[].class)[0];
		assertTrue(parsed.sanitize());
		assertEquals(20.0, parsed.elapsedSeconds, 0.0001, "legacy sessions default elapsed to recorded time");
		assertEquals(20.0, parsed.windowSeconds, 0.0001);

		JsonObject roundTrip = JsonParser.parseString(ConfigStore.GSON.toJson(parsed)).getAsJsonObject();
		assertTrue(roundTrip.has("elapsedSeconds"));
	}

	private static final class ConfigStore {
		static final com.google.gson.Gson GSON = com.gingewe.control.config.ConfigStore.GSON;
	}
}
