package net.donila.friend.task;

import net.donila.friend.move.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap.Types;

/** Open water around with a dry place beside it: for the fishing rod and for the bucket. */
final class Shore {
    private static final int STEP = 2;
    private static final int LEVEL = 16;

    record Spot(BlockPos water, BlockPos bank) {
    }

    private Shore() {
    }

    static boolean open(ServerLevel world, BlockPos p) {
        return world.getFluidState(p).isSource() && world.getFluidState(p).is(FluidTags.WATER) && world.getBlockState(p.above()).isAir();
    }

    /**
     * @param around how many of the four sides of it must be open water too
     * @param from the least distance between the bank and the water
     */
    static Spot find(ServerLevel world, BlockPos at, int far, int around, double from, double to, float height) {
        for (int r = 0; r <= far; r += STEP) {
            for (int dx = -r; dx <= r; dx += STEP) {
                for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? STEP : Math.max(STEP, 2 * r)) {
                    int x = at.getX() + dx;
                    int z = at.getZ() + dz;
                    if (!world.hasChunk(x >> 4, z >> 4)) {
                        continue;
                    }
                    BlockPos p = new BlockPos(x, world.getHeight(Types.WORLD_SURFACE, x, z) - 1, z);
                    if (Math.abs(p.getY() - at.getY()) > LEVEL || !open(world, p)
                        || Direction.Plane.HORIZONTAL.stream().filter(side -> open(world, p.relative(side))).count() < around) {
                        continue;
                    }
                    BlockPos bank = bank(world, p, from, to, height);
                    if (bank != null) {
                        return new Spot(p, bank);
                    }
                }
            }
        }
        return null;
    }

    static BlockPos bank(ServerLevel world, BlockPos p, double from, double to, float height) {
        int r = (int)Math.ceil(to);
        for (BlockPos b : BlockPos.betweenClosed(p.offset(-r, 1, -r), p.offset(r, 2, r))) {
            double far = Math.hypot(b.getX() - p.getX(), b.getZ() - p.getZ());
            if (far >= from && far <= to && world.isLoaded(b) && !world.getFluidState(b.below()).is(FluidTags.WATER) && Terrain.standable(world, b, height)) {
                return b.immutable();
            }
        }
        return null;
    }
}
