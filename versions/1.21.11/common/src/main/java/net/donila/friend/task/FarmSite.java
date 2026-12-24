package net.donila.friend.task;

import java.util.List;
import net.donila.friend.home.BoryaBed;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.life.Farm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap.Types;

/** Looks for level ground for the farm near the home: nothing of the player's may stand there. */
public final class FarmSite {
    private static final int FAR = 42;
    private static final int STEP = 3;
    private static final int AT_ONCE = 60;
    private static final double FROM_HOME = 8.0;
    private static final int UNEVEN = 14;
    private static final double APART = 12.0;
    private final HomeMemory.Home home;
    private final List<BlockPos> refused;
    /** First a place where the farm can become big, then any. */
    private int stage = Farm.STAGES;
    private int index;
    private Farm.Plot best;
    private double price = Double.MAX_VALUE;

    public FarmSite(HomeMemory.Home home, List<BlockPos> refused) {
        this.home = home;
        this.refused = List.copyOf(refused);
    }

    /** @return the best place once everything has been looked through, until then {@code null} */
    public Farm.Plot next(ServerLevel world) {
        int side = 2 * FAR / STEP + 1;
        for (int i = 0; i < AT_ONCE && this.index < side * side; i++, this.index++) {
            int x = (int)Math.floor(this.home.x()) - FAR + this.index % side * STEP;
            int z = (int)Math.floor(this.home.z()) - FAR + this.index / side * STEP;
            double far = BlockStock.offFromEdgeHome(this.home, x, z);
            if (far < FROM_HOME || far >= this.price) {
                continue;
            }
            Farm.Plot plot = at(world, x, z, BlockPos.containing(this.home.x(), 0.0, this.home.z()), this.stage);
            if (plot == null || this.refused.stream().anyMatch(old -> old.closerThan(plot.water(), APART))) {
                continue;
            }
            int uneven = uneven(world, plot, null, this.home);
            if (uneven >= 0 && far + uneven * 2.0 < this.price) {
                this.price = far + uneven * 2.0;
                this.best = plot;
            }
        }
        if (this.index < side * side) {
            return null;
        }
        this.index = 0;
        this.stage = this.stage == 1 ? Farm.STAGES : 1;
        return this.best == null ? null : new Farm.Plot(this.best.water(), this.best.gate(), 1);
    }

    private static Farm.Plot at(ServerLevel world, int x, int z, BlockPos toward, int stage) {
        if (!world.hasChunk(x >> 4, z >> 4)) {
            return null;
        }
        BlockPos ground = new BlockPos(x, world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        Direction gate = Direction.getApproximateNearest(toward.getX() - x, 0.0, toward.getZ() - z);
        return new Farm.Plot(ground, gate.getAxis().isHorizontal() ? gate : Direction.NORTH, stage);
    }

    /** The place the player has pointed at, or the nearest one beside it. */
    public static Farm.Plot near(ServerLevel world, BlockPos where, BlockPos toward, HomeMemory.Home home) {
        Farm.Plot best = null;
        double price = Double.MAX_VALUE;
        for (int stage : new int[] {Farm.STAGES, 1}) {
            for (int dx = -6; dx <= 6 && (best == null || stage > 1); dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    Farm.Plot plot = at(world, where.getX() + dx, where.getZ() + dz, toward, stage);
                    int uneven = plot == null || Math.abs(plot.water().getY() - where.getY()) > 4 ? -1 : uneven(world, plot, null, home);
                    if (uneven >= 0 && uneven + Math.hypot(dx, dz) < price) {
                        price = uneven + Math.hypot(dx, dz);
                        best = new Farm.Plot(plot.water(), plot.gate(), 1);
                    }
                }
            }
        }
        return best;
    }

    /**
     * @param old the part that is there already
     * @return how many blocks have to be dug off or filled in, or -1 when a farm cannot be here: a slope, trees, water, a building
     */
    static int uneven(ServerLevel world, Farm.Plot plot, Farm.Plot old, HomeMemory.Home home) {
        Placed placed = Placed.of(world);
        int y = plot.water().getY();
        int uneven = 0;
        for (BlockPos g : BlockPos.betweenClosed(plot.frame().x1() - 1, y, plot.frame().z1() - 1, plot.frame().x2() + 1, y, plot.frame().z2() + 1)) {
            if (old != null && old.covers(g, 0)) {
                continue;
            }
            if (!world.hasChunk(g.getX() >> 4, g.getZ() >> 4)) {
                return -1;
            }
            for (int up = -1; up <= 3; up++) {
                if (placed.exists(g.above(up))) {
                    return -1;
                }
            }
            if (!plot.covers(g, 0)) {
                continue;
            }
            int top = world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, g.getX(), g.getZ()) - 1;
            if (Math.abs(top - y) > 1 || world.getHeight(Types.MOTION_BLOCKING, g.getX(), g.getZ()) - 1 != top || !world.getBlockState(g.atY(top)).is(BlockTags.DIRT)
                || home != null && BoryaBed.inHome(home, g.above()) || top != y && ++uneven > UNEVEN) {
                return -1;
            }
        }
        return uneven;
    }
}
