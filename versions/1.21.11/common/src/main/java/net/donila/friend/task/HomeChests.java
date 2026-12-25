package net.donila.friend.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.donila.friend.box.Box;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.BoryaBed;
import net.donila.friend.home.HomeMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** The common chests of the home. His own secret ones, trapped ones and parts of a machine with hoppers are left alone. */
public final class HomeChests {
    private static final double FAR = 96.0;
    /** A home that has no walls yet. */
    private static final int AROUND = 16;

    private HomeChests() {
    }

    /** Whether there is a home and it is not too far to go there. */
    public static boolean reaches(BoryaEntity who) {
        HomeMemory.Home home = who.home().home();
        return home != null && who.level() instanceof ServerLevel world && Math.hypot(who.getX() - home.x(), who.getZ() - home.z()) <= FAR
            && world.isLoaded(BlockPos.containing(home.x(), home.lower(), home.z()));
    }

    private static boolean inside(HomeMemory.Home home, BlockPos p) {
        return home.cornerX().length >= 3 ? BoryaBed.inHome(home, p)
            : Math.hypot(p.getX() + 0.5 - home.x(), p.getZ() + 0.5 - home.z()) <= AROUND && p.getY() >= home.lower() - 1 && p.getY() <= home.top();
    }

    /** Column by column, in every column from the top down; a double chest is there once. */
    public static List<BlockPos> all(BoryaEntity who, ServerLevel world) {
        HomeMemory.Home home = who.home().home();
        List<BlockPos> all = new ArrayList<>();
        if (home == null) {
            return all;
        }
        double wide = AROUND;
        for (int i = 0; i < home.cornerX().length; i++) {
            wide = Math.max(wide, Math.max(Math.abs(home.cornerX()[i] - home.x()), Math.abs(home.cornerZ()[i] - home.z())));
        }
        for (int cx = (int)Math.floor(home.x() - wide) >> 4; cx <= (int)Math.floor(home.x() + wide) >> 4; cx++) {
            for (int cz = (int)Math.floor(home.z() - wide) >> 4; cz <= (int)Math.floor(home.z() + wide) >> 4; cz++) {
                if (world.hasChunk(cx, cz)) {
                    for (BlockEntity one : world.getChunk(cx, cz).getBlockEntities().values()) {
                        BlockPos p = one.getBlockPos();
                        if ((one instanceof ChestBlockEntity || one instanceof BarrelBlockEntity) && inside(home, p) && !hoppers(world, p)
                            && Box.half(world, p).stream().noneMatch(half -> all.contains(half) || hoppers(world, half)) && Box.at(world, p) != null) {
                            all.add(p.immutable());
                        }
                    }
                }
            }
        }
        all.sort(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ).thenComparingInt(p -> -p.getY()));
        return all;
    }

    private static boolean hoppers(ServerLevel world, BlockPos p) {
        return Direction.stream().anyMatch(side -> world.getBlockState(p.relative(side)).getBlock() instanceof HopperBlock);
    }

    /** Where these things go: beside their like, or else where there is room. @return {@code null} when every chest is full */
    static BlockPos into(BoryaEntity who, ServerLevel world, Set<Item> things) {
        BlockPos best = null;
        boolean like = false;
        for (BlockPos p : all(who, world)) {
            Container box = Box.at(world, p);
            boolean same = fits(box, things);
            if ((same || !like && ClearsArea.roomIn(box)) && (best == null || same && !like || p.distSqr(who.blockPosition()) < best.distSqr(who.blockPosition()))) {
                best = p;
                like = same;
            }
        }
        return best;
    }

    private static boolean fits(Container box, Set<Item> things) {
        boolean room = ClearsArea.roomIn(box);
        return Box.has(box, s -> things.contains(s.getItem()) && (room || s.getCount() < s.getMaxStackSize()));
    }

    /** A place for one more chest: beside the others, by his bed or in the middle of the home. */
    static BlockPos place(BoryaEntity who, ServerLevel world) {
        HomeMemory.Home home = who.home().home();
        List<BlockPos> near = new ArrayList<>(all(who, world));
        if (who.bed().where() != null) {
            near.add(who.bed().where());
        }
        near.add(BlockPos.containing(home.x(), home.lower(), home.z()));
        near.add(BlockPos.containing(home.x(), home.lower() + 1, home.z()));
        for (BlockPos p : near) {
            BlockPos free = world.isLoaded(p) ? WoodenThings.whereSetDown(world, who, p) : null;
            if (free != null && inside(home, free)) {
                return free;
            }
        }
        return null;
    }
}
