package com.gingewe.control.client;

import com.gingewe.control.perf.BenchmarkSession;
import com.gingewe.control.perf.FrameStats;
import com.gingewe.control.perf.PerformanceExport;
import com.gingewe.control.perf.SampleBuffer;
import com.gingewe.control.perf.SessionStore;
import com.gingewe.control.perf.TickStats;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Bounded, opt-in client measurement service. Disabled state does one boolean
 * check per hook and stores nothing. Frame samples come from the HUD callback;
 * tick samples come from client tick start/end events.
 */
public final class PerformanceLabService {
	private static final Logger LOGGER = LoggerFactory.getLogger("Control");
	public static final int FRAME_CAPACITY = 600;
	public static final int TICK_CAPACITY = 200;

	private final SampleBuffer frameSamples = new SampleBuffer(FRAME_CAPACITY);
	private final SampleBuffer tickSamples = new SampleBuffer(TICK_CAPACITY);
	private final List<BenchmarkSession> sessions = new ArrayList<>();
	private Path storePath;
	private boolean active;
	private boolean recordingSession;
	private String sessionLabel = "";
	private long lastFrameNanos;
	private long tickStartNanos;
	private int ignoredFrameGaps;

	public void init(Path configDir) {
		storePath = configDir == null ? null : configDir.resolve("control-benchmarks.json");
		sessions.clear();
		sessions.addAll(SessionStore.load(storePath));
	}

	public void setActive(boolean enabled) {
		if (enabled == active) {
			return;
		}
		if (enabled) {
			active = true;
			resetWindow();
			return;
		}
		if (recordingSession) {
			stopSession();
		}
		active = false;
		resetWindow();
	}

	public boolean isActive() {
		return active;
	}

	public void resetWindow() {
		frameSamples.clear();
		tickSamples.clear();
		lastFrameNanos = 0L;
		tickStartNanos = 0L;
		ignoredFrameGaps = 0;
	}

	/** Called from the HUD callback once per rendered game frame. */
	public void onFrame(long nowNanos) {
		if (!active) {
			return;
		}
		if (lastFrameNanos != 0L) {
			long delta = nowNanos - lastFrameNanos;
			if (delta > 0L && delta <= 1_000_000_000L) {
				frameSamples.add(delta);
			} else if (delta > 0L) {
				ignoredFrameGaps++;
			}
		}
		lastFrameNanos = nowNanos;
	}

	/** Called when a frame was not sampled (screen open, menu or no world) to drop stale time. */
	public void onFrameSkipped() {
		if (active) {
			lastFrameNanos = 0L;
		}
	}

	public void onTickStart(long nowNanos) {
		if (!active) {
			return;
		}
		tickStartNanos = nowNanos;
	}

	public void onTickSkipped() {
		if (active) {
			tickStartNanos = 0L;
		}
	}

	public void onTickEnd(long nowNanos) {
		if (!active || tickStartNanos == 0L) {
			return;
		}
		long delta = nowNanos - tickStartNanos;
		if (delta > 0L && delta <= 1_000_000_000L) {
			tickSamples.add(delta);
		}
		tickStartNanos = 0L;
	}

	public FrameStats frameStats() {
		return FrameStats.from(frameSamples);
	}

	public TickStats tickStats() {
		return TickStats.from(tickSamples);
	}

	public int frameSampleCount() {
		return frameSamples.size();
	}

	public int ignoredFrameGaps() {
		return ignoredFrameGaps;
	}

	public int copyFrameHistory(long[] dest, int max) {
		return frameSamples.copyChronological(dest, 0, max);
	}

	public boolean isRecordingSession() {
		return recordingSession;
	}

	public String sessionLabel() {
		return sessionLabel;
	}

	public boolean startSession(String label) {
		if (!active) {
			return false;
		}
		String clean = label == null ? "" : label.replaceAll("[\\p{Cntrl}]", " ").trim();
		if (clean.length() > 48) {
			clean = clean.substring(0, 48);
		}
		if (clean.isEmpty()) {
			clean = "Session " + (sessions.size() + 1);
		}
		resetWindow();
		sessionLabel = clean;
		recordingSession = true;
		return true;
	}

	public BenchmarkSession stopSession() {
		if (!recordingSession) {
			return null;
		}
		recordingSession = false;
		FrameStats frames = frameStats();
		if (frames.samples() < 2) {
			sessionLabel = "";
			return null;
		}
		TickStats ticks = tickStats();
		BenchmarkSession session = BenchmarkSession.from(sessionLabel, System.currentTimeMillis(), frames, ticks,
				usedMemoryMb(), maxMemoryMb());
		sessionLabel = "";
		sessions.add(session);
		while (sessions.size() > SessionStore.MAX_SESSIONS) {
			sessions.remove(0);
		}
		save();
		return session;
	}

	public List<BenchmarkSession> sessions() {
		return List.copyOf(sessions);
	}

	public boolean clearSessions() {
		sessions.clear();
		return save();
	}

	public boolean save() {
		boolean saved = SessionStore.save(storePath, sessions);
		if (!saved) {
			LOGGER.warn("Could not save Control benchmark sessions.");
		}
		return saved;
	}

	public String diagnosticsJson() {
		ControlClient control = ControlClient.getOrNull();
		Minecraft client = Minecraft.getInstance();
		return PerformanceExport.toJson(
				control == null ? "unknown" : control.modVersion(),
				control == null ? "unknown" : control.minecraftVersion(),
				control == null ? "unknown" : control.loaderVersion(),
				EnvironmentInfo.environmentMap(client),
				EnvironmentInfo.optimizationMods(),
				frameStats(),
				tickStats(),
				sessions(),
				usedMemoryMb(),
				maxMemoryMb());
	}

	public void onClientStopping() {
		if (recordingSession) {
			stopSession();
		} else if (!sessions.isEmpty()) {
			save();
		}
	}

	public static long usedMemoryMb() {
		Runtime runtime = Runtime.getRuntime();
		return Math.max(0L, (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L));
	}

	public static long maxMemoryMb() {
		return Math.max(0L, Runtime.getRuntime().maxMemory() / (1024L * 1024L));
	}
}
