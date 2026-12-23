package net.donila.friend.tape;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.donila.friend.platform.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Which block has to stand in which cell; air means that the cell has to be empty. Behind «верни как было», «замени», the well and the copy of a house. */
public final class Blueprint {
    public static final int MOST = 8192;
    /** Only these tell one placed block from another; the rest comes by itself, like the links of a fence. */
    private static final List<Property<?>> MATTERS = List.of(
        BlockStateProperties.FACING, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.AXIS, BlockStateProperties.HALF, BlockStateProperties.SLAB_TYPE,
        BlockStateProperties.ATTACH_FACE, BlockStateProperties.DOUBLE_BLOCK_HALF, BlockStateProperties.BED_PART, BlockStateProperties.DOOR_HINGE
    );

    public final UUID whose;
    public final String dimension;
    /** What the work is called: «возвращаю как было». */
    public final String name;
    public final Map<BlockPos, BlockState> cells;
    /** From the top down, one after another: a well. */
    public boolean down;
    public boolean paused;
    public int total;
    public int done;
    public int spent;
    /** Cells that are ready although another block stands there: earth instead of grass. */
    public final Set<BlockPos> settled = new HashSet<>();
    public final Set<BlockPos> left = new HashSet<>();
    /** What stood there before, for the way back. */
    public final Map<BlockPos, BlockState> was = new LinkedHashMap<>();
    public String waits = "";

    public Blueprint(UUID whose, String dimension, String name, Map<BlockPos, BlockState> cells) {
        this.whose = whose;
        this.dimension = dimension;
        this.name = name;
        this.cells = new LinkedHashMap<>(cells);
    }

    public static boolean same(BlockState now, BlockState want) {
        if (want.isAir()) {
            return now.isAir() || now.canBeReplaced() && !now.getFluidState().isEmpty();
        }
        return now.is(want.getBlock()) && MATTERS.stream().allMatch(property -> !want.hasProperty(property) || now.getValue(property).equals(want.getValue(property)));
    }

    public boolean ready(BlockPos at, BlockState now) {
        return this.settled.contains(at) || this.left.contains(at) || same(now, this.cells.get(at));
    }

    /** The upper half of a door and the head of a bed come together with the other half. */
    public static boolean second(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
            || state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
    }

    public static BlockPos other(BlockPos at, BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return at.above();
        }
        return state.hasProperty(BlockStateProperties.BED_PART) ? at.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : null;
    }

    public static int costs(BlockState state) {
        return state.isAir() || second(state) ? 0 : state.hasProperty(BlockStateProperties.SLAB_TYPE) && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
    }

    /** What the block can be made of: itself, or what is left of it after digging. */
    public static List<Item> materials(BlockState state) {
        List<Item> all = new ArrayList<>();
        Block block = state.getBlock();
        if (block.asItem() != Items.AIR) {
            all.add(block.asItem());
        }
        String id = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (block == Blocks.STONE || id.endsWith("_ore") && !id.startsWith("deepslate") && !id.startsWith("nether")) {
            all.add(Items.COBBLESTONE);
        } else if (block == Blocks.DEEPSLATE || id.startsWith("deepslate_") && id.endsWith("_ore")) {
            all.add(Items.COBBLED_DEEPSLATE);
        } else if (List.of(Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.DIRT_PATH, Blocks.FARMLAND, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT).contains(block)) {
            all.add(Items.DIRT);
        }
        return all;
    }

    /** Blocks that hold on to others are put up after them. */
    private static int turn(BlockState state) {
        return second(state) ? 2 : state.isSolid() ? 0 : 1;
    }

    /** What to do next: first what is in the way goes from the top, then it is built from the ground. */
    public BlockPos next(Function<BlockPos, BlockState> world, java.util.function.Predicate<BlockPos> later, BlockPos near) {
        Comparator<Map.Entry<BlockPos, BlockState>> close = Comparator.comparingDouble(e -> e.getKey().distSqr(near));
        List<Map.Entry<BlockPos, BlockState>> open = this.cells.entrySet().stream().filter(e -> !this.ready(e.getKey(), world.apply(e.getKey()))).toList();
        if (this.down) {
            return open.stream().max(Comparator.comparingInt(e -> e.getKey().getY())).map(Map.Entry::getKey).filter(at -> !later.test(at)).orElse(null);
        }
        return open.stream().filter(e -> e.getValue().isAir() && !later.test(e.getKey()))
            .min(Comparator.comparingInt((Map.Entry<BlockPos, BlockState> e) -> -e.getKey().getY()).thenComparing(close)).map(Map.Entry::getKey)
            .orElseGet(() -> open.stream().filter(e -> !e.getValue().isAir() && !later.test(e.getKey()))
                .min(Comparator.comparingInt((Map.Entry<BlockPos, BlockState> e) -> turn(e.getValue()) == 0 ? 0 : 1).thenComparingInt(e -> e.getKey().getY())
                    .thenComparingInt(e -> turn(e.getValue())).thenComparing(close)).map(Map.Entry::getKey).orElse(null));
    }

    /** What is still needed, by the first material of every cell. */
    public Map<Item, Integer> needs(Function<BlockPos, BlockState> world) {
        Map<Item, Integer> all = new LinkedHashMap<>();
        this.cells.forEach((at, state) -> {
            List<Item> of = materials(state);
            if (costs(state) > 0 && !of.isEmpty() && !this.ready(at, world.apply(at))) {
                all.merge(of.get(of.size() - 1), costs(state), Integer::sum);
            }
        });
        return all;
    }

    public Area.Part bounds() {
        return bounds(this.cells.keySet());
    }

    public static Area.Part bounds(Collection<BlockPos> cells) {
        BlockPos first = cells.iterator().next();
        int[] b = {first.getX(), first.getY(), first.getZ(), first.getX(), first.getY(), first.getZ()};
        for (BlockPos p : cells) {
            b[0] = Math.min(b[0], p.getX());
            b[1] = Math.min(b[1], p.getY());
            b[2] = Math.min(b[2], p.getZ());
            b[3] = Math.max(b[3], p.getX());
            b[4] = Math.max(b[4], p.getY());
            b[5] = Math.max(b[5], p.getZ());
        }
        return new Area.Part(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /** The same building at another place: its front, which looks at {@code from}, will look at {@code to}. */
    public Blueprint copy(UUID whose, String dimension, BlockPos at, Direction from, Direction to) {
        Rotation turn = Rotation.values()[Math.floorMod(to.get2DDataValue() - from.get2DDataValue(), 4)];
        Area.Part b = this.bounds();
        BlockPos middle = new BlockPos((b.x1() + b.x2()) / 2, b.y1(), (b.z1() + b.z2()) / 2);
        Map<BlockPos, BlockState> moved = new LinkedHashMap<>();
        this.cells.forEach((p, state) -> moved.put(at.offset(p.subtract(middle).rotate(turn)), state.rotate(turn)));
        return new Blueprint(whose, dimension, "строит по образцу", moved);
    }

    public static ListTag pack(Map<BlockPos, BlockState> cells) {
        Map<BlockState, List<Long>> by = new LinkedHashMap<>();
        cells.forEach((at, state) -> by.computeIfAbsent(state, key -> new ArrayList<>()).add(at.asLong()));
        ListTag list = new ListTag();
        by.forEach((state, at) -> {
            CompoundTag one = new CompoundTag();
            one.put("state", NbtUtils.writeBlockState(state));
            one.putLongArray("at", at.stream().mapToLong(Long::longValue).toArray());
            list.add(one);
        });
        return list;
    }

    public static Map<BlockPos, BlockState> unpack(ListTag list) {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompoundOrEmpty(i);
            BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, one.getCompoundOrEmpty("state"));
            for (long at : one.getLongArray("at").orElse(new long[0])) {
                cells.put(BlockPos.of(at), state);
            }
        }
        return cells;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        Mc.putUUID(t, "who", this.whose);
        t.putString("dimension", this.dimension);
        t.putString("name", this.name);
        t.put("cells", pack(this.cells));
        t.put("was", pack(this.was));
        t.putBoolean("down", this.down);
        t.putBoolean("paused", this.paused);
        t.putInt("total", this.total);
        t.putInt("done", this.done);
        t.putInt("spent", this.spent);
        t.putLongArray("settled", this.settled.stream().mapToLong(BlockPos::asLong).toArray());
        t.putLongArray("left", this.left.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }

    /** @return {@code null} when there is nothing sensible in the record */
    public static Blueprint load(CompoundTag t) {
        Map<BlockPos, BlockState> cells = unpack(t.getListOrEmpty("cells"));
        if (cells.isEmpty() || !Mc.hasUUID(t, "who")) {
            return null;
        }
        Blueprint b = new Blueprint(Mc.getUUID(t, "who"), t.getStringOr("dimension", ""), t.getStringOr("name", ""), cells);
        b.was.putAll(unpack(t.getListOrEmpty("was")));
        b.down = t.getBooleanOr("down", false);
        b.paused = t.getBooleanOr("paused", false);
        b.total = t.getIntOr("total", 0);
        b.done = t.getIntOr("done", 0);
        b.spent = t.getIntOr("spent", 0);
        for (long at : t.getLongArray("settled").orElse(new long[0])) {
            b.settled.add(BlockPos.of(at));
        }
        for (long at : t.getLongArray("left").orElse(new long[0])) {
            b.left.add(BlockPos.of(at));
        }
        return b;
    }
}
