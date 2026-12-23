package net.donila.friend.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class OwnMineTest {
    private static OwnMine.Expedition trip(OwnMine.Goal goal, int norm) {
        return new OwnMine().began2(new UUID(1L, 2L), 100L, norm, false, goal);
    }

    @Test
    void understandsTheOre() {
        assertEquals(OwnMine.Goal.IRON, OwnMine.Goal.of("железа"));
        assertEquals(OwnMine.Goal.COAL, OwnMine.Goal.of("Уголь"));
        assertEquals(OwnMine.Goal.COAL, OwnMine.Goal.of("угля"));
        assertEquals(OwnMine.Goal.TOP, OwnMine.Goal.of("уголь и железо"));
        assertEquals(OwnMine.Goal.RED, OwnMine.Goal.of("красная руда"));
        assertEquals(OwnMine.Goal.ALL, OwnMine.Goal.of(""));
        assertEquals(OwnMine.Goal.ALL, OwnMine.Goal.of("что-нибудь"));
        for (OwnMine.Goal goal : OwnMine.Goal.values()) {
            assertEquals(goal, OwnMine.Goal.of(goal.word));
        }
    }

    @Test
    void theNamedNumberWins() {
        assertEquals(10, OwnMine.norm(OwnMine.Goal.IRON, 10, 32));
        assertEquals(OwnMine.MOST, OwnMine.norm(OwnMine.Goal.ALL, 500, 32));
        assertEquals(32, OwnMine.norm(OwnMine.Goal.ALL, 0, 32));
        assertEquals(16, OwnMine.norm(OwnMine.Goal.IRON, 0, 32));
        assertEquals(2, OwnMine.norm(OwnMine.Goal.DIAMOND, 0, 8));
    }

    @Test
    void onlyDiamondsCountOnTheWayForDiamonds() {
        OwnMine.Expedition p = trip(OwnMine.Goal.DIAMOND, 2);
        assertFalse(p.inTally(2, Underground.Ore.RED));
        assertFalse(p.inTally(0, Underground.Ore.COAL));
        assertTrue(p.inTally(2, Underground.Ore.DIAMOND));
        p.diggingOut(2, Underground.Ore.DIAMOND);
        assertFalse(p.gathered());
        p.diggingOut(2, Underground.Ore.DIAMOND);
        assertTrue(p.gathered());
        assertFalse(p.inTally(2, Underground.Ore.DIAMOND));
    }

    @Test
    void ironFromAnyDepthCountsAndHeDoesNotGoTooDeep() {
        OwnMine.Expedition p = trip(OwnMine.Goal.IRON, 3);
        assertTrue(p.must(0));
        p.diggingOut(0, Underground.Ore.IRON);
        p.againCarryDown(1);
        assertFalse(p.must(0));
        assertTrue(p.must(1));
        assertFalse(p.gathered());
        assertTrue(p.inTally(1, Underground.Ore.IRON));
        assertFalse(p.tooDeep(1));
        assertTrue(p.tooDeep(2));
        assertFalse(trip(OwnMine.Goal.ALL, 9).tooDeep(2));
    }

    @Test
    void anyOreIsSharedBetweenTheDepthsAsBefore() {
        OwnMine.Expedition p = trip(OwnMine.Goal.ALL, 8);
        assertEquals(3, p.share2[0]);
        assertEquals(2, p.share2[2]);
        assertTrue(p.inTally(0, Underground.Ore.COAL));
        p.diggingOut(0, Underground.Ore.COAL);
        p.diggingOut(0, Underground.Ore.COAL);
        assertFalse(p.inTally(0, Underground.Ore.COAL));
        assertTrue(p.inTally(0, Underground.Ore.IRON));
    }

    @Test
    void theTripIsKeptWithTheWorld() {
        OwnMine mine = new OwnMine();
        OwnMine.Expedition p = mine.began2(new UUID(1L, 2L), 100L, 5, true, OwnMine.Goal.GOLD);
        p.dug[Underground.Ore.GOLD.ordinal()] = 4;
        p.told = true;
        CompoundTag tag = new CompoundTag();
        mine.save(tag);
        OwnMine again = new OwnMine();
        again.load(tag, 200L);
        assertEquals(OwnMine.Goal.GOLD, again.trip().goals2);
        assertEquals(5, again.trip().norm);
        assertEquals(4, again.trip().dug[Underground.Ore.GOLD.ordinal()]);
        assertTrue(again.trip().told);
    }

    @Test
    void theOrderWaitingForTheRainKeepsItsNumberAndCanBeCancelled() {
        OwnMine mine = new OwnMine();
        mine.asked(12);
        mine.afterRain(new UUID(1L, 2L), 100L, OwnMine.Goal.IRON);
        CompoundTag tag = new CompoundTag();
        mine.save(tag);
        OwnMine again = new OwnMine();
        again.load(tag, 200L);
        assertEquals(12, again.asked());
        assertTrue(again.preparing());
        again.cancelPreparing();
        assertFalse(again.preparing());
    }
}
