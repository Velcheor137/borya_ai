package net.donila.friend.tape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the player has measured off: a figure made of boxes. Cells common to several boxes are counted once. */
public final class Area {
    public static final int MOST_PARTS = 48;
    public static final int MOST_SIDE = 48;
    public static final int MOST_CELLS = 32768;
    private static final List<Direction> ROUND = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    /** One box, both corners included. */
    public record Part(int x1, int y1, int z1, int x2, int y2, int z2) {
        public static Part of(BlockPos a, BlockPos b) {
            return new Part(
                Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())
            );
        }

        public int size(Direction.Axis axis) {
            return switch (axis) {
                case X -> this.x2 - this.x1 + 1;
                case Y -> this.y2 - this.y1 + 1;
                case Z -> this.z2 - this.z1 + 1;
            };
        }

        public int volume() {
            return this.size(Direction.Axis.X) * this.size(Direction.Axis.Y) * this.size(Direction.Axis.Z);
        }

        public boolean has(int x, int y, int z) {
            return x >= this.x1 && x <= this.x2 && y >= this.y1 && y <= this.y2 && z >= this.z1 && z <= this.z2;
        }

        /** Moves one side out, or in when {@code by} is negative; at least one block and at most {@link #MOST_SIDE} are left. */
        public Part grow(Direction side, int by) {
            int size = this.size(side.getAxis());
            int step = Math.clamp(size + by, 1, MOST_SIDE) - size;
            return switch (side) {
                case WEST -> new Part(this.x1 - step, this.y1, this.z1, this.x2, this.y2, this.z2);
                case EAST -> new Part(this.x1, this.y1, this.z1, this.x2 + step, this.y2, this.z2);
                case DOWN -> new Part(this.x1, this.y1 - step, this.z1, this.x2, this.y2, this.z2);
                case UP -> new Part(this.x1, this.y1, this.z1, this.x2, this.y2 + step, this.z2);
                case NORTH -> new Part(this.x1, this.y1, this.z1 - step, this.x2, this.y2, this.z2);
                case SOUTH -> new Part(this.x1, this.y1, this.z1, this.x2, this.y2, this.z2 + step);
            };
        }

        /** Whether they lie over each other or nearer than {@code gap} blocks, seen from above. */
        public boolean beside(Part o, int gap) {
            return this.x1 <= o.x2 + gap && this.x2 >= o.x1 - gap && this.z1 <= o.z2 + gap && this.z2 >= o.z1 - gap;
        }

        public AABB box() {
            return new AABB(this.x1, this.y1, this.z1, this.x2 + 1.0, this.y2 + 1.0, this.z2 + 1.0);
        }

        boolean touches(Part o) {
            int x = Math.max(this.x1, o.x1) - Math.min(this.x2, o.x2);
            int y = Math.max(this.y1, o.y1) - Math.min(this.y2, o.y2);
            int z = Math.max(this.z1, o.z1) - Math.min(this.z2, o.z2);
            return Math.max(x, 0) + Math.max(y, 0) + Math.max(z, 0) <= 1;
        }

        boolean sane() {
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (this.size(axis) < 1 || this.size(axis) > MOST_SIDE) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Steps he leaves for himself, and how low he may stand over every cell to be able to climb out. */
    public record Plan(Set<BlockPos> steps, Map<BlockPos, Integer> floors) {
    }

    private record Pit(Set<BlockPos> cells, List<BlockPos> chain) {
    }

    private final List<Part> parts;
    private final int top;
    private final int bottom;
    private final Map<Integer, List<BlockPos>> layers = new HashMap<>();
    private final int cells;

    public Area(List<Part> parts) {
        this.parts = List.copyOf(parts);
        this.top = parts.stream().mapToInt(Part::y2).max().orElse(0);
        this.bottom = parts.stream().mapToInt(Part::y1).min().orElse(0);
        int all = 0;
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            List<Part> before = parts.subList(0, i);
            for (int y = part.y1; y <= part.y2; y++) {
                List<BlockPos> layer = this.layers.computeIfAbsent(y, key -> new ArrayList<>());
                for (int x = part.x1; x <= part.x2; x++) {
                    for (int z = part.z1; z <= part.z2; z++) {
                        if (!has(before, x, y, z)) {
                            layer.add(new BlockPos(x, y, z));
                            all++;
                        }
                    }
                }
            }
        }
        this.cells = all;
    }

    private static boolean has(List<Part> parts, int x, int y, int z) {
        for (Part part : parts) {
            if (part.has(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** @return what is wrong, in Russian for the translation, or an empty string */
    public static String wrong(List<Part> parts) {
        if (parts.isEmpty()) {
            return "Сначала выдели участок";
        }
        if (parts.size() > MOST_PARTS) {
            return "Слишком много частей";
        }
        long all = 0L;
        for (Part part : parts) {
            if (!part.sane()) {
                return "Сторона не длиннее 48 блоков";
            }
            all += part.volume();
        }
        return all > MOST_CELLS ? "Слишком большой участок" : "";
    }

    public List<Part> parts() {
        return this.parts;
    }

    public int cells() {
        return this.cells;
    }

    public int top() {
        return this.top;
    }

    public int bottom() {
        return this.bottom;
    }

    public List<BlockPos> layer(int y) {
        return this.layers.getOrDefault(y, List.of());
    }

    Stream<BlockPos> layers(int from, int to) {
        return IntStream.rangeClosed(from, to).boxed().flatMap(y -> this.layer(y).stream());
    }

    public boolean has(BlockPos p) {
        return has(this.parts, p.getX(), p.getY(), p.getZ());
    }

    public double distance(double x, double y, double z) {
        return Math.sqrt(this.parts.stream().mapToDouble(part -> part.box().distanceToSqr(new Vec3(x, y, z))).min().orElse(0.0));
    }

    /**
     * A spiral of single blocks, one in every layer, each a jump away from the next one. The pit is dug from the top
     * around it, and it is taken away last, from the bottom up.
     *
     * @param open whether one can stand in this cell; the stairs begin beside such a place
     */
    public Plan plan(Predicate<BlockPos> open, BlockPos near) {
        Set<BlockPos> steps = new HashSet<>();
        List<Pit> above = List.of();
        Set<BlockPos> firsts = new HashSet<>();
        for (int y = this.top; y >= this.bottom; y--) {
            List<Pit> now = new ArrayList<>();
            for (Set<BlockPos> cells : pieces(this.layer(y))) {
                List<Pit> over = above.stream().filter(pit -> cells.stream().anyMatch(c -> pit.cells.contains(c.above()))).toList();
                Pit pit = over.isEmpty() ? entrance(cells, open, near) : below(cells, over);
                if (over.isEmpty()) {
                    firsts.add(pit.chain.get(0));
                } else if (!pit.chain.isEmpty()) {
                    // The first step is needed only when there is a second one.
                    pit.chain.stream().skip(1).filter(firsts::remove).forEach(steps::add);
                    steps.add(pit.chain.get(0));
                }
                now.add(pit);
            }
            above = now;
        }
        return this.plan(steps);
    }

    /** The same with stairs that are known already, as after a restart in the middle of the work. */
    public Plan plan(Set<BlockPos> steps) {
        Map<BlockPos, Integer> floors = new HashMap<>();
        for (int y = this.top; y >= this.bottom; y--) {
            for (Set<BlockPos> cells : pieces(this.layer(y))) {
                // Without a step in this layer he stays where the last one is.
                int floor = cells.stream().anyMatch(steps::contains) ? y
                    : cells.stream().map(c -> floors.get(c.above())).filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(y);
                cells.forEach(c -> floors.put(c, floor));
            }
        }
        return new Plan(steps, floors);
    }

    private static Pit entrance(Set<BlockPos> cells, Predicate<BlockPos> open, BlockPos near) {
        Comparator<BlockPos> best = Comparator.comparing((BlockPos c) -> !beside(c, cells).stream().anyMatch(n -> open.test(n.above())))
            .thenComparing(c -> -beside(c, cells).size())
            .thenComparing(c -> c.distSqr(near));
        return new Pit(cells, List.of(cells.stream().min(best).orElseThrow()));
    }

    /** Neighbours of the cell in its layer that are outside the pit. */
    private static List<BlockPos> beside(BlockPos c, Set<BlockPos> cells) {
        return ROUND.stream().map(c::relative).filter(n -> !cells.contains(n)).toList();
    }

    private static Pit below(Set<BlockPos> cells, List<Pit> over) {
        for (Pit pit : over) {
            BlockPos next = turn(cells, pit.chain);
            if (next != null) {
                List<BlockPos> chain = new ArrayList<>(List.of(next));
                chain.addAll(pit.chain.subList(0, Math.min(3, pit.chain.size())));
                return new Pit(cells, chain);
            }
        }
        // The pit gets narrower: the stairs go on from its ledge, which is the floor of the pit above.
        for (Pit pit : over) {
            if (!pit.chain.isEmpty()) {
                BlockPos ledge = cells.stream()
                    .filter(c -> beside(c, cells).stream().anyMatch(n -> pit.cells.contains(n.above())))
                    .min(Comparator.comparingDouble(c -> c.distSqr(pit.chain.get(0)))).orElse(null);
                if (ledge != null) {
                    return new Pit(cells, List.of(ledge));
                }
            }
        }
        // Too narrow for stairs: he digs only what he reaches from above.
        return new Pit(cells, List.of());
    }

    /** The next step: always to the right when it is possible. Three steps above must not hang over it. */
    private static BlockPos turn(Set<BlockPos> cells, List<BlockPos> chain) {
        if (chain.isEmpty()) {
            return null;
        }
        BlockPos last = chain.get(0);
        Direction way = Direction.NORTH;
        if (chain.size() > 1) {
            BlockPos before = chain.get(1);
            way = Direction.getApproximateNearest(last.getX() - before.getX(), 0, last.getZ() - before.getZ());
        }
        for (Direction side : List.of(way.getClockWise(), way, way.getCounterClockWise(), way.getOpposite())) {
            BlockPos next = last.relative(side).below();
            if (cells.contains(next) && chain.stream().limit(3).noneMatch(c -> c.getX() == next.getX() && c.getZ() == next.getZ())) {
                return next;
            }
        }
        return null;
    }

    private static List<Set<BlockPos>> pieces(List<BlockPos> layer) {
        Set<BlockPos> left = new HashSet<>(layer);
        List<Set<BlockPos>> pieces = new ArrayList<>();
        for (BlockPos from : layer) {
            if (left.remove(from)) {
                Set<BlockPos> piece = new HashSet<>(Set.of(from));
                ArrayDeque<BlockPos> queue = new ArrayDeque<>(piece);
                while (!queue.isEmpty()) {
                    BlockPos c = queue.poll();
                    for (Direction side : ROUND) {
                        BlockPos n = c.relative(side);
                        if (left.remove(n)) {
                            piece.add(n);
                            queue.add(n);
                        }
                    }
                }
                pieces.add(piece);
            }
        }
        return pieces;
    }

    /** Parts that touch one another make one figure; figures that stand apart are built one after another. */
    List<Area> figures() {
        List<Part> left = new ArrayList<>(this.parts);
        List<Area> all = new ArrayList<>();
        while (!left.isEmpty()) {
            List<Part> figure = new ArrayList<>(List.of(left.removeFirst()));
            for (int i = 0; i < figure.size(); i++) {
                Part one = figure.get(i);
                List<Part> more = left.stream().filter(one::touches).toList();
                left.removeAll(more);
                figure.addAll(more);
            }
            all.add(new Area(figure));
        }
        return all;
    }

    public int[] save() {
        int[] all = new int[this.parts.size() * 6];
        for (int i = 0; i < this.parts.size(); i++) {
            Part p = this.parts.get(i);
            System.arraycopy(new int[] {p.x1, p.y1, p.z1, p.x2, p.y2, p.z2}, 0, all, i * 6, 6);
        }
        return all;
    }

    public static List<Part> load(int[] all) {
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i + 5 < all.length && parts.size() <= MOST_PARTS; i += 6) {
            parts.add(new Part(all[i], all[i + 1], all[i + 2], all[i + 3], all[i + 4], all[i + 5]));
        }
        return parts;
    }
}
