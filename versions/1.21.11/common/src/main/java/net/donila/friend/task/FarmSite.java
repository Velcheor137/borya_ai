package net.donila.friend.task;

import java.util.Comparator;
import java.util.List;
import net.donila.friend.craft.Recipes;
import net.donila.friend.home.BoryaBed;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.life.Farm;
import net.donila.friend.tape.Area;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;

/** Looks for level ground for the farm near the home: nothing of the player's may stand there. */
public final class FarmSite {
    private static final int FAR = 42;
    private static final int STEP = 3;
    private static final int AT_ONCE = 60;
    private static final double FROM_HOME = 8.0;
    private static final int UNEVEN = 14;
    private static final double APART = 12.0;
    private static final int ASIDE = 6;

    /** @param uneven how many blocks have to be dug off or filled in; @param wrong why a farm cannot be here, in Russian; @param at what is in the way */
    record Look(int uneven, String wrong, BlockPos at) {
    }

    /** @param plot {@code null} when there is no place, then the rest says why; @param room where the farm may grow, {@code null} when that is not settled */
    public record Found(Farm.Plot plot, Area.Part room, String wrong, BlockPos at) {
    }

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
            int uneven = look(world, plot, null, this.home, false).uneven();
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

    /**
     * The place the player has pointed at, or the nearest one beside it.
     *
     * @param within the area he has marked, the farm stays inside; {@code null} when he has only pointed
     */
    public static Found near(ServerLevel world, BlockPos where, BlockPos toward, HomeMemory.Home home, Area.Part within) {
        List<BlockPos> around = BlockPos.betweenClosedStream(
            within == null ? where.offset(-ASIDE, 0, -ASIDE) : new BlockPos(within.x1(), where.getY(), within.z1()),
            within == null ? where.offset(ASIDE, 0, ASIDE) : new BlockPos(within.x2(), where.getY(), within.z2())
        ).map(BlockPos::immutable).sorted(Comparator.comparingDouble(p -> p.distSqr(where))).toList();
        Look wrong = null;
        for (int stage : new int[] {Farm.STAGES, 1}) {
            Farm.Plot best = null;
            double price = Double.MAX_VALUE;
            for (BlockPos p : around) {
                double far = Math.sqrt(p.distSqr(where));
                if (far >= price) {
                    break;
                }
                Farm.Plot plot = at(world, p.getX(), p.getZ(), toward, stage);
                if (plot == null || Math.abs(plot.water().getY() - where.getY()) > 4 || within != null && !plot.inside(within)) {
                    continue;
                }
                Look look = look(world, plot, null, home, true);
                if (look.uneven() >= 0 && look.uneven() + far < price) {
                    price = look.uneven() + far;
                    best = plot;
                } else if (stage == 1 && wrong == null) {
                    wrong = look;
                }
            }
            if (best != null) {
                return new Found(new Farm.Plot(best.water(), best.gate(), 1), within != null ? within : stage > 1 ? best.frame() : null, "", null);
            }
        }
        return new Found(null, null, wrong == null ? "слишком неровно" : wrong.wrong(), wrong == null ? null : wrong.at());
    }

    /** Ground one can make a bed of, old beds and paths too. */
    static boolean soil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH);
    }

    private static Look no(String wrong, BlockPos at) {
        return new Look(-1, wrong, at.immutable());
    }

    private static String name(BlockState s) {
        if (!s.getFluidState().isEmpty()) {
            return s.is(Blocks.LAVA) ? "лава" : "вода";
        }
        return Recipes.name(Recipes.id(new ItemStack(s.getBlock())));
    }

    /**
     * @param old the part that is there already
     * @param let the player has given this place: beds, paths and puddles left there are no obstacle, nor is what stands close by
     */
    static Look look(ServerLevel world, Farm.Plot plot, Farm.Plot old, HomeMemory.Home home, boolean let) {
        Placed placed = Placed.of(world);
        int y = plot.water().getY();
        int uneven = 0;
        int most = Math.max(UNEVEN, plot.cells().size() / 4);
        int margin = let ? 0 : 1;
        Area.Part frame = plot.frame();
        for (BlockPos g : BlockPos.betweenClosed(frame.x1() - margin, y, frame.z1() - margin, frame.x2() + margin, y, frame.z2() + margin)) {
            if (old != null && old.covers(g, 0)) {
                continue;
            }
            if (!world.hasChunk(g.getX() >> 4, g.getZ() >> 4)) {
                return no("это слишком далеко", g);
            }
            for (int up = let ? 0 : -1; up <= 3; up++) {
                BlockState s = world.getBlockState(g.above(up));
                // Earth is earth, whoever has put it there.
                if (placed.exists(g.above(up)) && !s.is(BlockTags.DIRT) && !(let && (soil(s) || OwnFarm.crop(s)))) {
                    return no("мешает " + name(s), g.above(up));
                }
            }
            if (!plot.covers(g, 0)) {
                continue;
            }
            if (let && g.equals(plot.water()) && world.getFluidState(g).isSource()) {
                continue;
            }
            int top = world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, g.getX(), g.getZ()) - 1;
            BlockState ground = world.getBlockState(g.atY(top));
            if (Math.abs(top - y) > 1) {
                return no("слишком неровно", g.atY(top));
            }
            if (world.getHeight(Types.MOTION_BLOCKING, g.getX(), g.getZ()) - 1 != top) {
                return no("сверху листва", g.atY(top));
            }
            boolean puddle = let && top <= y && ground.is(Blocks.WATER);
            if (!ground.is(BlockTags.DIRT) && !(let && soil(ground)) && !puddle) {
                return no("тут не земля, а " + name(ground), g.atY(top));
            }
            if (home != null && BoryaBed.inHome(home, g.above())) {
                return no("это уже дом", g);
            }
            if ((top != y || puddle) && ++uneven > most) {
                return no("слишком неровно", g.atY(top));
            }
        }
        return new Look(uneven, "", null);
    }
}
