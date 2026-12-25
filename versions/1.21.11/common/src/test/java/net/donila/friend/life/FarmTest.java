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
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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

    private static CompoundTag section(BlockPos water, int stage) {
        CompoundTag t = new CompoundTag();
        t.putLong("water", water.asLong());
        t.putInt("gate", Direction.NORTH.get2DDataValue());
        t.putInt("stage", stage);
        return t;
    }

    private static Farm farm(BlockPos... waters) {
        CompoundTag f = section(waters[0], 3);
        ListTag more = new ListTag();
        for (int i = 1; i < waters.length; i++) {
            more.add(section(waters[i], 1));
        }
        f.put("more", more);
        f.putLongArray("adorned", new long[] {5L, 7L});
        CompoundTag t = new CompoundTag();
        t.put("farm", f);
        Farm farm = new Farm();
        farm.load(t, null);
        return farm;
    }

    @Test
    void severalSectionsAreKeptAndTendedInTurn() {
        Farm first = farm(WATER, WATER.east(20));
        CompoundTag t = new CompoundTag();
        first.save(t, null);
        Farm farm = new Farm();
        farm.load(t, null);
        assertEquals(first.sections(), farm.sections());
        assertEquals(2, farm.sections().size());
        assertEquals(Set.of(5L, 7L), farm.adorned);
        assertEquals(WATER, farm.section().plot().water());
        farm.turns();
        assertEquals(WATER.east(20), farm.section().plot().water());
        assertEquals(WATER, farm.yard().water(), "his things stay at the gate of the oldest section");
        farm.turns();
        assertEquals(WATER, farm.section().plot().water());
        farm.gone();
        assertFalse(farm.exists());
        assertNull(farm.room());
        assertTrue(farm.adorned.isEmpty());
    }

    /** Torches on the fence and lanterns at the gate, both two blocks over the ground, leave no bed without light. */
    @Test
    void noBedOfAnyStageLiesInTheDark() {
        for (int stage = 1; stage <= Farm.STAGES; stage++) {
            Farm.Plot plot = new Farm.Plot(WATER, Direction.NORTH, stage);
            for (BlockPos g : plot.cells()) {
                if (plot.bed(plot.x(g), plot.z(g))) {
                    int light = plot.cells().stream().filter(p -> plot.light(plot.x(p), plot.z(p))).mapToInt(p -> 14 - p.above(2).distManhattan(g.above())).max().orElse(0);
                    int gate = 14 - Math.min(plot.at(1, -plot.end()).above(2).distManhattan(g.above()), plot.at(-1, -plot.end()).above(2).distManhattan(g.above()));
                    assertTrue(Math.max(light, gate) >= 8, "stage " + stage + ", bed " + plot.x(g) + " " + plot.z(g));
                }
            }
        }
    }

    @Test
    void sectionsLieBesideEachOtherAndNotTooFar() {
        Farm farm = farm(WATER);
        Farm.Plot big = new Farm.Plot(WATER.east(14), Direction.NORTH, 3);
        assertTrue(farm.apart(big, null), "three blocks between the fences");
        assertFalse(farm.apart(new Farm.Plot(WATER.east(13), Direction.NORTH, 3), null));
        assertTrue(farm.apart(farm.section().plot(), farm.section()), "it is not in its own way");
        assertTrue(farm.noMore(WATER.east(14)).isEmpty());
        assertFalse(farm.noMore(WATER.east(33)).isEmpty());
        BlockPos[] many = new BlockPos[Farm.MOST + 2];
        Arrays.setAll(many, i -> WATER.south(14 * i));
        Farm full = farm(many);
        assertEquals(Farm.MOST, full.sections().size(), "more than he can look after are cut off");
        assertFalse(full.noMore(WATER).isEmpty());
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
