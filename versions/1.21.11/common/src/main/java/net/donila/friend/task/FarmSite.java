package net.donila.friend.task;

import java.util.Set;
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
    private static final String UNEVEN_WORDS = "слишком неровно";

    record Look(int uneven, String wrong, BlockPos at) {
    }

    /** @param plot {@code null} when there is no place, then the rest says why; @param room where the farm may grow, {@code null} when that is not settled */
    public record Found(Farm.Plot plot, Area.Part room, String wrong, BlockPos at) {
    }

    /** {@code null} only when there is a farm */
    private final HomeMemory.Home home;
    /** The farm that gets one more section, {@code null} for the first one. */
    private final Farm farm;
    private final BlockPos middle;
    private final List<BlockPos> refused;
    /** First a place where the farm can become big, then any. */
    private int stage = Farm.STAGES;
    private int index;
    private boolean over;
    private Farm.Plot best;
    private double price = Double.MAX_VALUE;

    public FarmSite(HomeMemory.Home home, List<BlockPos> refused, Farm farm) {
        this.home = home;
        this.farm = farm;
        this.middle = farm != null ? farm.yard().water() : BlockPos.containing(home.x(), 0.0, home.z());
        this.refused = List.copyOf(refused);
    }

    /** @return the best place once everything has been looked through, until then {@code null} */
    public Farm.Plot next(ServerLevel world) {
        int side = 2 * FAR / STEP + 1;
        for (int i = 0; i < AT_ONCE && this.index < side * side; i++, this.index++) {
            int x = this.middle.getX() - FAR + this.index % side * STEP;
            int z = this.middle.getZ() - FAR + this.index / side * STEP;
            double off = this.home == null ? FROM_HOME : BlockStock.offFromEdgeHome(this.home, x, z);
            // One more section lies as near to the farm as it can.
            double far = this.farm == null ? off : Math.hypot(x - this.middle.getX(), z - this.middle.getZ());
            if (off < FROM_HOME || far >= this.price) {
                continue;
            }
            Farm.Plot plot = at(world, x, z, this.home == null ? this.middle : BlockPos.containing(this.home.x(), 0.0, this.home.z()), this.stage);
            if (plot == null || this.farm != null && (!this.farm.noMore(plot.water()).isEmpty() || !this.farm.apart(plot, null)) || this.refused.stream().anyMatch(old -> old.closerThan(plot.water(), APART))) {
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
        this.over = this.stage == 1;
        this.stage = this.stage == 1 ? Farm.STAGES : 1;
        return this.best == null ? null : new Farm.Plot(this.best.water(), this.best.gate(), 1);
    }

    /** Everything has been looked through, for a big farm and for a small one. */
    public boolean over() {
        return this.over;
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
        return near(world, where, toward, home, within, null);
    }

    /** @param farm the farm that gets one more section, or {@code null} */
    public static Found near(ServerLevel world, BlockPos where, BlockPos toward, HomeMemory.Home home, Area.Part within, Farm farm) {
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
                Look look = farm != null && !farm.apart(plot, null) ? no("тут уже моя ферма", p) : look(world, plot, null, home, true);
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

    /**
     * The player has marked a place over a section or beside it: every side goes as far as it can.
     *
     * @return the section with the fence moved, or no plot and what is in the way; with a plot the obstacle is what has kept it from going farther
     */
    public static Found wider(ServerLevel world, Farm farm, Farm.Section own, HomeMemory.Home home, Area.Part area) {
        Farm.Plot now = own.plot();
        Farm.Box want = now.box().towards(now.from(area));
        if (want.equals(now.box())) {
            return new Found(null, null, "тут уже моя ферма, выдели и землю рядом с ней", null);
        }
        // As big as he would have made it himself, so that his chest and the composter stay by the gate.
        Farm.Plot last = own.last();
        Farm.Box box = !last.equals(now) && farm.apart(last, own) && look(world, last, now, home, true).uneven() >= 0 ? last.box() : now.box();
        Look wrong = null;
        boolean moved = false;
        for (int side = 0; side < Farm.Box.SIDES; side++) {
            moved |= want.side(side) > now.box().side(side) && want.side(side) <= box.side(side);
            for (int far = want.side(side); far > box.side(side);) {
                Farm.Plot from = now.wider(box);
                Farm.Plot next = now.wider(box.with(side, far));
                Look look = Math.max(next.box().wide(), next.box().deep()) > Farm.LONGEST ? new Look(-1, "больше мне не управиться", null)
                    : !farm.apart(next, own) ? new Look(-1, "там другой мой участок", null) : look(world, next, from, home, true, farm.adorned);
                if (look.uneven() >= 0 && next.beds() > from.beds()) {
                    box = next.box();
                    moved = true;
                    break;
                }
                if (wrong == null) {
                    wrong = look.uneven() >= 0 ? new Look(-1, "маловато места, добавь ещё хотя бы пару блоков", null) : look;
                }
                // Right up to the obstacle, and not cell by cell.
                int hit = look.at() == null || look.wrong().equals(UNEVEN_WORDS) ? far : Math.abs(side < 2 ? next.x(look.at()) : next.z(look.at()));
                far = Math.min(far, hit) - 1;
            }
        }
        return moved ? new Found(now.wider(box), null, wrong == null ? "" : wrong.wrong(), wrong == null ? null : wrong.at())
            : new Found(null, null, wrong == null ? UNEVEN_WORDS : wrong.wrong(), wrong == null ? null : wrong.at());
    }

    /** Ground one can make a bed of, old beds and paths too. */
    static boolean soil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH);
    }

    /** @param own the section that is going to grow */
    static boolean growing(ServerLevel world, Farm farm, Farm.Section own, HomeMemory.Home home) {
        Farm.Plot now = own.plot();
        // The player has given him the place up to its edge.
        boolean let = own.room() != null;
        return now.stage() < own.last().stage() && farm.apart(now.grown(), own) && look(world, now.grown(), now, home, let).uneven() >= 0;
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
        return look(world, plot, old, home, let, Set.of());
    }

    /** @param own what he has put around the farm himself: his flowers give way to it */
    private static Look look(ServerLevel world, Farm.Plot plot, Farm.Plot old, HomeMemory.Home home, boolean let, Set<Long> own) {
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
                if (placed.exists(g.above(up)) && !(own.contains(g.above(up).asLong()) && s.is(BlockTags.FLOWERS)) && !s.is(BlockTags.DIRT) && !(let && (soil(s) || OwnFarm.crop(s)))) {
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
            // The yard belongs to the home too, and a place the player has given is his to give: the house itself stands in the way as blocks.
            if (!let && home != null && BoryaBed.inHome(home, g.above())) {
                return no("это уже дом", g);
            }
            if ((top != y || puddle) && ++uneven > most) {
                return no("слишком неровно", g.atY(top));
            }
        }
        return new Look(uneven, "", null);
    }
}
