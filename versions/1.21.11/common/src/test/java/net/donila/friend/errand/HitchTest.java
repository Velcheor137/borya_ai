package net.donila.friend.errand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HitchTest {
    @Test
    void saysWhatIsWrongAndHowToHelp() {
        Hitch h = new Hitch();
        assertEquals("", h.words(0L, 0, 0));
        h.met(Hitch.Reason.NO_ROAD, "к игроку", 100L);
        assertEquals("нет дороги к игроку, игрок выше на 4, а блоков, чтобы построить мост или столб, у Бори нет", h.words(100L, 4, 0));
        assertTrue(h.words(300L, -3, 12).startsWith("нет дороги к игроку уже 10 с, игрок ниже на 3, блоки"));
        assertTrue(h.ready(0).contains("Дашь?"));
        assertFalse(h.ready(5).contains("Дашь?"));

        h.met(Hitch.Reason.DANGER, "к игроку", 400L);
        assertTrue(h.words(400L, 4, 0).contains("лава"));
        assertTrue(h.ready(0).contains("горячо"));
    }

    @Test
    void tellsOfTheRainAndNotOfTheRoad() {
        Hitch h = new Hitch();
        h.met(Hitch.Reason.RAIN, "к игроку", 0L);
        assertTrue(h.words(200L, 4, 0).contains("дождь"));
        assertFalse(h.words(200L, 4, 0).contains("дороги"));
        assertTrue(h.ready(0).contains("дождь"));
    }

    @Test
    void tellsOnceAboutEachTroubleAndNotTooOften() {
        Hitch h = new Hitch();
        assertFalse(h.timeToTell(0L));
        h.met(Hitch.Reason.NO_ROAD, "к игроку", 0L);
        assertTrue(h.timeToTell(0L));
        h.met(Hitch.Reason.NO_ROAD, "к игроку", 2000L);
        assertFalse(h.timeToTell(2000L));

        h.gone();
        h.met(Hitch.Reason.NO_ROAD, "к игроку", 2100L);
        assertTrue(h.timeToTell(2100L));
        h.met(Hitch.Reason.DANGER, "к игроку", 2200L);
        assertFalse(h.timeToTell(2200L));
        assertTrue(h.timeToTell(2100L + Hitch.TELL));
    }

    @Test
    void anOldTroubleIsForgotten() {
        Hitch h = new Hitch();
        h.met(Hitch.Reason.NO_ROAD, "к игроку", 0L);
        assertEquals(Hitch.Reason.NO_ROAD, h.reason(Hitch.FORGET));
        assertNull(h.reason(Hitch.FORGET + 1L));
        assertEquals("", h.words(Hitch.FORGET + 1L, 0, 0));
    }
}
