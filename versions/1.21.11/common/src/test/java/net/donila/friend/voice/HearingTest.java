package net.donila.friend.voice;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HearingTest {
    private static final UUID HOST = new UUID(1L, 1L);
    private static final UUID FRIEND = new UUID(2L, 2L);
    /** A packet of the voice chats, twenty milliseconds. */
    private static final int PACKET = Voice.RATE / 50;

    @BeforeEach
    void open() {
        Hearing.open(null);
        Hearing.open(HOST);
    }

    private static long speaks(UUID who, int packets, long from) {
        short[] sound = new short[PACKET];
        Arrays.fill(sound, (short)300);
        for (int i = 0; i < packets; i++) {
            Hearing.hears(who, sound, from + i * 20L, false);
        }
        return from + (packets - 1) * 20L;
    }

    @Test
    void aPhraseEndsWithSilence() {
        long end = speaks(HOST, 50, 1000L);
        assertNull(Hearing.take(end + Hearing.PAUSE - 1L));
        end = speaks(HOST, 25, end + 500L);
        assertEquals(75 * PACKET, Hearing.take(end + Hearing.PAUSE).length);
        assertNull(Hearing.take(end + 10_000L));
    }

    @Test
    void aClickIsNotAPhrase() {
        assertNull(Hearing.take(speaks(HOST, 19, 0L) + Hearing.PAUSE));
        assertEquals(20 * PACKET, Hearing.take(speaks(HOST, 20, 5000L) + Hearing.PAUSE).length);
    }

    @Test
    void aLongSpeechIsCut() {
        long end = speaks(HOST, 1600, 0L);
        assertEquals(Hearing.LONGEST, Hearing.take(end).length);
    }

    @Test
    void nobodyElseIsHeard() {
        assertFalse(Hearing.listensTo(FRIEND));
        assertNull(Hearing.take(speaks(FRIEND, 50, 0L) + Hearing.PAUSE));
        speaks(HOST, 50, 0L);
        Hearing.open(null);
        assertFalse(Hearing.listensTo(HOST));
        assertNull(Hearing.take(10_000L));
    }

    @Test
    void doesNotHearHimself() {
        Hearing.hears(HOST, new short[Voice.RATE], 0L, true);
        assertNull(Hearing.take(10_000L));
    }

    @Test
    void makesASmallSoundFile() {
        ByteBuffer file = ByteBuffer.wrap(Hearing.wav(new short[] {3, 6, 9, -30, -30, -30, 7})).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(48, file.capacity());
        assertEquals("RIFF", new String(file.array(), 0, 4, StandardCharsets.US_ASCII));
        assertEquals(40, file.getInt(4));
        assertEquals("WAVEfmt ", new String(file.array(), 8, 8, StandardCharsets.US_ASCII));
        assertEquals(16000, file.getInt(24));
        assertEquals("data", new String(file.array(), 36, 4, StandardCharsets.US_ASCII));
        assertEquals(4, file.getInt(40));
        assertArrayEquals(new short[] {6, -30}, new short[] {file.getShort(44), file.getShort(46)});
        assertEquals(44, Hearing.wav(new short[0]).length);
    }
}
