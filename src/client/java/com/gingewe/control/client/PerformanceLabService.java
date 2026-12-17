package com.gingewe.control.client;

import com.gingewe.control.perf.BenchmarkSession;
import com.gingewe.control.perf.FrameHistory;
import com.gingewe.control.perf.FrameStats;
import com.gingewe.control.perf.PerformanceExport;
import com.gingewe.control.perf.SampleAccumulator;
import com.gingewe.control.perf.SampleBuffer;
import com.gingewe.control.perf.SessionGuard;
import com.gingewe.control.perf.SessionStore;
import com.gingewe.control.perf.TickStats;
import com.gingewe.control.perf.TimedSampleWindow;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Bounded, opt-in client measurement service. Disabled state does one boolean
 * check per hook and stores nothing.
 *
 * The live cards use a bounded time-based sample window; the live graph uses a
 * bounded 15 s bucket history. A manual benchmark session additionally feeds a
 * fixed-size histogram accumulator so the saved session describes the entire
 * recording without growing memory.
 */
public final class PerformanceLabService {
	private static final Logger LOGGER = LoggerFactory.getLogger("Control");
	public static final int LIVE_MAX_SAMPLES = TimedSampleWindow.MAX_SAMPLES;
	public static final double LIVE_WINDOW_SECONDS = TimedSampleWindow.WINDOW_SECONDS;
	public static final int TICK_CAPACITY = 200;

	private final TimedSampleWindow frameWindow = new TimedSampleWindow();
	private final SampleBuffer tickSamples = new SampleBuffer(TICK_CAPACITY);
	private final FrameHistory frameHistory = new FrameHistory();
	private final List<BenchmarkSession> sessions = new ArrayList<>();
	private final SessionGuard guard = new SessionGuard();
	private Path storePath;
	private boolean paused;
	private String sessionLabel = "";
	private long lastFrameNanos;
	private long tickStartNanos;
	private int ignoredFrameGaps;

	private SampleAccumulator sessionFrames;
	private SampleAccumulator sessionTicks;
	private long sessionStartMillis;

	public void init(Path configDir) {
		storePath = configDir == null ? null : configDir.resolve("control-benchmarks.json");
		sessions.clear();
		sessions.addAll(SessionStore.load(storePath));
	}

	public void setActive(boolean enabled) {
		if (enabled == guard.isActive()) {
			return;
		}
		if (enabled) {
			guard.setActive(true);
			resetWindow();
			return;
		}
		if (guard.isRecording()) {
			stopSession();
		}
		guard.setActive(false);
		resetWindow();
	}

	public boolean isActive() {
		return guard.isActive();
	}

	public void resetWindow() {
		frameWindow.clear();
		frameHistory.clear();
		tickSamples.clear();
		lastFrameNanos = 0L;
		tickStartNanos = 0L;
		ignoredFrameGaps = 0;
		paused = false;
	}

	/** Called from the render-frame hook once per rendered game frame. */
	public void onFrame(long nowNanos) {
		if (!guard.isActive()) {
			return;
		}
		paused = false;
		if (lastFrameNanos != 0L) {
			long delta = nowNanos - lastFrameNanos;
			if (delta > 0L && delta <= SampleAccumulator.MAX_SAMPLE_NANOS) {
				frameWindow.add(nowNanos, delta);
				frameHistory.add(nowNanos, delta);
				if (guard.isRecording() && sessionFrames != null) {
					sessionFrames.add(delta);
				}
			} else if (delta > 0L) {
				ignoredFrameGaps++;
			}
		}
		lastFrameNanos = nowNanos;
	}

	/** Called when a frame was not sampled (screen open, menu or no world) to drop stale time. */
	public void onFrameSkipped() {
		if (guard.isActive()) {
			lastFrameNanos = 0L;
			paused = true;
		}
	}

	public void onTickStart(long nowNanos) {
		if (!guard.isActive()) {
			return;
		}
		if (tickStartNanos == 0L) {
			tickStartNanos = nowNanos;
		}
	}

	public void onTickSkipped() {
		if (guard.isActive()) {
			tickStartNanos = 0L;
			paused = true;
		}
	}

	public void onTickEnd(long nowNanos) {
		if (!guard.isActive() || tickStartNanos == 0L) {
			return;
		}
		long delta = nowNanos - tickStartNanos;
		if (delta > 0L && delta <= SampleAccumulator.MAX_SAMPLE_NANOS) {
			tickSamples.add(delta);
			if (guard.isRecording() && sessionTicks != null) {
				sessionTicks.add(delta);
			}
		}
		tickStartNanos = 0L;
	}

	/** Bounded time-based live statistics for the summary cards. */
	public FrameStats frameStats() {
		return FrameStats.from(frameWindow);
	}

	public TickStats tickStats() {
		return TickStats.from(tickSamples);
	}

	public int frameSampleCount() {
		return frameWindow.recentCount();
	}

	public int ignoredFrameGaps() {
		return ignoredFrameGaps;
	}

	/** Bounded time-based graph history (worst frame per 250 ms bucket, last 15 s). */
	public int copyGraphHistory(long[] dest, int max) {
		return frameHistory.copyMax(dest, max);
	}

	/** True while the active sampler is paused because gameplay is not visible. */
	public boolean isPaused() {
		return guard.isActive() && paused;
	}

	public boolean isRecordingSession() {
		return guard.isRecording();
	}

	public String sessionLabel() {
		return sessionLabel;
	}

	/** Sample count across the entire current recording, not just the live window. */
	public long recordingSampleCount() {
		return guard.isRecording() && sessionFrames != null ? sessionFrames.samples() : 0L;
	}

	/** Full-session frame statistics captured so far (bounded-memory histogram). */
	public FrameStats recordingFrameStats() {
		return guard.isRecording() && sessionFrames != null ? sessionFrames.frameStats() : FrameStats.empty();
	}

	public double recordingActiveSeconds() {
		return guard.isRecording() && sessionFrames != null ? sessionFrames.elapsedSeconds() : 0.0;
	}

	public double recordingElapsedSeconds() {
		if (!guard.isRecording()) {
			return 0.0;
		}
		return Math.max(0.0, (System.currentTimeMillis() - sessionStartMillis) / 1000.0);
	}

	public boolean startSession(String label) {
		if (!guard.tryStart()) {
			// Starting while a recording is already in progress would silently discard it.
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
		if (sessionFrames == null) {
			sessionFrames = new SampleAccumulator();
		} else {
			sessionFrames.clear();
		}
		if (sessionTicks == null) {
			sessionTicks = new SampleAccumulator();
		} else {
			sessionTicks.clear();
		}
		sessionStartMillis = System.currentTimeMillis();
		sessionLabel = clean;
		return true;
	}

	public BenchmarkSession stopSession() {
		if (!guard.stop()) {
			return null;
		}
		FrameStats frames = sessionFrames == null ? FrameStats.empty() : sessionFrames.frameStats();
		if (frames.samples() < 2) {
			sessionLabel = "";
			releaseSessionAccumulators();
			return null;
		}
		TickStats ticks = sessionTicks == null ? TickStats.empty() : sessionTicks.tickStats();
		double elapsedSeconds = Math.max(0.0, (System.currentTimeMillis() - sessionStartMillis) / 1000.0);
		BenchmarkSession session = BenchmarkSession.from(sessionLabel, System.currentTimeMillis(), frames, ticks,
				elapsedSeconds, usedMemoryMb(), maxMemoryMb());
		sessionLabel = "";
		sessions.add(session);
		while (sessions.size() > SessionStore.MAX_SESSIONS) {
			sessions.remove(0);
		}
		save();
		releaseSessionAccumulators();
		return session;
	}

	private void releaseSessionAccumulators() {
		sessionFrames = null;
		sessionTicks = null;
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
		if (guard.isRecording()) {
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
