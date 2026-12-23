package net.donila.friend.tape;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.donila.friend.home.Placed;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The building the player is looking at: all the blocks put by people that touch each other. */
public final class House {
    static final int FAR = 24;
    static final int LEAST = 8;

    private House() {
    }

    static Set<BlockPos> grow(BlockPos from, Predicate<BlockPos> built, int most) {
        Set<BlockPos> all = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        if (built.test(from)) {
            all.add(from.immutable());
            queue.add(from.immutable());
        }
        while (!queue.isEmpty() && all.size() < most) {
            for (BlockPos n : BlockPos.betweenClosed(queue.peek().offset(-1, -1, -1), queue.peek().offset(1, 1, 1))) {
                if (Math.abs(n.getX() - from.getX()) <= FAR && Math.abs(n.getY() - from.getY()) <= FAR && Math.abs(n.getZ() - from.getZ()) <= FAR
                    && !all.contains(n) && built.test(n)) {
                    all.add(n.immutable());
                    queue.add(n.immutable());
                }
            }
            queue.poll();
        }
        return all;
    }

    /** @return the cells of the building with the air inside it, or {@code null} when there is no building or it is too big */
    public static Map<BlockPos, BlockState> at(ServerLevel world, BlockPos look) {
        Placed placed = Placed.of(world);
        Set<BlockPos> walls = grow(look, p -> placed.exists(p) && !world.getBlockState(p).isAir(), Blueprint.MOST);
        return walls.size() < LEAST || walls.size() >= Blueprint.MOST ? null : cells(world, Blueprint.bounds(walls), walls::contains);
    }

    /** Everything in the box; without {@code own} what grows and lies there by itself is taken as well. */
    public static Map<BlockPos, BlockState> cells(ServerLevel world, Area.Part box, Predicate<BlockPos> own) {
        if (box.volume() > Blueprint.MOST) {
            return null;
        }
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(box.x1(), box.y1(), box.z1(), box.x2(), box.y2(), box.z2())) {
            BlockState state = world.getBlockState(p);
            if (own.test(p) && state.getFluidState().isEmpty() && !Blueprint.materials(state).isEmpty()) {
                cells.put(p.immutable(), state);
            } else if (state.isAir() || !state.isSolid()) {
                cells.put(p.immutable(), Blocks.AIR.defaultBlockState());
            }
        }
        return cells;
    }
}
