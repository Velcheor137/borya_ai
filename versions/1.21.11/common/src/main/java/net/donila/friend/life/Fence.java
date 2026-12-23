package net.donila.friend.life;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A hole in a fence: up to three empty cells in a row between its posts. */
public final class Fence {
    private static final int WIDEST = 3;

    private Fence() {
    }

    /** @return the empty cells beginning with this one, or an empty list when it is not the beginning of a hole */
    public static List<BlockPos> hole(ServerLevel world, BlockPos p) {
        for (Direction way : List.of(Direction.EAST, Direction.SOUTH)) {
            if (!post(world, p.relative(way.getOpposite()))) {
                continue;
            }
            List<BlockPos> hole = new ArrayList<>();
            BlockPos at = p;
            while (hole.size() < WIDEST && world.isLoaded(at) && world.isEmptyBlock(at) && world.getBlockState(at.below()).isFaceSturdy(world, at.below(), Direction.UP)) {
                hole.add(at.immutable());
                at = at.relative(way);
            }
            if (!hole.isEmpty() && world.isLoaded(at) && post(world, at)) {
                return hole;
            }
        }
        return List.of();
    }

    private static boolean post(ServerLevel world, BlockPos p) {
        Block block = world.getBlockState(p).getBlock();
        return block instanceof FenceBlock || block instanceof FenceGateBlock;
    }

    /** The fence he has enough of for the hole, or an empty string. */
    public static String material(BoryaEntity who, int count) {
        return Stock.bag(who).entrySet().stream().filter(e -> e.getValue() >= count && Block.byItem(Recipes.item(e.getKey())) instanceof FenceBlock).map(Map.Entry::getKey).findFirst().orElse("");
    }

    public static void mends(BoryaEntity who, ServerLevel world, List<BlockPos> hole, String fence) {
        for (BlockPos p : hole) {
            BlockState state = Block.updateFromNeighbourShapes(Block.byItem(Recipes.item(fence)).defaultBlockState(), world, p);
            if (world.isEmptyBlock(p) && Stock.spend(who, Map.of(fence, 1))) {
                Life.puts(who, world, p, state);
            }
        }
    }
}
