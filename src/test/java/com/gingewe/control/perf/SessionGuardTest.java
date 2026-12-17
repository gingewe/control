package com.gingewe.control.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SessionGuardTest {
	@Test
	void cannotStartWhileInactive() {
		SessionGuard guard = new SessionGuard();
		assertFalse(guard.isActive());
		assertFalse(guard.isRecording());
		assertFalse(guard.tryStart());
		assertFalse(guard.isRecording());
		assertFalse(guard.stop());
	}

	@Test
	void activeStartAllowsOnlyOneRecording() {
		SessionGuard guard = new SessionGuard();
		guard.setActive(true);
		assertTrue(guard.tryStart());
		assertTrue(guard.isRecording());
		assertFalse(guard.tryStart(), "a second start must not replace the active recording");
		assertTrue(guard.isRecording());
		assertTrue(guard.stop());
		assertFalse(guard.isRecording());
		assertTrue(guard.isActive());
		assertFalse(guard.stop());
		assertTrue(guard.tryStart(), "a new recording can start after stopping the first");
	}

	@Test
	void deactivatingClearsRecordingState() {
		SessionGuard guard = new SessionGuard();
		guard.setActive(true);
		assertTrue(guard.tryStart());
		guard.setActive(false);
		assertFalse(guard.isActive());
		assertFalse(guard.isRecording());
		assertFalse(guard.tryStart());
		guard.setActive(true);
		assertTrue(guard.tryStart());
	}

	@Test
	void repeatedActiveSetKeepsRecording() {
		SessionGuard guard = new SessionGuard();
		guard.setActive(true);
		assertTrue(guard.tryStart());
		guard.setActive(true);
		assertTrue(guard.isRecording());
	}
}
