package net.donila.friend.life;

import java.util.Comparator;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.task.BlockStock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;

/** Free level ground by the home for something small: nothing of the player's stands there and nothing grows on purpose. */
final class Site {
    private static final int FAR = 28;
    private static final int UP = 6;
    /** So much is left free between the home and the thing. */
    private static final int GAP = 2;

    private Site() {
    }

    /** @param half the square goes so far from its middle; @return the middle, the cell above the ground, or {@code null} */
    static BlockPos near(ServerLevel world, HomeMemory.Home home, Farm farm, int half, int high) {
        BlockPos middle = BlockPos.containing(home.x(), home.lower(), home.z());
        return BlockPos.betweenClosedStream(middle.offset(-FAR, 0, -FAR), middle.offset(FAR, 0, FAR)).map(BlockPos::immutable)
            .filter(p -> BlockStock.offFromEdgeHome(home, p.getX(), p.getZ()) >= half + GAP && world.hasChunk(p.getX() >> 4, p.getZ() >> 4))
            .sorted(Comparator.comparingDouble(middle::distSqr))
            .map(p -> new BlockPos(p.getX(), world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ()))
            .filter(p -> Math.abs(p.getY() - home.lower()) <= UP && free(world, farm, p, half, high)).findFirst().orElse(null);
    }

    private static boolean free(ServerLevel world, Farm farm, BlockPos at, int half, int high) {
        Placed placed = Placed.of(world);
        // The heights first: most places fall out here, and it costs nothing.
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                BlockPos p = at.offset(x, 0, z);
                if (!world.hasChunk(p.getX() >> 4, p.getZ() >> 4) || world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) != at.getY()) {
                    return false;
                }
            }
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-half, 0, -half), at.offset(half, 0, half))) {
            BlockState ground = world.getBlockState(p.below());
            if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(Blocks.GRAVEL))
                || !ground.isFaceSturdy(world, p.below(), Direction.UP) || placed.exists(p.below()) || farm.has(world, p)) {
                return false;
            }
            for (int up = 0; up < high; up++) {
                BlockState s = world.getBlockState(p.above(up));
                if (!s.isAir() && !(s.canBeReplaced() && s.getFluidState().isEmpty()) || placed.exists(p.above(up))) {
                    return false;
                }
            }
        }
        return true;
    }
}
