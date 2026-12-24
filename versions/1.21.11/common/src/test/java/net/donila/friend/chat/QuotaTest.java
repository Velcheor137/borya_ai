package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuotaTest {
    private static final UUID ONE = new UUID(1L, 1L);
    private static final UUID OTHER = new UUID(2L, 2L);

    @Test
    void countsEveryFriendApartAndForgetsAfterAnHour() {
        Quota quota = new Quota();
        assertEquals(0, quota.take(ONE, 2, 0L));
        assertEquals(0, quota.take(ONE, 2, 60_000L));
        assertEquals(58, quota.take(ONE, 2, 120_000L));
        assertEquals(0, quota.take(OTHER, 2, 120_000L), "the other one has his own count");
        assertEquals(1, quota.take(ONE, 2, Quota.HOUR - 1L));
        assertEquals(0, quota.take(ONE, 2, Quota.HOUR), "the first line is an hour old");
        assertEquals(1, quota.take(ONE, 2, Quota.HOUR), "the refused lines were not counted, the second one was");
    }

    @Test
    void zeroIsNeverAndNegativeIsAlways() {
        Quota quota = new Quota();
        assertEquals(60, quota.take(ONE, 0, 0L));
        for (int i = 0; i < 500; i++) {
            assertEquals(0, quota.take(ONE, -1, i));
        }
    }
}
