package org.nitrowater.velochatx.domain.remote;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RemoteStateMachineTest {

    @Test
    void viewersGateStatusButNotHeartbeat() {
        RemoteStateMachine state = new RemoteStateMachine();
        state.acceptHeartbeat(RemoteTestSupport.heartbeatData(0, 7_000), 5_000L);

        assertTrue(state.heartbeatDue(System.currentTimeMillis()));
        assertFalse(state.statusDue(System.currentTimeMillis()));
        assertEquals(0, state.viewers());
        assertEquals(7_000, state.reportIntervalMs());
        assertEquals("IDLE", state.instanceState());

        state.acceptHeartbeat(RemoteTestSupport.heartbeatData(2, 1_000), 5_000L);
        assertTrue(state.statusDue(System.currentTimeMillis()));
        assertEquals("ACTIVE", state.instanceState());
        state.statusSent(System.currentTimeMillis());
        assertFalse(state.statusDue(System.currentTimeMillis()));
    }

    @Test
    void heartbeatAndStatusUseServerFloorIntervals() {
        RemoteStateMachine state = new RemoteStateMachine();
        state.heartbeatSent(1_000L, 1_000L); // N enforces a 5s minimum
        assertFalse(state.heartbeatDue(5_999L));
        assertTrue(state.heartbeatDue(6_000L));

        state.acceptHeartbeat(RemoteTestSupport.heartbeatData(1, 500), 5_000L);
        state.statusSent(1_000L); // N enforces a 1s minimum
        assertFalse(state.statusDue(1_999L));
        assertTrue(state.statusDue(2_000L));
    }

    @Test
    void conflictsStopAfterThreeAttemptsAndHaltStopsAllTicks() {
        RemoteStateMachine state = new RemoteStateMachine();
        assertEquals(1, state.noteConflict());
        assertEquals(2, state.noteConflict());
        assertFalse(state.conflictLimitReached());
        assertEquals(3, state.noteConflict());
        assertTrue(state.conflictLimitReached());

        state.halt("repeated instance conflicts (409)");
        assertFalse(state.heartbeatDue(System.currentTimeMillis()));
        assertFalse(state.statusDue(System.currentTimeMillis()));
        state.resume();
        assertFalse(state.conflictLimitReached());
        assertTrue(state.heartbeatDue(System.currentTimeMillis()));
    }

    @Test
    void commandIdsAreRememberedForReplayIdempotency() {
        RemoteStateMachine state = new RemoteStateMachine();
        assertTrue(state.rememberCommand("cmd-1"));
        assertFalse(state.rememberCommand("cmd-1"));
        assertTrue(state.rememberCommand("cmd-2"));
        assertFalse(state.rememberCommand(""));

        state.setLastEventId("event-9");
        assertEquals("event-9", state.lastEventId());
        state.setLastEventId("");
        assertEquals("event-9", state.lastEventId());
    }
}
