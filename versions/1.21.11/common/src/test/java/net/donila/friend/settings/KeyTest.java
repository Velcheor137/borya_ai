package net.donila.friend.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KeyTest {
    @Test
    void dropsWhatGetsInWhilePasting() {
        assertEquals("sk-Ab_9", AiChecks.cleanKey("sk-Ab_9"));
        assertEquals("sk-Ab_9", AiChecks.cleanKey("  sk-Ab\u00A0_9\r\n"));
        assertEquals("sk-Ab_9", AiChecks.cleanKey("sk-Ab_9м\u0016"));
        assertEquals("", AiChecks.cleanKey("ключ"));
        assertEquals("", AiChecks.cleanKey(null));
    }
}
