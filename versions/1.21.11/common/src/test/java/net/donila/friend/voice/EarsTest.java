package net.donila.friend.voice;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EarsTest {
    private static final UUID HOST = UUID.randomUUID();

    @BeforeEach
    void begin() {
        Hearing.open(null);
        Hearing.open(HOST);
    }

    @Test
    void theWordsAreMadeOutInTheLullAndAgainOnlyWhenMoreIsSaid() {
        Hearing.hears(HOST, new short[Voice.RATE], 0L, false);
        assertTrue(Hearing.sounds());
        assertNull(Hearing.guess(Hearing.LULL - 1L));
        assertEquals(Voice.RATE, Hearing.guess(Hearing.LULL).length);
        assertNull(Hearing.guess(Hearing.LULL + 50L));
        Hearing.hears(HOST, new short[960], 400L, false);
        assertEquals(Voice.RATE + 960, Hearing.guess(400L + Hearing.LULL).length);
        assertEquals(Voice.RATE + 960, Hearing.take(400L + Hearing.PAUSE).length);
        assertFalse(Hearing.sounds());
        Hearing.hears(HOST, new short[Voice.RATE + 960], 5000L, false);
        assertNotNull(Hearing.guess(5000L + Hearing.LULL));
    }

    @Test
    void aCoughIsNotListenedTo() {
        Hearing.hears(HOST, new short[Hearing.SHORTEST - 1], 0L, false);
        assertNull(Hearing.guess(10_000L));
    }

    @Test
    void onlyRussianAndNothingBeforeTheModelIsHere() {
        assertTrue(Ears.knows("ru_ru"));
        assertFalse(Ears.knows("en_us"));
        assertFalse(Ears.ready());
        assertThrows(CompletionException.class, () -> Ears.words(new short[10]).join());
    }

    @Test
    void theSoundIsNarrowedToTheModel() {
        assertArrayEquals(new float[] {0.5F, -1.0F}, Ears.samples(new short[] {16384, 16384, 16384, -32768, -32768, -32768, 9}));
    }

    @Test
    void aLineIsSpokenBySentences() {
        assertEquals(List.of("Это кот, конечно.", "Собака бы принесла палку."), Voice.pieces("Это кот, конечно. Собака бы принесла палку."));
        assertEquals(List.of("Ну. Смотри, какая корова!"), Voice.pieces("Ну. Смотри, какая корова!"));
        assertEquals(List.of("Да."), Voice.pieces("Да."));
        List<String> cut = Voice.pieces("Предлагаю быть богатыми, ты с железной киркой, внизу алмазы, а я отвечаю за моральный дух, и пусть скелеты завидуют.");
        assertTrue(cut.size() == 2 && cut.get(0).equals("Предлагаю быть богатыми, ты с железной киркой,") && cut.stream().allMatch(one -> one.length() <= 81), cut.toString());
        String whole = "слово ".repeat(30).strip();
        assertEquals(List.of(whole), Voice.pieces(whole));
    }

    @Test
    void theVoiceIsAsCleanAsThereIsTimeFor() {
        assertEquals(5, VoiceModel.steps(0L, 40, 0.0));
        assertEquals(5, VoiceModel.steps(-300L, 40, 5.0));
        assertEquals(7, VoiceModel.steps(1500L, 40, 5.0));
        assertEquals(10, VoiceModel.steps(60_000L, 40, 5.0));
    }
}
