package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.donila.friend.fabric.FabricPlatform;
import net.donila.friend.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MoodTest {
    @BeforeAll
    static void begin() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
    }

    private static Nature nature(Nature.Trait trait, double by) {
        Nature nature = new Nature();
        for (int day = 0; day < 30; day++) {
            nature.nextDay();
            nature.moves(trait, by);
        }
        return nature;
    }

    @Test
    void aLazyOneRestsAndAHardWorkingOneGoesForLess() {
        assertEquals(0, new Nature().rest());
        assertEquals(4, new Nature().worth(4));
        Nature lazy = nature(Nature.Trait.WORK, -0.5);
        assertEquals(1200, lazy.rest());
        assertTrue(lazy.lazy() && lazy.worth(4) == 6);
        Nature busy = nature(Nature.Trait.WORK, 0.5);
        assertEquals(0, busy.rest());
        assertTrue(!busy.lazy() && busy.worth(4) == 2);
    }

    @Test
    void aReadyAnswerHasHisMood() {
        RandomSource lot = RandomSource.create(1L);
        for (int i = 0; i < 20; i++) {
            assertEquals("Иду.", new Nature().tone("Иду.", lot));
        }
        for (double by : new double[] {0.5, -0.5}) {
            Nature moody = nature(Nature.Trait.GRUMBLE, by);
            int more = 0;
            for (int i = 0; i < 90; i++) {
                String said = moody.tone("Иду.", lot);
                assertTrue(said.startsWith("Иду."));
                more += said.equals("Иду.") ? 0 : 1;
            }
            assertTrue(more > 10 && more < 60, "" + more);
            assertEquals("", moody.tone("", lot));
        }
    }

    @Test
    void asksAFewTimesADayAndNotWhatWasRefused() {
        Life life = new Life();
        assertTrue(life.offers(1L, "дверь", 2));
        assertFalse(life.offers(1L, "калитка", 2), "not two questions in a row");
        assertFalse(life.mayOffer(2L, "дверь", 2));
        assertTrue(life.offers(3L, "дверь", 2));
        life.refused(3L, "дверь", 2);
        assertFalse(life.mayOffer(9L, "дверь", 2));
        assertTrue(life.mayOffer(9L, "калитка", 2));
        assertTrue(life.mayOffer(10L, "дверь", 2));
        CompoundTag tag = new CompoundTag();
        life.save(tag, null);
        Life again = new Life();
        again.load(tag, null);
        assertFalse(again.mayOffer(9L, "дверь", 2));
        assertTrue(again.mayOffer(0L, "дверь", 2) || again.mayOffer(10L, "дверь", 2));
    }
}
