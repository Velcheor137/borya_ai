package net.donila.friend.client.skills;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SkillArtTest {
    @Test
    void middleIsTheRoundedAverageOfEveryChannel() {
        Random random = new Random(7L);
        for (int n = 0; n < 10000; n++) {
            int[] c = n == 0 ? new int[]{-1, -1, -1, -1} : n == 1 ? new int[4] : random.ints(4).toArray();
            int out = 0;
            for (int shift = 0; shift < 32; shift += 8) {
                int sum = 2;
                for (int one : c) {
                    sum += one >>> shift & 0xFF;
                }
                out |= sum / 4 << shift;
            }
            assertEquals(out, SkillArt.middle(c[0], c[1], c[2], c[3]));
        }
    }
}
