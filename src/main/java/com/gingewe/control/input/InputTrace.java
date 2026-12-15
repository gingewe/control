package com.gingewe.control.input;

import java.util.ArrayList;
import java.util.List;

/**
 * One bounded test trace. Only stages that were actually observed are stored.
 * Route steps mark missing stages explicitly as not observed.
 */
public final class InputTrace {
	private final SupportedKey key;
	/** null when the key was pressed in gameplay (no screen open). */
	private final String screenContext;
	private final long startedAtMillis;
	private final List<TraceEvent> events = new ArrayList<>();

	InputTrace(SupportedKey key, String screenContext, long startedAtMillis) {
		this.key = key;
		this.screenContext = screenContext;
		this.startedAtMillis = startedAtMillis;
	}

	void addEvent(InputStage stage, String detail, long atMillis, int maxEvents) {
		if (events.size() >= maxEvents) {
			return;
		}
		for (TraceEvent event : events) {
			if (event.stage() == stage) {
				return; // each stage is recorded once per test
			}
		}
		events.add(new TraceEvent(stage, detail == null ? "" : detail, atMillis));
	}

	public SupportedKey key() {
		return key;
	}

	public String screenContext() {
		return screenContext;
	}

	public boolean gameplayContext() {
		return screenContext == null;
	}

	public long startedAtMillis() {
		return startedAtMillis;
	}

	public List<TraceEvent> events() {
		return List.copyOf(events);
	}

	public boolean hasStage(InputStage stage) {
		return eventFor(stage) != null;
	}

	private TraceEvent eventFor(InputStage stage) {
		for (TraceEvent event : events) {
			if (event.stage() == stage) {
				return event;
			}
		}
		return null;
	}

	/**
	 * Builds the expected route for the observed context and maps each step to
	 * observed or not observed. Gameplay and screen routes are different by design.
	 */
	public List<RouteStep> route() {
		List<RouteStep> steps = new ArrayList<>();
		steps.add(step(InputStage.KEYBOARD_HANDLER));
		if (gameplayContext()) {
			steps.add(step(InputStage.GAMEPLAY_KEYMAP));
			InputStage actionStage = switch (key) {
				case SPACE -> InputStage.JUMP_INPUT;
				case E -> InputStage.INVENTORY_OPENED;
				default -> InputStage.GAMEPLAY_ACTION;
			};
			steps.add(step(actionStage));
		} else {
			steps.add(step(InputStage.SCREEN_INPUT));
		}
		return steps;
	}

	private RouteStep step(InputStage stage) {
		TraceEvent event = eventFor(stage);
		if (event == null) {
			return new RouteStep(stage, stage.title(), false, "not observed");
		}
		String detail = event.detail().isBlank() ? "observed" : event.detail();
		return new RouteStep(stage, stage.title(), true, detail);
	}
}
