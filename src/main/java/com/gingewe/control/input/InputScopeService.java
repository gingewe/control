package com.gingewe.control.input;

/**
 * Bounded, privacy-safe Input Scope tracing logic. Pure Java (no Minecraft imports).
 *
 * Rules:
 * - Only records while explicitly armed.
 * - Auto-disarms after ARM_DURATION_MS.
 * - Keeps only the last test in memory, capped at MAX_EVENTS events.
 * - Stores key labels ("Space", "E"), screen class simple names and stage facts only.
 *   Never characters, text, chat or OS-wide input.
 * - Disarms and drops a pending trace when a text-entry screen opens.
 */
public final class InputScopeService {
	public static final long ARM_DURATION_MS = 5000L;
	public static final long TRACE_GRACE_MS = 1000L;
	public static final int MAX_EVENTS = 32;

	private boolean active;
	private boolean armed;
	private long armedUntilMillis;
	private long traceDeadlineMillis;
	private InputTrace currentTrace;

	public synchronized void setActive(boolean active) {
		this.active = active;
		if (!active) {
			armed = false;
			currentTrace = null;
		}
	}

	public synchronized boolean isActive() {
		return active;
	}

	public synchronized boolean arm(long now) {
		if (!active) {
			return false;
		}
		armed = true;
		armedUntilMillis = now + ARM_DURATION_MS;
		currentTrace = null;
		return true;
	}

	public synchronized void disarm() {
		armed = false;
	}

	public synchronized void clear() {
		armed = false;
		currentTrace = null;
	}

	/**
	 * Expires the armed window after ARM_DURATION_MS.
	 *
	 * @return true if the state changed from armed to disarmed
	 */
	public synchronized boolean tick(long now) {
		if (armed && now >= armedUntilMillis) {
			armed = false;
			return true;
		}
		return false;
	}

	public synchronized boolean isArmed() {
		return active && armed;
	}

	public synchronized boolean isVisible() {
		return active && (armed || currentTrace != null);
	}

	public synchronized long remainingMillis(long now) {
		if (!armed) {
			return 0L;
		}
		return Math.max(0L, armedUntilMillis - now);
	}

	public synchronized InputTrace lastTrace() {
		return currentTrace;
	}

	/**
	 * Call when a screen opens. Text-entry screens immediately stop tracing.
	 * InventoryScreen after a gameplay E press records the INVENTORY_OPENED stage.
	 */
	public synchronized void onScreenOpened(long now, String screenLabel, boolean inventoryScreen, boolean textEntry) {
		if (!active) {
			return;
		}
		if (textEntry) {
			if (armed) {
				armed = false;
				currentTrace = null;
			}
			return;
		}
		if (!listeningForEvents(now) || currentTrace == null || !inventoryScreen) {
			return;
		}
		if (currentTrace.key() != SupportedKey.E || !currentTrace.gameplayContext()) {
			return;
		}
		add(InputStage.INVENTORY_OPENED, screenLabel, now);
	}

	/**
	 * Observes a key press in Minecraft's KeyboardHandler. Only press events (action == 1) are reported.
	 *
	 * @return true if a new trace was started
	 */
	public synchronized boolean onKeyPress(long now, int keyCode, String screenLabel, boolean textEntry) {
		if (!active) {
			return false;
		}
		if (textEntry) {
			if (armed) {
				armed = false;
				currentTrace = null;
			}
			return false;
		}
		if (!armed) {
			return false;
		}
		if (now >= armedUntilMillis) {
			armed = false;
			return false;
		}
		SupportedKey key = SupportedKey.fromKeyCode(keyCode);
		if (key == null) {
			return false;
		}
		currentTrace = new InputTrace(key, screenLabel, now);
		traceDeadlineMillis = now + TRACE_GRACE_MS;
		currentTrace.addEvent(InputStage.KEYBOARD_HANDLER, "key press (" + key.label() + ")", now, MAX_EVENTS);
		return true;
	}

	/** Observes KeyMapping.set(key, true) while no screen is open. */
	public synchronized void onGameplayKeymap(long now, int keyCode) {
		if (!listeningForEvents(now) || currentTrace == null || !currentTrace.gameplayContext()) {
			return;
		}
		if (SupportedKey.fromKeyCode(keyCode) != currentTrace.key()) {
			return;
		}
		add(InputStage.GAMEPLAY_KEYMAP, "KeyMapping.set(true)", now);
	}

	/** Observes a key press arriving at an open screen (Fabric screen keyboard event). */
	public synchronized void onScreenKeyPressed(long now, int keyCode, String screenLabel) {
		if (!listeningForEvents(now) || currentTrace == null || currentTrace.gameplayContext()) {
			return;
		}
		if (SupportedKey.fromKeyCode(keyCode) != currentTrace.key()) {
			return;
		}
		add(InputStage.SCREEN_INPUT, screenLabel, now);
	}

	/** Observes key.jump being down in gameplay input. */
	public synchronized void onJumpInput(long now) {
		if (!listeningForEvents(now) || currentTrace == null) {
			return;
		}
		if (currentTrace.key() != SupportedKey.SPACE || !currentTrace.gameplayContext()) {
			return;
		}
		add(InputStage.JUMP_INPUT, "key.jump is down", now);
	}

	private boolean listeningForEvents(long now) {
		return active && currentTrace != null && now <= traceDeadlineMillis;
	}

	private void add(InputStage stage, String detail, long now) {
		if (currentTrace != null) {
			currentTrace.addEvent(stage, detail, now, MAX_EVENTS);
		}
	}
}
