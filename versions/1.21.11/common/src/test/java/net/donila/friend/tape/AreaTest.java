package net.donila.friend.tape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.donila.friend.tape.Area.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class AreaTest {
    private static final int SURFACE = 64;
    private static final double HAND = 4.5;
    private static final double EYES = 1.62;

    private static Part part(int x1, int y1, int z1, int x2, int y2, int z2) {
        return Part.of(new BlockPos(x1, y1, z1), new BlockPos(x2, y2, z2));
    }

    /** Flat ground up to the surface, minus what is dug. */
    private static final class Ground {
        private final Set<BlockPos> dug = new HashSet<>();

        private boolean solid(BlockPos p) {
            return p.getY() <= SURFACE && !this.dug.contains(p);
        }

        private boolean stands(BlockPos feet) {
            return this.solid(feet.below()) && !this.solid(feet) && !this.solid(feet.above());
        }

        private List<BlockPos> steps(BlockPos from) {
            List<BlockPos> next = new ArrayList<>();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos to = from.relative(side);
                if (this.stands(to)) {
                    next.add(to);
                } else if (this.stands(to.above()) && !this.solid(from.above(2))) {
                    next.add(to.above());
                } else if (!this.solid(to) && !this.solid(to.above())) {
                    for (int down = 1; down <= 3; down++) {
                        if (this.stands(to.below(down))) {
                            next.add(to.below(down));
                            break;
                        }
                    }
                }
            }
            return next;
        }

        private Set<BlockPos> walk(BlockPos from) {
            Set<BlockPos> been = new HashSet<>(Set.of(from));
            ArrayDeque<BlockPos> queue = new ArrayDeque<>(been);
            while (!queue.isEmpty()) {
                for (BlockPos to : this.steps(queue.poll())) {
                    if (Math.abs(to.getX()) < 40 && Math.abs(to.getZ()) < 40 && been.add(to)) {
                        queue.add(to);
                    }
                }
            }
            return been;
        }
    }

    private static boolean reaches(BlockPos feet, BlockPos at) {
        return !feet.below().equals(at) && !feet.equals(at) && !feet.above().equals(at)
            && feet.getBottomCenter().add(0.0, EYES, 0.0).distanceTo(at.getCenter()) <= HAND;
    }

    /** Digs the way Borya does and returns the blocks he could not get to. */
    private static List<BlockPos> dig(Area area) {
        Ground ground = new Ground();
        BlockPos home = new BlockPos(-30, SURFACE + 1, -30);
        Area.Plan plan = area.plan(ground::stands, home);
        List<BlockPos> left = new ArrayList<>();
        BlockPos at = home;
        for (int y = area.top(); y >= area.bottom(); y--) {
            List<BlockPos> wait = new ArrayList<>(area.layer(y).stream().filter(c -> !plan.steps().contains(c)).toList());
            boolean moved = true;
            while (moved && !wait.isEmpty()) {
                moved = false;
                Set<BlockPos> can = ground.walk(at);
                for (BlockPos c : List.copyOf(wait)) {
                    BlockPos stand = can.stream().filter(s -> s.getY() >= plan.floors().get(c) && ground.stands(s) && reaches(s, c)).findFirst().orElse(null);
                    if (stand != null) {
                        ground.dug.add(c);
                        wait.remove(c);
                        at = stand;
                        moved = true;
                    }
                }
                assertTrue(ground.walk(at).contains(home), "no way out of " + at.toShortString());
            }
            left.addAll(wait);
        }
        List<BlockPos> steps = plan.steps().stream().sorted(Comparator.comparingInt(BlockPos::getY)).toList();
        for (BlockPos c : steps) {
            BlockPos stand = ground.walk(at).stream().filter(s -> s.getY() >= c.getY() + 1 && reaches(s, c)).findFirst().orElse(null);
            if (stand == null) {
                left.add(c);
            } else {
                ground.dug.add(c);
                at = stand;
                assertTrue(ground.walk(at).contains(home), "no way out after the step " + c.toShortString());
            }
        }
        return left;
    }

    private static List<BlockPos> dig(Part... parts) {
        return dig(new Area(Arrays.asList(parts)));
    }

    @Test
    void commonCellsAreCountedOnce() {
        Area area = new Area(List.of(part(0, 60, 0, 3, 61, 3), part(2, 60, 2, 5, 61, 5)));
        assertEquals(32 + 32 - 8, area.cells());
        assertEquals(28, area.layer(60).size());
        assertTrue(area.has(new BlockPos(5, 61, 5)));
        assertFalse(area.has(new BlockPos(5, 61, 0)));
        assertEquals(0, area.layer(59).size());
    }

    @Test
    void sidesMoveOutAndIn() {
        Part box = part(0, 60, 0, 1, 61, 1);
        assertEquals(part(0, 60, 0, 1, 63, 1), box.grow(Direction.UP, 2));
        assertEquals(part(0, 59, 0, 1, 61, 1), box.grow(Direction.DOWN, 1));
        assertEquals(part(-1, 60, 0, 1, 61, 1), box.grow(Direction.WEST, 1));
        assertEquals(part(0, 60, 0, 1, 61, 0), box.grow(Direction.SOUTH, -1));
        assertEquals(1, box.grow(Direction.NORTH, -5).size(Direction.Axis.Z));
        assertEquals(Area.MOST_SIDE, box.grow(Direction.EAST, 500).size(Direction.Axis.X));
    }

    @Test
    void tooMuchIsRefused() {
        assertFalse(Area.wrong(List.of()).isEmpty());
        assertTrue(Area.wrong(List.of(part(0, 0, 0, 31, 31, 31))).isEmpty());
        assertFalse(Area.wrong(List.of(part(0, 0, 0, 47, 47, 47))).isEmpty());
        assertFalse(Area.wrong(List.of(part(0, 0, 0, 48, 0, 0))).isEmpty());
        assertFalse(Area.wrong(List.of(new Part(5, 0, 0, 1, 0, 0))).isEmpty());
        assertFalse(Area.wrong(List.of(new Part(Integer.MIN_VALUE, 0, 0, Integer.MAX_VALUE, 0, 0))).isEmpty());
        assertFalse(Area.wrong(java.util.Collections.nCopies(Area.MOST_PARTS + 1, part(0, 0, 0, 0, 0, 0))).isEmpty());
    }

    @Test
    void savedPartsComeBack() {
        List<Part> parts = List.of(part(-5, -60, 7, 3, 10, 9), part(1, 2, 3, 4, 5, 6));
        assertEquals(parts, Area.load(new Area(parts).save()));
        assertTrue(Area.load(new int[] {1, 2, 3}).isEmpty());
    }

    @Test
    void aFlatPlaceNeedsNoStairs() {
        Area area = new Area(List.of(part(0, SURFACE, 0, 9, SURFACE, 9)));
        assertTrue(area.plan(p -> true, BlockPos.ZERO).steps().isEmpty());
        assertEquals(List.of(), dig(area));
    }

    @Test
    void everyPitIsDugOutAndLetsHimOut() {
        assertEquals(List.of(), dig(part(0, SURFACE - 9, 0, 4, SURFACE, 4)));
        assertEquals(List.of(), dig(part(0, SURFACE - 14, 0, 1, SURFACE, 1)));
        assertEquals(List.of(), dig(part(0, SURFACE - 11, 0, 9, SURFACE, 2)));
        assertEquals(List.of(), dig(part(0, SURFACE - 4, 0, 11, SURFACE, 11)));
    }

    @Test
    void figuresOfSeveralBoxesAreDugOut() {
        // An angle, a pit that gets narrower, two pits apart, a pit that gets wider.
        assertEquals(List.of(), dig(part(0, SURFACE - 6, 0, 9, SURFACE, 2), part(0, SURFACE - 6, 0, 2, SURFACE, 9)));
        assertEquals(List.of(), dig(part(0, SURFACE - 3, 0, 9, SURFACE, 9), part(3, SURFACE - 9, 3, 6, SURFACE - 4, 6)));
        assertEquals(List.of(), dig(part(0, SURFACE - 5, 0, 3, SURFACE, 3), part(8, SURFACE - 7, 0, 11, SURFACE, 3)));
        assertEquals(List.of(), dig(part(2, SURFACE - 5, 2, 5, SURFACE, 5), part(0, SURFACE - 9, 0, 7, SURFACE - 6, 7)));
    }

    @Test
    void aNarrowShaftIsDugOnlyAsFarAsHeReaches() {
        List<BlockPos> left = dig(part(0, SURFACE - 9, 0, 0, SURFACE, 0));
        assertFalse(left.isEmpty());
        assertTrue(left.stream().allMatch(c -> c.getY() < SURFACE - 1));
    }

    @Test
    void theStairsAreTheSameAfterARestart() {
        Area area = new Area(List.of(part(0, SURFACE - 3, 0, 9, SURFACE, 9), part(3, SURFACE - 9, 3, 6, SURFACE - 4, 6)));
        Area.Plan plan = area.plan(p -> true, BlockPos.ZERO);
        assertEquals(plan, area.plan(new HashSet<>(plan.steps())));
        assertTrue(area.has(plan.steps().iterator().next()));
    }
}
