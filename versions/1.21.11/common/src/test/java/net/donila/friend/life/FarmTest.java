package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class FarmTest {
    private static final BlockPos WATER = new BlockPos(100, 64, -20);

    @Test
    void everyBedGetsWaterAtEveryStage() {
        for (Direction gate : Direction.Plane.HORIZONTAL) {
            for (int stage = 1; stage <= Farm.STAGES; stage++) {
                Farm.Plot plot = new Farm.Plot(WATER, gate, stage);
                int beds = 0;
                int gates = 0;
                for (BlockPos g : plot.cells()) {
                    int x = plot.x(g);
                    int z = plot.z(g);
                    assertEquals(g, plot.at(x, z), "there and back");
                    int kinds = (plot.bed(x, z) ? 1 : 0) + (plot.lane(x, z) ? 1 : 0) + (plot.fence(x, z) ? 1 : 0);
                    assertEquals(1, kinds, "a cell is one thing: " + x + ", " + z);
                    if (plot.bed(x, z)) {
                        beds++;
                        assertTrue(Math.abs(g.getX() - WATER.getX()) <= 4 && Math.abs(g.getZ() - WATER.getZ()) <= 4, "the water does not reach");
                    }
                    gates += plot.gate(x, z) ? 1 : 0;
                }
                assertEquals(1, gates);
                assertEquals(new int[] {20, 40, 72}[stage - 1], beds);
            }
        }
    }

    @Test
    void growsAroundTheSameWaterAndNotForever() {
        Farm.Plot last = new Farm.Plot(WATER, Direction.EAST, 1).grown().grown().grown();
        assertEquals(new Farm.Plot(WATER, Direction.EAST, 3), last);
        assertTrue(new HashSet<>(last.cells()).containsAll(new Farm.Plot(WATER, Direction.EAST, 1).cells()));
        assertFalse(last.covers(WATER.above(10), 0));
    }

    @Test
    void staysWithinThePlaceThePlayerHasGiven() {
        Farm.Plot small = new Farm.Plot(WATER, Direction.EAST, 1);
        assertTrue(small.inside(small.frame()));
        assertFalse(small.grown().inside(small.frame()));
        assertTrue(small.grown().inside(small.grown().grown().frame()));
    }

    @Test
    void remembersTheSameWorkOnce() {
        Farm farm = new Farm();
        for (String what : new String[] {"a", "b", "b", "c", "d"}) {
            farm.did(what);
        }
        assertEquals(List.of(new Farm.Did("d", 1), new Farm.Did("c", 1), new Farm.Did("b", 2)), List.copyOf(farm.did));
    }

    private static Map<String, Integer> of(Object... pairs) {
        Map<String, Integer> all = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            all.put((String)pairs[i], (Integer)pairs[i + 1]);
        }
        return all;
    }

    @Test
    void sowsOneKindToARow() {
        assertEquals(List.of("wheat", "carrot", "wheat"), Farm.sow(List.of(of(), of(), of()), of("wheat", 9, "carrot", 2)));
        assertEquals(List.of("wheat", "carrot"), Farm.sow(List.of(of("wheat", 3), of()), of("carrot", 1)));
    }

    @Test
    void aNewKindTakesOverOneRowAndKeepsIt() {
        List<String> first = Farm.sow(List.of(of("wheat", 4), of("wheat", 4), of("wheat", 4)), of("melon", 1));
        assertEquals(1, first.stream().filter("melon"::equals).count());
        assertEquals(first, Farm.sow(first.stream().map(kind -> kind.equals("melon") ? of("wheat", 3, "melon", 1) : of("wheat", 4)).toList(), of("melon", 1)));
        // Every row is the only one of its kind: nothing gives way.
        assertEquals(List.of("wheat", "carrot"), Farm.sow(List.of(of("wheat", 4), of("carrot", 4)), of("melon", 5)));
    }

    @Test
    void withoutSeedsNothingIsSown() {
        assertEquals(Arrays.asList(null, "wheat"), Farm.sow(List.of(of(), of("wheat", 1)), of()));
    }

    @Test
    void isKeptInTheWorld() {
        Farm empty = new Farm();
        empty.load(new CompoundTag(), null);
        assertFalse(empty.exists());
        CompoundTag f = new CompoundTag();
        f.putLong("water", WATER.asLong());
        f.putInt("gate", Direction.WEST.get2DDataValue());
        f.putInt("stage", 99);
        f.putString("known", "wheat_seeds carrot");
        CompoundTag t = new CompoundTag();
        t.put("farm", f);
        Farm farm = new Farm();
        farm.load(t, null);
        CompoundTag again = new CompoundTag();
        farm.save(again, null);
        CompoundTag saved = again.getCompoundOrEmpty("farm");
        assertEquals(WATER.asLong(), saved.getLongOr("water", 0L));
        assertEquals(Farm.STAGES, saved.getIntOr("stage", 0), "a stage there is not is cut off");
        assertEquals(new HashSet<>(List.of("wheat_seeds", "carrot")), new HashSet<>(List.of(saved.getStringOr("known", "").split(" "))));
    }

    @Test
    void theOrderToDigIsKeptAndABrokenOneIsForgotten() {
        DigOrder order = new DigOrder(UUID.randomUUID(), "cobblestone", 100000, 7);
        order.step = DigOrder.Step.BACK;
        order.places = 2;
        DigOrder read = DigOrder.load(order.save());
        assertEquals(DigOrder.MOST, read.number);
        assertEquals(order.whose, read.whose);
        assertEquals("cobblestone 7 BACK 2", read.item + " " + read.had + " " + read.step + " " + read.places);
        assertNull(DigOrder.load(new CompoundTag()));
        CompoundTag broken = order.save();
        broken.putString("step", "FLY");
        assertNull(DigOrder.load(broken));
    }
}
