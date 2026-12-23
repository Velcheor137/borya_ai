package net.donila.friend.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReportTest {
    @Test
    void halfAMinuteOnOneSpotIsStuck() {
        StuckGuard guard = new StuckGuard();
        guard.stuck(10.0, 64.0, 10.0, true);
        for (int i = 1; i < StuckGuard.LONG; i++) {
            assertFalse(guard.stuck(10.3, 64.0, 10.1, true), "tick " + i);
        }
        assertTrue(guard.stuck(10.3, 64.0, 10.1, true));
        assertFalse(guard.stuck(10.3, 64.0, 10.1, true), "said once");
    }

    @Test
    void whoStandsOrWalksIsNotStuck() {
        StuckGuard guard = new StuckGuard();
        for (int i = 0; i < 3 * StuckGuard.LONG; i++) {
            assertFalse(guard.stuck(5.0, 64.0, 5.0, false), "he has nowhere to go");
        }
        for (int i = 0; i < 3 * StuckGuard.LONG; i++) {
            assertFalse(guard.stuck(i * 0.1, 64.0, 0.0, true), "he walks");
        }
    }

    @Test
    void onlyTheLastTenMinutesAreKept() {
        WorkLog log = new WorkLog();
        log.add(0L, "старое");
        log.add(WorkLog.KEEPS + 100L, "новое");
        log.add(WorkLog.KEEPS + 200L, "новое");
        assertEquals(1, log.words(WorkLog.KEEPS + 200L).size());
        assertEquals("-0:05  новое (×2)", log.words(WorkLog.KEEPS + 300L).get(0));
        for (int i = 0; i < 2 * WorkLog.MOST; i++) {
            log.add(WorkLog.KEEPS + 300L, "строка " + i);
        }
        assertEquals(WorkLog.MOST, log.words(WorkLog.KEEPS + 300L).size());
    }
}
