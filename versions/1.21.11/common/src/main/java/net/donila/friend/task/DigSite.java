package net.donila.friend.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.move.Terrain;
import net.donila.friend.tape.Area;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;

/** Where to dig what the player has asked for: wild ground within 128 blocks of the player, away from the home and from anything built. */
public final class DigSite {
    public static final int FAR = 128;
    private static final int STEP = 4;
    private static final int AT_ONCE = 80;
    private static final int DEEP = 12;
    private static final double FROM_HOME = 14.0;
    private static final double FROM_PLAYER = 6.0;
    private static final int FROM_BUILT = 6;
    private static final int LONGEST = 30;
    /** What comes out of a block that looks different. */
    private static final Map<Item, Set<Block>> SOURCES = Map.of(
        Items.COBBLESTONE, Set.of(Blocks.STONE),
        Items.STONE, Set.of(Blocks.STONE),
        Items.COBBLED_DEEPSLATE, Set.of(Blocks.DEEPSLATE),
        Items.DIRT, Set.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.PODZOL),
        Items.CLAY_BALL, Set.of(Blocks.CLAY),
        Items.CLAY, Set.of(Blocks.CLAY),
        Items.SNOWBALL, Set.of(Blocks.SNOW_BLOCK),
        Items.FLINT, Set.of(Blocks.GRAVEL)
    );
    private static final Set<Block> OTHER = Set.of(
        Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.MAGMA_BLOCK, Blocks.SOUL_SAND,
        Blocks.SOUL_SOIL, Blocks.END_STONE, Blocks.MUD
    );
    private static final Set<Item> RARE = Set.of(
        Items.DIAMOND, Items.DIAMOND_BLOCK, Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE, Items.EMERALD, Items.EMERALD_BLOCK, Items.EMERALD_ORE, Items.DEEPSLATE_EMERALD_ORE,
        Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, Items.OBSIDIAN, Items.CRYING_OBSIDIAN, Items.GILDED_BLACKSTONE,
        Items.SPONGE, Items.WET_SPONGE, Items.BEACON, Items.DRAGON_EGG, Items.BEDROCK, Items.BUDDING_AMETHYST, Items.REINFORCED_DEEPSLATE, Items.GOLD_BLOCK, Items.SPAWNER
    );

    private final BlockPos from;
    private final Set<Block> blocks;
    private final int number;
    private final HomeMemory.Home home;
    private final BlockPos player;
    private int ring;
    private int index;
    private BlockPos best;
    private int depth;
    private double price = Double.MAX_VALUE;
    private boolean ended;

    public DigSite(BlockPos from, BlockPos player, Item item, int number, HomeMemory.Home home) {
        this.from = from;
        this.player = player;
        this.blocks = sources(item);
        this.number = number;
        this.home = home;
    }

    /** @return the blocks this thing is dug out of, empty when it is not something to dig in the open */
    public static Set<Block> sources(Item item) {
        if (SOURCES.containsKey(item)) {
            return SOURCES.get(item);
        }
        if (!(item instanceof BlockItem one)) {
            return Set.of();
        }
        BlockState state = one.getBlock().defaultBlockState();
        boolean dug = Terrain.natural(state) && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.SNOW) || OTHER.contains(one.getBlock()) || state.is(BlockTags.TERRACOTTA);
        return dug ? Set.of(one.getBlock()) : Set.of();
    }

    public static boolean rare(Item item) {
        return RARE.contains(item);
    }

    /** One portion of the search, ring after ring around him. @return {@code true} when it is over */
    boolean looks(ServerLevel world) {
        for (int i = 0; i < AT_ONCE && !this.ended; i++) {
            int side = Math.max(1, 8 * this.ring);
            int[] at = cell(this.ring, this.index);
            this.weighs(world, this.from.getX() + at[0] * STEP, this.from.getZ() + at[1] * STEP);
            if (++this.index >= side) {
                this.index = 0;
                this.ring++;
                this.ended = this.ring * STEP > 2 * FAR || this.price < this.ring * STEP;
            }
        }
        return this.ended;
    }

    /** The cells of a square ring one after another. */
    static int[] cell(int ring, int index) {
        if (ring == 0) {
            return new int[] {0, 0};
        }
        int part = index / (2 * ring);
        int step = index % (2 * ring);
        return switch (part) {
            case 0 -> new int[] {-ring + step, -ring};
            case 1 -> new int[] {ring, -ring + step};
            case 2 -> new int[] {ring - step, ring};
            default -> new int[] {-ring, ring - step};
        };
    }

    private void weighs(ServerLevel world, int x, int z) {
        double far = Math.hypot(x - this.from.getX(), z - this.from.getZ());
        double you = Math.hypot(x - this.player.getX(), z - this.player.getZ());
        if (far >= this.price || you > FAR || you < FROM_PLAYER || !world.hasChunk(x >> 4, z >> 4) || this.home != null && BlockStock.offFromEdgeHome(this.home, x, z) < FROM_HOME) {
            return;
        }
        BlockPos top = new BlockPos(x, world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        for (int down = 0; down <= DEEP; down++) {
            BlockState state = world.getBlockState(top.below(down));
            if (this.blocks.contains(state.getBlock())) {
                if (far + down * 6.0 < this.price && !Placed.of(world).existsNearby(top, FROM_BUILT)) {
                    this.price = far + down * 6.0;
                    this.best = top;
                    this.depth = down;
                }
                return;
            }
            if (!Terrain.natural(state) && !OTHER.contains(state.getBlock())) {
                return;
            }
        }
    }

    /** @return the pit to dig, or {@code null} when nothing has been found */
    Area area(ServerLevel world) {
        if (this.best == null) {
            return null;
        }
        return this.depth == 0 ? this.pit(world) : this.stairs(world);
    }

    /** What lies on the surface he takes off in a shallow square. */
    private Area pit(ServerLevel world) {
        Area most = null;
        int found = 0;
        for (int deep = 1; deep <= 3; deep++) {
            for (int half = 1; half <= 4; half++) {
                Area area = new Area(List.of(Area.Part.of(this.best.offset(-half, 1 - deep, -half), this.best.offset(half, 2, half))));
                int count = this.count(world, area);
                if (count >= this.number) {
                    return area;
                }
                if (count > found) {
                    found = count;
                    most = area;
                }
            }
        }
        return most;
    }

    /** To what lies deeper he digs wide stairs: the same way leads him out. */
    private Area stairs(ServerLevel world) {
        Area most = null;
        int found = 0;
        for (Direction way : Direction.Plane.HORIZONTAL) {
            Direction side = way.getClockWise();
            List<Area.Part> parts = new ArrayList<>();
            for (int i = 0; i < LONGEST; i++) {
                BlockPos step = this.best.relative(way, i).below(i);
                if (step.getY() <= world.getMinY() + 5 || !world.hasChunk(step.getX() >> 4, step.getZ() >> 4) || Placed.of(world).existsNearby(step, 3)
                    || this.home != null && BlockStock.offFromEdgeHome(this.home, step.getX(), step.getZ()) < FROM_BUILT) {
                    break;
                }
                parts.add(Area.Part.of(step.relative(side), step.relative(side.getOpposite()).above(3)));
                if (i % 3 != 2 && i > 0) {
                    continue;
                }
                Area area = new Area(parts);
                int count = this.count(world, area);
                if (count > found) {
                    found = count;
                    most = area;
                }
                if (count >= this.number) {
                    break;
                }
            }
        }
        return most;
    }

    private int count(ServerLevel world, Area area) {
        int count = 0;
        for (int y = area.bottom(); y <= area.top(); y++) {
            for (BlockPos p : area.layer(y)) {
                count += this.blocks.contains(world.getBlockState(p).getBlock()) && ClearsArea.digs(world, p) ? 1 : 0;
            }
        }
        return count;
    }
}
