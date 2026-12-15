package com.gingewe.control.perf;

import com.gingewe.control.config.ConfigStore;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

/**
 * Builds a local-only diagnostic JSON document. It contains aggregate timing,
 * memory, sanitized environment labels, optimization mod names and session
 * summaries only. It never includes player names, server addresses, chat,
 * tokens, world data or filesystem paths.
 */
public final class PerformanceExport {
	public static final String PRIVACY_NOTE = "Local aggregate diagnostic only. No player, server, chat, token, world or filesystem data.";

	private PerformanceExport() {
	}

	public static String toJson(String controlVersion, String minecraftVersion, String loaderVersion,
			Map<String, String> environment, List<String> optimizationMods, FrameStats liveFrames,
			TickStats liveTicks, List<BenchmarkSession> sessions, long usedMemoryMb, long maxMemoryMb) {
		JsonObject root = new JsonObject();
		root.addProperty("schemaVersion", 1);
		root.addProperty("generatedAtMillis", System.currentTimeMillis());
		root.addProperty("privacyNote", PRIVACY_NOTE);
		root.addProperty("control", safe(controlVersion, 48));
		root.addProperty("minecraft", safe(minecraftVersion, 48));
		root.addProperty("fabricLoader", safe(loaderVersion, 48));
		if (environment != null && !environment.isEmpty()) {
			JsonObject envObject = new JsonObject();
			for (Map.Entry<String, String> entry : environment.entrySet()) {
				if (entry.getKey() != null && entry.getValue() != null) {
					envObject.addProperty(safeKey(entry.getKey()), safe(entry.getValue(), 160));
				}
			}
			root.add("environment", envObject);
		}
		if (optimizationMods != null && !optimizationMods.isEmpty()) {
			JsonArray mods = new JsonArray();
			for (String mod : optimizationMods) {
				if (mod != null && !mod.isBlank()) {
					mods.add(safe(mod, 64));
				}
			}
			root.add("optimizationMods", mods);
		}
		FrameStats frames = liveFrames == null ? FrameStats.empty() : liveFrames;
		JsonObject live = new JsonObject();
		live.addProperty("samples", frames.samples());
		live.addProperty("windowSeconds", round(frames.windowSeconds()));
		live.addProperty("avgFps", round(frames.avgFps()));
		live.addProperty("low1Fps", round(frames.low1Fps()));
		live.addProperty("low5Fps", round(frames.low5Fps()));
		live.addProperty("meanFrameMs", round(frames.meanFrameMs()));
		live.addProperty("medianFrameMs", round(frames.medianFrameMs()));
		live.addProperty("p95FrameMs", round(frames.p95FrameMs()));
		live.addProperty("p99FrameMs", round(frames.p99FrameMs()));
		live.addProperty("maxFrameMs", round(frames.maxFrameMs()));
		live.addProperty("spikes", frames.spikes());
		TickStats ticks = liveTicks == null ? TickStats.empty() : liveTicks;
		live.addProperty("tickSamples", ticks.samples());
		live.addProperty("avgTickMs", round(ticks.avgMs()));
		live.addProperty("p95TickMs", round(ticks.p95Ms()));
		live.addProperty("usedMemoryMb", Math.max(0L, usedMemoryMb));
		live.addProperty("maxMemoryMb", Math.max(0L, maxMemoryMb));
		root.add("live", live);
		if (sessions != null && !sessions.isEmpty()) {
			JsonArray array = new JsonArray();
			for (BenchmarkSession session : sessions) {
				if (session == null) {
					continue;
				}
				session.sanitize();
				JsonObject item = new JsonObject();
				item.addProperty("label", session.label);
				item.addProperty("createdAtMillis", session.createdAtMillis);
				item.addProperty("samples", session.samples);
				item.addProperty("windowSeconds", round(session.windowSeconds));
				item.addProperty("avgFps", round(session.avgFps));
				item.addProperty("low1Fps", round(session.low1Fps));
				item.addProperty("low5Fps", round(session.low5Fps));
				item.addProperty("meanFrameMs", round(session.meanFrameMs));
				item.addProperty("medianFrameMs", round(session.medianFrameMs));
				item.addProperty("p95FrameMs", round(session.p95FrameMs));
				item.addProperty("maxFrameMs", round(session.maxFrameMs));
				item.addProperty("spikes", session.spikes);
				item.addProperty("avgTickMs", round(session.avgTickMs));
				item.addProperty("p95TickMs", round(session.p95TickMs));
				item.addProperty("usedMemoryMb", session.usedMemoryMb);
				item.addProperty("maxMemoryMb", session.maxMemoryMb);
				array.add(item);
			}
			root.add("sessions", array);
		}
		return ConfigStore.GSON.toJson(root);
	}

	private static double round(double value) {
		if (!Double.isFinite(value)) {
			return 0;
		}
		return Math.round(value * 100.0) / 100.0;
	}

	private static String safe(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}

	private static String safeKey(String key) {
		String cleaned = key.replaceAll("[^a-zA-Z0-9_.-]", "_");
		return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
	}
}
