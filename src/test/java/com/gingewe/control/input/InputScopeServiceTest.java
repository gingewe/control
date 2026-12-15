package com.gingewe.control.input;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InputScopeServiceTest {
	private static final int SPACE = 32;
	private static final int E = 69;
	private static final int OTHER_KEY = 75;

	private InputScopeService activeService() {
		InputScopeService service = new InputScopeService();
		service.setActive(true);
		return service;
	}

	@Test
	void inactiveServiceDoesNotArmOrTrace() {
		InputScopeService service = new InputScopeService();
		assertFalse(service.arm(0L));
		assertFalse(service.onKeyPress(10L, SPACE, null, false));
		assertNull(service.lastTrace());
		assertFalse(service.isVisible());
	}

	@Test
	void gameplaySpaceJourneyIsCorrelated() {
		InputScopeService service = activeService();
		assertTrue(service.arm(1000L));
		assertTrue(service.onKeyPress(1100L, SPACE, null, false));
		service.onGameplayKeymap(1101L, SPACE);
		service.onJumpInput(1150L);

		InputTrace trace = service.lastTrace();
		assertNotNull(trace);
		assertEquals(SupportedKey.SPACE, trace.key());
		assertTrue(trace.gameplayContext());
		List<RouteStep> route = trace.route();
		assertEquals(3, route.size());
		assertTrue(route.get(0).observed());
		assertEquals(InputStage.KEYBOARD_HANDLER, route.get(0).stage());
		assertTrue(route.get(1).observed());
		assertEquals(InputStage.GAMEPLAY_KEYMAP, route.get(1).stage());
		assertTrue(route.get(2).observed());
		assertEquals(InputStage.JUMP_INPUT, route.get(2).stage());
	}

	@Test
	void gameplayEJourneyRecordsInventoryOpened() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.onKeyPress(10L, E, null, false));
		service.onGameplayKeymap(11L, E);
		service.onScreenOpened(20L, "InventoryScreen", true, false);

		InputTrace trace = service.lastTrace();
		assertNotNull(trace);
		List<RouteStep> route = trace.route();
		assertEquals(3, route.size());
		assertTrue(route.get(2).observed());
		assertEquals(InputStage.INVENTORY_OPENED, route.get(2).stage());
		assertEquals("InventoryScreen", route.get(2).detail());
	}

	@Test
	void inventoryScreenUsesDifferentRouteWithoutGameplayStages() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.onKeyPress(10L, SPACE, "InventoryScreen", false));
		service.onScreenKeyPressed(12L, SPACE, "InventoryScreen");
		// gameplay events must not be attributed to a screen-context trace
		service.onGameplayKeymap(13L, SPACE);
		service.onJumpInput(14L);

		InputTrace trace = service.lastTrace();
		assertNotNull(trace);
		assertFalse(trace.gameplayContext());
		assertEquals("InventoryScreen", trace.screenContext());
		List<RouteStep> route = trace.route();
		assertEquals(2, route.size());
		assertEquals(InputStage.KEYBOARD_HANDLER, route.get(0).stage());
		assertTrue(route.get(0).observed());
		assertEquals(InputStage.SCREEN_INPUT, route.get(1).stage());
		assertTrue(route.get(1).observed());
		assertFalse(trace.hasStage(InputStage.GAMEPLAY_KEYMAP));
		assertFalse(trace.hasStage(InputStage.JUMP_INPUT));
		assertNotEquals(gameplayRoute(service), route);
	}

	private List<RouteStep> gameplayRoute(InputScopeService service) {
		InputScopeService other = activeService();
		other.arm(0L);
		other.onKeyPress(10L, SPACE, null, false);
		return other.lastTrace().route();
	}

	@Test
	void autoDisarmsAfterFiveSeconds() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.isArmed());
		assertEquals(5000L, service.remainingMillis(0L));
		assertEquals(1000L, service.remainingMillis(4000L));
		assertFalse(service.tick(4999L));
		assertTrue(service.isArmed());
		assertTrue(service.tick(5000L));
		assertFalse(service.isArmed());
		assertFalse(service.onKeyPress(5001L, SPACE, null, false));
	}

	@Test
	void keyPressAtOrAfterExpiryIsIgnoredAndDisarms() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertFalse(service.onKeyPress(5000L, SPACE, null, false));
		assertNull(service.lastTrace());
		assertFalse(service.isArmed());
	}

	@Test
	void addedGameplayKeysShowActionStageAsUnobserved() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.onKeyPress(10L, 70, null, false)); // F
		service.onGameplayKeymap(11L, 70);
		InputTrace trace = service.lastTrace();
		assertNotNull(trace);
		assertEquals(SupportedKey.F, trace.key());
		List<RouteStep> route = trace.route();
		assertEquals(3, route.size());
		assertEquals(InputStage.GAMEPLAY_ACTION, route.get(2).stage());
		assertFalse(route.get(2).observed());
		assertTrue(service.onKeyPress(20L, 81, null, false)); // Q
		assertEquals(SupportedKey.Q, service.lastTrace().key());
	}

	@Test
	void unsupportedKeysAreIgnored() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertFalse(service.onKeyPress(10L, OTHER_KEY, null, false));
		assertNull(service.lastTrace());
		assertTrue(service.isArmed());
	}

	@Test
	void textEntryScreenDisarmsAndDropsTrace() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.onKeyPress(10L, SPACE, null, false));
		assertFalse(service.onKeyPress(20L, SPACE, "ChatScreen", true));
		assertFalse(service.isArmed());
		assertNull(service.lastTrace());

		service.arm(100L);
		service.onScreenOpened(110L, "ChatScreen", false, true);
		assertFalse(service.isArmed());
		assertNull(service.lastTrace());
		assertFalse(service.isVisible());
	}

	@Test
	void textEntryScreenDropsTraceEvenAfterArmedWindowEnds() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.onKeyPress(4900L, SPACE, null, false));
		assertTrue(service.tick(5000L));
		assertFalse(service.isArmed());
		assertNotNull(service.lastTrace());
		service.onScreenOpened(5100L, "ChatScreen", false, true);
		assertNull(service.lastTrace());
		assertFalse(service.isVisible());
	}

	@Test
	void lastTestOnlyIsKeptAndEventsStayBounded() {
		InputScopeService service = activeService();
		service.arm(0L);
		service.onKeyPress(10L, SPACE, null, false);
		service.onKeyPress(20L, E, null, false);
		InputTrace trace = service.lastTrace();
		assertNotNull(trace);
		assertEquals(SupportedKey.E, trace.key());
		assertEquals(1, trace.events().size());
		for (int i = 0; i < 100; i++) {
			service.onGameplayKeymap(20L + i, E);
			service.onJumpInput(20L + i);
		}
		assertTrue(service.lastTrace().events().size() <= InputScopeService.MAX_EVENTS);
		assertEquals(2, service.lastTrace().events().size());
	}

	@Test
	void screenInputStageRequiresMatchingKey() {
		InputScopeService service = activeService();
		service.arm(0L);
		service.onKeyPress(10L, E, "InventoryScreen", false);
		service.onScreenKeyPressed(12L, SPACE, "InventoryScreen");
		assertFalse(service.lastTrace().hasStage(InputStage.SCREEN_INPUT));
		service.onScreenKeyPressed(14L, E, "InventoryScreen");
		assertTrue(service.lastTrace().hasStage(InputStage.SCREEN_INPUT));
	}

	@Test
	void traceCompletesInsideGraceWindowAfterArmedWindowEnds() {
		InputScopeService service = activeService();
		service.arm(0L);
		assertTrue(service.onKeyPress(4900L, SPACE, null, false));
		assertTrue(service.tick(5000L));
		assertFalse(service.isArmed());
		service.onGameplayKeymap(5010L, SPACE);
		service.onJumpInput(5020L);
		InputTrace trace = service.lastTrace();
		assertTrue(trace.hasStage(InputStage.GAMEPLAY_KEYMAP));
		assertTrue(trace.hasStage(InputStage.JUMP_INPUT));
	}

	@Test
	void disablingModuleClearsState() {
		InputScopeService service = activeService();
		service.arm(0L);
		service.onKeyPress(10L, SPACE, null, false);
		service.setActive(false);
		assertFalse(service.isArmed());
		assertNull(service.lastTrace());
		assertFalse(service.isVisible());
	}

	@Test
	void clearDisarmsAndClearsTrace() {
		InputScopeService service = activeService();
		service.arm(0L);
		service.onKeyPress(10L, SPACE, null, false);
		service.clear();
		assertFalse(service.isArmed());
		assertNull(service.lastTrace());
	}

	@Test
	void newArmClearsPreviousTrace() {
		InputScopeService service = activeService();
		service.arm(0L);
		service.onKeyPress(10L, SPACE, null, false);
		assertNotNull(service.lastTrace());
		assertTrue(service.arm(100L));
		assertNull(service.lastTrace());
		assertTrue(service.isArmed());
	}
}
