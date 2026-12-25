package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class ChatterTest {
    private final RandomSource random = RandomSource.create(7L);

    @Test
    void withoutAnAnswerHeKeepsSilentLonger() {
        for (int i = 0; i < 200; i++) {
            for (int unanswered = 0; unanswered <= Chatter.UNANSWERED; unanswered++) {
                int pause = Chatter.pause(unanswered, this.random);
                assertTrue(pause >= Chatter.LEAST << unanswered && pause < Chatter.LEAST + Chatter.MORE << unanswered, "пауза " + pause);
            }
        }
    }

    @Test
    void neverTheSameIdeaTwiceInARowAndEveryOneHasItsTurn() {
        Set<Integer> met = new HashSet<>();
        int last = -1;
        for (int i = 0; i < 1000; i++) {
            int idea = Chatter.other(last, this.random);
            assertNotEquals(last, idea);
            met.add(idea);
            last = idea;
        }
        assertEquals(Chatter.IDEAS.size(), met.size());
    }
}
