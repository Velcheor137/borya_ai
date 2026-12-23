package net.donila.friend.tape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.donila.friend.tape.Area.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class FillingTest {
    private static final int GROUND = 64;
    private static final BlockPos HOME = new BlockPos(-20, GROUND + 1, -20);

    /** Flat ground with holes and additions, and a walker who jumps one block up and drops three at most. */
    private static final class World {
        private final Set<BlockPos> holes = new HashSet<>();
        private final Set<BlockPos> added = new HashSet<>();
        private BlockPos at = HOME;

        private boolean solid(BlockPos p) {
            return this.added.contains(p) || p.getY() <= GROUND && !this.holes.contains(p);
        }

        private boolean stands(BlockPos p) {
            return this.solid(p.below()) && !this.solid(p) && !this.solid(p.above());
        }

        private void hole(Part part) {
            BlockPos.betweenClosed(part.x1(), part.y1(), part.z1(), part.x2(), part.y2(), part.z2()).forEach(p -> this.holes.add(p.immutable()));
        }

        private void put(Part part) {
            BlockPos.betweenClosed(part.x1(), part.y1(), part.z1(), part.x2(), part.y2(), part.z2()).forEach(p -> this.added.add(p.immutable()));
        }

        private Set<BlockPos> walk() {
            Set<BlockPos> been = new HashSet<>(Set.of(this.at));
            ArrayDeque<BlockPos> queue = new ArrayDeque<>(been);
            while (!queue.isEmpty()) {
                BlockPos from = queue.poll();
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos to = from.relative(side);
                    if (this.stands(to.above()) && !this.solid(from.above(2))) {
                        to = to.above();
                    } else {
                        for (int down = 0; down < 3 && !this.solid(to) && !this.solid(to.above()) && !this.stands(to); down++) {
                            to = to.below();
                        }
                    }
                    if (this.stands(to) && Math.abs(to.getX()) < 25 && Math.abs(to.getZ()) < 25 && been.add(to)) {
                        queue.add(to);
                    }
                }
            }
            return been;
        }

        private boolean goes(BlockPos target, boolean remove) {
            BlockPos stand = this.walk().stream().filter(s -> !s.equals(target) && !s.above().equals(target) && !s.below().equals(target))
                .filter(s -> !remove || s.getY() <= target.getY())
                .filter(s -> s.getBottomCenter().add(0.0, 1.62, 0.0).distanceTo(target.getCenter()) <= 4.5)
                .min(java.util.Comparator.comparingDouble(s -> s.distSqr(this.at))).orElse(null);
            if (stand != null) {
                this.at = stand;
            }
            return stand != null;
        }
    }

    /** Fills the way Borya does, with a break in the middle, and returns what he could not reach. */
    private static Set<BlockPos> fill(World world, Area area) {
        Set<BlockPos> laid = new HashSet<>();
        Set<BlockPos> left = new HashSet<>();
        Filling filling = Filling.plan(area, p -> !world.solid(p), world::stands, HOME);
        for (int turn = 0; turn < 20000; turn++) {
            if (turn == area.cells() / 2) {
                filling = Filling.again(area, filling.steps(), filling.tower(), p -> !world.solid(p), world.at);
            }
            Filling.Next next = filling.next(p -> !world.solid(p) && !left.contains(p), p -> laid.contains(p) && !left.contains(p), p -> false, world.at, false);
            if (next == null) {
                assertTrue(world.walk().contains(HOME), "no way home from " + world.at.toShortString());
                assertTrue(laid.isEmpty() || left.containsAll(laid), "the temporary stairs are left: " + laid);
                return left;
            }
            if (!world.goes(next.at(), next.kind() == Filling.Kind.REMOVE)) {
                left.add(next.at());
                continue;
            }
            switch (next.kind()) {
                case REMOVE -> {
                    world.added.remove(next.at());
                    laid.remove(next.at());
                }
                case STEP -> {
                    assertFalse(area.has(next.at()));
                    world.added.add(next.at());
                    laid.add(next.at());
                }
                default -> world.added.add(next.at());
            }
            assertTrue(world.walk().contains(HOME), "no way home after " + next);
        }
        throw new AssertionError("does not end");
    }

    private static void whole(World world, Part... parts) {
        Area area = new Area(List.of(parts));
        assertEquals(Set.of(), fill(world, area));
        assertTrue(area.layers(area.bottom(), area.top()).allMatch(world::solid));
    }

    private static Part above(int x1, int z1, int x2, int z2, int high) {
        return new Part(x1, GROUND + 1, z1, x2, GROUND + high, z2);
    }

    @Test
    void aFloorAndAWallAreBuilt() {
        whole(new World(), above(0, 0, 9, 9, 1));
        whole(new World(), above(0, 0, 9, 0, 4));
        whole(new World(), above(0, 0, 9, 0, 12));
        whole(new World(), above(0, 0, 0, 6, 12));
    }

    @Test
    void aTallCubeAndAPillarAreBuiltAndHeComesDown() {
        whole(new World(), above(0, 0, 4, 4, 14));
        whole(new World(), above(0, 0, 0, 0, 11));
        whole(new World(), above(0, 0, 1, 1, 9));
    }

    @Test
    void aDeepPitIsFilled() {
        for (Part pit : List.of(new Part(0, GROUND - 9, 0, 4, GROUND, 4), new Part(0, GROUND - 12, 0, 1, GROUND, 1), new Part(0, GROUND - 2, 0, 7, GROUND, 7))) {
            World world = new World();
            world.hole(pit);
            whole(world, pit);
        }
    }

    @Test
    void aFigureOfSeveralPartsIsBuilt() {
        whole(new World(), above(0, 0, 9, 1, 8), above(0, 2, 1, 9, 8));
        whole(new World(), above(0, 0, 2, 2, 8), above(8, 0, 10, 2, 6));
        whole(new World(), above(0, 0, 6, 6, 3), new Part(2, GROUND + 4, 2, 4, GROUND + 9, 4));
    }

    @Test
    void aTunnelIsFilledFromTheFarEnd() {
        World world = new World();
        world.put(above(-1, -1, 13, 3, 4));
        Part tunnel = above(0, 0, 13, 2, 3);
        BlockPos.betweenClosed(tunnel.x1(), tunnel.y1(), tunnel.z1(), tunnel.x2(), tunnel.y2(), tunnel.z2()).forEach(p -> world.added.remove(p.immutable()));
        whole(world, tunnel);
    }

    @Test
    void whatIsAlreadyThereStays() {
        World world = new World();
        world.put(above(1, 1, 3, 3, 2));
        Set<BlockPos> before = new HashSet<>(world.added);
        whole(world, above(0, 0, 5, 5, 6));
        assertTrue(world.added.containsAll(before));
    }

    @Test
    void aClosedCaveIsGivenUp() {
        World world = new World();
        Part cave = new Part(0, GROUND - 12, 0, 3, GROUND - 9, 3);
        world.hole(cave);
        assertEquals(cave.volume(), fill(world, new Area(List.of(cave))).size());
    }

    @Test
    void whenHeGivesUpOnlyTheStairsGo() {
        Area area = new Area(List.of(above(0, 0, 4, 4, 10)));
        World world = new World();
        Filling filling = Filling.plan(area, p -> !world.solid(p), world::stands, HOME);
        List<BlockPos> tower = new ArrayList<>(filling.tower());
        assertFalse(tower.isEmpty());
        Filling.Next next = filling.next(p -> true, tower::contains, p -> false, HOME, true);
        assertNotNull(next);
        assertEquals(Filling.Kind.REMOVE, next.kind());
        assertEquals(area.top() + 1, next.at().getY());
        assertEquals(null, filling.next(p -> true, p -> false, p -> false, HOME, true));
    }

    @Test
    void aBlockThatFailedIsTriedLater() {
        Area area = new Area(List.of(above(0, 0, 0, 0, 1)));
        Filling filling = Filling.plan(area, p -> true, p -> true, HOME);
        assertEquals(Filling.Kind.WAIT, filling.next(p -> true, p -> false, p -> true, HOME, false).kind());
    }
}
