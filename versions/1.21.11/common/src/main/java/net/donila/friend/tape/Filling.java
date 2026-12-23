package net.donila.friend.tape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * In what order an area is filled so that he always has a way out. Usually layer by layer from the bottom, he rises
 * together with the blocks. Into a deep pit he goes down by steps that stay inside. Beside a tall figure he puts up
 * temporary stairs. What has a ceiling above it is filled from the far end towards the entrance.
 */
public final class Filling {
    /** So deep he jumps down without harm. */
    private static final int LOW = 3;
    private static final int DEEPEST = 64;

    public enum Kind {
        /** A block of the area itself. */
        LAY,
        /** A step of the temporary stairs. */
        STEP,
        /** The temporary stairs go away. */
        REMOVE,
        /** Something is left, but it has to be tried later. */
        WAIT
    }

    public record Next(Kind kind, BlockPos at) {
    }

    private static final class Figure {
        private final Area area;
        private final List<BlockPos> steps;
        private final List<BlockPos> tower;
        private final List<BlockPos> covered;
        /** Everything below this layer is done. */
        private int from;

        private Figure(Area area, Collection<BlockPos> steps, Collection<BlockPos> tower, List<BlockPos> covered) {
            Comparator<BlockPos> down = Comparator.comparingInt((BlockPos p) -> p.getY()).reversed();
            this.area = area;
            this.steps = steps.stream().sorted(down).toList();
            this.tower = tower.stream().sorted(down).toList();
            this.covered = covered;
            this.from = Math.min(area.bottom(), tower.stream().mapToInt(BlockPos::getY).min().orElse(area.bottom()));
        }
    }

    private final List<Figure> figures = new ArrayList<>();

    private Filling() {
    }

    /**
     * @param free nothing solid is in the cell
     * @param open one can stand in the cell
     */
    public static Filling plan(Area area, Predicate<BlockPos> free, Predicate<BlockPos> open, BlockPos near) {
        Filling filling = new Filling();
        for (Area one : area.figures()) {
            Set<BlockPos> steps = Set.of();
            Set<BlockPos> tower = Set.of();
            List<BlockPos> beside = beside(one, area);
            if (one.top() > one.bottom() && beside.stream().anyMatch(n -> open.test(n.above()))) {
                steps = one.plan(open, near).steps();
            } else if (beside.stream().noneMatch(n -> ground(n, free) >= one.top() + 1 - LOW)) {
                tower = tower(one, area, free, near);
            }
            filling.figures.add(new Figure(one, steps, tower, covered(one, free, near)));
        }
        return filling;
    }

    /** The same after a break: the stairs that are half ready stay where they are. */
    public static Filling again(Area area, Set<BlockPos> steps, Set<BlockPos> tower, Predicate<BlockPos> free, BlockPos near) {
        Filling filling = new Filling();
        Set<BlockPos> left = new HashSet<>(tower);
        for (Area one : area.figures()) {
            // The stairs of a figure touch its side, so they are told apart by the distance.
            List<BlockPos> its = left.stream().filter(p -> one.distance(p.getX() + 0.5, one.top() + 0.5, p.getZ() + 0.5) < 2.0).toList();
            its.forEach(left::remove);
            filling.figures.add(new Figure(one, steps.stream().filter(one::has).toList(), its, covered(one, free, near)));
        }
        return filling;
    }

    public Set<BlockPos> steps() {
        Set<BlockPos> all = new HashSet<>();
        this.figures.forEach(f -> all.addAll(f.steps));
        return all;
    }

    public Set<BlockPos> tower() {
        Set<BlockPos> all = new HashSet<>();
        this.figures.forEach(f -> all.addAll(f.tower));
        return all;
    }

    /**
     * @param empty a block can still be laid there and it is worth trying
     * @param laid  a step of the temporary stairs put there by him
     * @param later it did not work a moment ago
     * @param tidy  the work is given up, only the temporary stairs are left to take away
     * @return {@code null} when everything is done
     */
    public Next next(Predicate<BlockPos> empty, Predicate<BlockPos> laid, Predicate<BlockPos> later, BlockPos near, boolean tidy) {
        for (Figure figure : this.figures) {
            Next next = tidy ? null : lay(figure, empty, later, near);
            if (next == null) {
                next = first(figure.tower, laid, later, Kind.REMOVE);
            }
            if (next != null) {
                return next;
            }
        }
        return null;
    }

    private static Next lay(Figure figure, Predicate<BlockPos> empty, Predicate<BlockPos> later, BlockPos near) {
        Next next = first(figure.steps, empty, later, Kind.LAY);
        if (next == null) {
            next = first(figure.covered, empty, later, Kind.LAY);
        }
        for (; next == null && figure.from <= figure.area.top(); figure.from++) {
            int y = figure.from;
            // One step ahead of the layer: from there he gets on top of it.
            next = first(figure.tower.reversed().stream().filter(p -> p.getY() <= y + 1).toList(), empty, later, Kind.STEP);
            if (next == null) {
                List<BlockPos> layer = figure.area.layer(y).stream().filter(empty).toList();
                // Under the steps he cannot jump, so these cells are closed while there is still a way around.
                BlockPos best = layer.stream().filter(later.negate())
                    .min(Comparator.comparing((BlockPos p) -> !figure.steps.contains(p.above()) && !figure.steps.contains(p.above(2))).thenComparing(p -> p.distSqr(near)))
                    .orElse(null);
                next = layer.isEmpty() ? null : best == null ? new Next(Kind.WAIT, null) : new Next(Kind.LAY, best);
            }
            if (next != null) {
                break;
            }
        }
        return next;
    }

    private static Next first(List<BlockPos> order, Predicate<BlockPos> fits, Predicate<BlockPos> later, Kind kind) {
        for (BlockPos p : order) {
            if (fits.test(p)) {
                return later.test(p) ? new Next(Kind.WAIT, null) : new Next(kind, p);
            }
        }
        return null;
    }

    /** Cells around the highest layer. */
    private static List<BlockPos> beside(Area one, Area all) {
        return one.layer(one.top()).stream().flatMap(c -> Direction.Plane.HORIZONTAL.stream().map(c::relative)).filter(n -> !all.has(n)).distinct().toList();
    }

    /** Where one would stand in this column, looking down from here. */
    private static int ground(BlockPos from, Predicate<BlockPos> free) {
        if (!free.test(from)) {
            return Integer.MIN_VALUE;
        }
        for (int down = 1; down <= DEEPEST; down++) {
            if (!free.test(from.below(down))) {
                return from.getY() - down + 1;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** A spiral two by two blocks, flush with the highest part, from the ground up to one block above its top. */
    private static Set<BlockPos> tower(Area one, Area all, Predicate<BlockPos> free, BlockPos near) {
        int top = one.top();
        Area.Part best = null;
        double nearest = 0.0;
        for (BlockPos n : beside(one, all)) {
            for (int[] by : new int[][] {{0, 0}, {-1, 0}, {0, -1}, {-1, -1}}) {
                BlockPos at = n.offset(by[0], 0, by[1]);
                List<BlockPos> four = List.of(at, at.east(), at.south(), at.east().south());
                long flush = four.stream().filter(c -> Direction.Plane.HORIZONTAL.stream().anyMatch(d -> one.has(c.relative(d)))).count();
                boolean pillar = one.layer(top).size() == 1;
                if (flush < (pillar ? 1 : 2) || four.stream().anyMatch(c -> !free.test(c.above()) || !free.test(c.above(2)) || !free.test(c.above(3)))) {
                    continue;
                }
                int low = four.stream().mapToInt(c -> ground(c, free)).min().orElseThrow();
                int high = four.stream().mapToInt(c -> ground(c, free)).max().orElseThrow();
                if (low == Integer.MIN_VALUE || high - low > 1) {
                    continue;
                }
                Area.Part part = new Area.Part(at.getX(), low, at.getZ(), at.getX() + 1, top + 1, at.getZ() + 1);
                double far = at.distSqr(near);
                if (new Area(List.of(part)).layers(low, top + 1).anyMatch(all::has) || best != null && (low < best.y1() || low == best.y1() && far >= nearest)) {
                    continue;
                }
                best = part;
                nearest = far;
            }
        }
        return best == null ? Set.of() : new Area(List.of(best)).plan(p -> true, near).steps();
    }

    /** Cells with a ceiling right above the area, the farthest from the entrance first. */
    private static List<BlockPos> covered(Area one, Predicate<BlockPos> free, BlockPos near) {
        List<BlockPos> covered = new ArrayList<>();
        List<BlockPos> gates = new ArrayList<>();
        for (int y = one.bottom(); y <= one.top(); y++) {
            for (BlockPos c : one.layer(y)) {
                if (!free.test(c)) {
                    continue;
                }
                BlockPos up = c.above();
                while (one.has(up)) {
                    up = up.above();
                }
                if (!free.test(up) || !free.test(up.above())) {
                    covered.add(c);
                }
                if (Direction.stream().map(c::relative).anyMatch(n -> !one.has(n) && free.test(n))) {
                    gates.add(c);
                }
            }
        }
        BlockPos gate = gates.stream().min(Comparator.comparingDouble(c -> c.distSqr(near))).orElse(null);
        if (covered.isEmpty() || gate == null) {
            return covered;
        }
        Map<BlockPos, Integer> way = new HashMap<>(Map.of(gate, 0));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(gate));
        while (!queue.isEmpty()) {
            BlockPos c = queue.poll();
            for (Direction side : Direction.values()) {
                BlockPos n = c.relative(side);
                if (!way.containsKey(n) && one.has(n) && free.test(n)) {
                    way.put(n, way.get(c) + 1);
                    queue.add(n);
                }
            }
        }
        covered.sort(Comparator.comparingInt((BlockPos c) -> -way.getOrDefault(c, 0)).thenComparingInt(BlockPos::getY));
        return covered;
    }
}
