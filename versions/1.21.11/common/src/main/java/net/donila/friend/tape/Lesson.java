package net.donila.friend.tape;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** «Смотри, как надо»: remembers the blocks of the player in their order and finds what repeats in them. */
public final class Lesson {
    public static final int LONG = 1200;
    /** So long after the last block he thinks that the player has shown everything. */
    public static final int QUIET = 80;
    static final int TIMES = 3;
    static final int MOST = 128;
    public final UUID whose;
    public final long until;
    public long last;
    private final List<Put> put = new ArrayList<>();

    public record Put(BlockPos at, BlockState state) {
    }

    /** @param group the blocks of one repeat, @param by the shift to the next one */
    public record Pattern(List<Put> group, BlockPos by) {
        /** The next repeats; on uneven ground a fence goes up and down with it. */
        public Map<BlockPos, BlockState> more(int times, Function<BlockPos, BlockState> world) {
            Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
            boolean ground = this.by.getY() == 0 && this.group.stream().allMatch(one -> world.apply(one.at().below()).isSolid());
            for (int n = 1; n <= times; n++) {
                BlockPos shift = this.by.multiply(n);
                int up = 0;
                if (ground) {
                    BlockPos first = this.group.get(0).at().offset(shift);
                    while (up < 3 && world.apply(first.above(up)).isSolid()) {
                        up++;
                    }
                    while (up > -3 && up <= 0 && !world.apply(first.above(up).below()).isSolid()) {
                        up--;
                    }
                }
                for (Put one : this.group) {
                    cells.put(one.at().offset(shift).above(up), one.state());
                }
            }
            return cells;
        }
    }

    public Lesson(UUID whose, long now) {
        this.whose = whose;
        this.until = now + LONG;
        this.last = now;
    }

    public void placed(BlockPos at, BlockState state, long now) {
        this.put.removeIf(one -> one.at().equals(at));
        if (this.put.size() < MOST) {
            this.put.add(new Put(at.immutable(), state));
        }
        this.last = now;
    }

    /** A block the player has taken away again was a mistake. */
    public void broken(BlockPos at) {
        this.put.removeIf(one -> one.at().equals(at));
    }

    public int size() {
        return this.put.size();
    }

    /** @return {@code null} when nothing has repeated at least three times */
    public Pattern pattern() {
        for (int size = 1; size * TIMES <= this.put.size() && size <= 16; size++) {
            // The beginning may have been a mistake: only the last repeats have to agree.
            int from = this.put.size() - size * TIMES;
            BlockPos by = this.put.get(from + size).at().subtract(this.put.get(from).at());
            boolean fits = !by.equals(BlockPos.ZERO);
            for (int i = from + size; fits && i < this.put.size(); i++) {
                Put now = this.put.get(i);
                Put before = this.put.get(i - size);
                BlockPos shift = now.at().subtract(before.at());
                // Along the ground a step up or down is not another direction.
                boolean same = shift.equals(by) || size == 1 && Math.abs(shift.getY()) <= 1 && shift.getX() == by.getX() && shift.getZ() == by.getZ() && (by.getX() != 0 || by.getZ() != 0);
                fits = same && Blueprint.same(now.state(), before.state());
            }
            if (fits) {
                List<Put> group = List.copyOf(this.put.subList(this.put.size() - size, this.put.size()));
                boolean level = this.put.subList(from, this.put.size()).stream().map(one -> one.at().getY()).distinct().count() > 1 && size == 1
                    && !this.put.get(from + 2).at().subtract(this.put.get(from + 1).at()).equals(by);
                return new Pattern(group, level ? new BlockPos(by.getX(), 0, by.getZ()) : by);
            }
        }
        return null;
    }
}
