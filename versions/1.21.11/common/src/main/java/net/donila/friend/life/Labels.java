package net.donila.friend.life;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.donila.friend.box.Box;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.OwnChests;
import net.donila.friend.platform.Platform;
import net.donila.friend.talk.PlayerLanguage;
import net.donila.friend.task.HomeChests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/** A sign on every chest of the home that says what is inside, and one on his own. */
public final class Labels implements Part {
    private static final int OFTEN = 200;
    private static final int EVERY = 4;
    private static final int LONG = 2400;
    private static final int EACH = 300;
    private static final int PLANKS = 2;
    private static final int LOG = 4;
    private static final double AT_HOME = 32.0;
    private static final String OWN = "Сундук Бори";
    /** His signs: where the sign hangs and what is written there. */
    private final Map<BlockPos, String> signs = new HashMap<>();
    /** The player has taken the sign down here: this chest stays without. */
    private final Set<BlockPos> bare = new HashSet<>();
    private boolean allowed;
    private long day = -1L;

    /** What a chest is for, by the most of its things. */
    enum Kind {
        ORES("Руда"),
        FOOD("Еда"),
        WOOD("Дерево"),
        STONE("Камень"),
        GARDEN("Огород"),
        GEAR("Снаряжение"),
        LOOT("Трофеи"),
        MAGIC("Чары и зелья"),
        MACHINES("Механизмы"),
        OTHER("Разное");

        final String word;

        Kind(String word) {
            this.word = word;
        }

        static Kind of(ItemStack stack) {
            return of(Recipes.id(stack.getItem()), stack.has(DataComponents.FOOD), stack.has(DataComponents.MAX_DAMAGE));
        }

        static Kind of(String id, boolean food, boolean gear) {
            if (id.endsWith("potion") || Set.of("enchanted_book", "experience_bottle", "blaze_powder", "nether_wart", "ghast_tear", "magma_cream", "glistering_melon_slice", "fermented_spider_eye", "phantom_membrane").contains(id)) {
                return MAGIC;
            }
            if (Set.of("rotten_flesh", "spider_eye", "bone", "string", "gunpowder", "leather", "feather", "ender_pearl", "slime_ball", "rabbit_hide", "ink_sac", "glow_ink_sac", "blaze_rod", "breeze_rod").contains(id)) {
                return LOOT;
            }
            if (Set.of("wheat", "bone_meal", "sugar_cane", "cactus", "pumpkin", "cocoa_beans", "kelp", "bamboo", "hay_block").contains(id) || id.endsWith("_seeds")) {
                return GARDEN;
            }
            if (food || id.equals("cake") || id.equals("egg") || id.equals("sugar")) {
                return FOOD;
            }
            if (gear || Set.of("arrow", "spectral_arrow", "totem_of_undying", "torch", "bucket", "water_bucket", "lava_bucket", "saddle", "lead").contains(id)) {
                return GEAR;
            }
            if (Set.of("redstone_torch", "repeater", "comparator", "piston", "sticky_piston", "observer", "hopper", "dispenser", "dropper", "lever", "target", "redstone_lamp", "daylight_detector", "tnt", "crafter").contains(id)
                || id.endsWith("rail") || id.endsWith("_button") || id.endsWith("_pressure_plate") || id.endsWith("minecart")) {
                return MACHINES;
            }
            if (id.startsWith("raw_") || id.endsWith("_ingot") || id.endsWith("_nugget") || id.endsWith("_ore")
                || Set.of("coal", "charcoal", "diamond", "emerald", "redstone", "lapis_lazuli", "quartz", "amethyst_shard", "netherite_scrap", "ancient_debris", "flint", "coal_block", "iron_block", "gold_block", "copper_block", "diamond_block", "emerald_block", "redstone_block", "lapis_block").contains(id)) {
                return ORES;
            }
            if (id.endsWith("_log") || id.endsWith("_wood") || id.endsWith("_planks") || id.endsWith("_stem") || id.endsWith("_hyphae") || id.endsWith("_sapling") || id.endsWith("_leaves") || id.equals("stick")
                || Set.of("oak", "spruce", "birch", "jungle", "acacia", "dark", "mangrove", "cherry", "pale", "crimson", "warped").contains(id.split("_")[0])) {
                return WOOD;
            }
            if (Set.of("stone", "cobblestone", "dirt", "coarse_dirt", "grass_block", "gravel", "sand", "red_sand", "clay", "clay_ball", "andesite", "diorite", "granite", "tuff", "calcite", "netherrack", "basalt", "blackstone", "sandstone", "deepslate", "cobbled_deepslate", "obsidian", "mud").contains(id)
                || id.contains("brick") || id.contains("stone") || id.contains("deepslate")) {
                return STONE;
            }
            return OTHER;
        }
    }

    /** One word for a chest with one kind of things, two for two kinds, otherwise «Разное». */
    static String title(Map<Kind, Integer> slots) {
        int all = slots.values().stream().mapToInt(Integer::intValue).sum();
        if (all == 0) {
            return "Пусто";
        }
        List<Map.Entry<Kind, Integer>> most = slots.entrySet().stream().sorted(Map.Entry.<Kind, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
        if (most.get(0).getValue() * 10 >= all * 6) {
            return most.get(0).getKey().word;
        }
        boolean two = (most.get(0).getValue() + most.get(1).getValue()) * 10 >= all * 8 && most.get(0).getKey() != Kind.OTHER && most.get(1).getKey() != Kind.OTHER;
        return two ? most.get(0).getKey().word + "\n" + most.get(1).getKey().word : Kind.OTHER.word;
    }

    private static String title(Container box) {
        Map<Kind, Integer> slots = new EnumMap<>(Kind.class);
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            if (!box.getItem(slot).isEmpty()) {
                slots.merge(Kind.of(box.getItem(slot)), 1, Integer::sum);
            }
        }
        return title(slots);
    }

    /** A click on such a sign opens the chest behind it; with Shift everything is as in the game. */
    public static void register() {
        Platform.get().events().useBlock((player, world, hand, hit) -> {
            BlockPos at = hit.getBlockPos();
            BlockState state = world.getBlockState(at);
            if (player.isShiftKeyDown() || player.isSpectator() || !(state.getBlock() instanceof WallSignBlock) || !(world.getBlockEntity(at) instanceof SignBlockEntity sign) || !sign.isWaxed()) {
                return InteractionResult.PASS;
            }
            BlockPos box = at.relative(state.getValue(WallSignBlock.FACING).getOpposite());
            MenuProvider menu = chest(world, box) ? world.getBlockState(box).getMenuProvider(world, box) : null;
            if (menu == null) {
                return InteractionResult.PASS;
            }
            if (!world.isClientSide()) {
                player.openMenu(menu);
            }
            return InteractionResult.SUCCESS;
        });
    }

    private static boolean chest(Level world, BlockPos p) {
        return world.getBlockEntity(p) instanceof ChestBlockEntity || world.getBlockEntity(p) instanceof BarrelBlockEntity;
    }

    private static List<BlockPos> both(Level world, BlockPos chest) {
        List<BlockPos> all = new ArrayList<>(List.of(chest));
        all.addAll(Box.half(world, chest).stream().filter(p -> !p.equals(chest)).toList());
        return all;
    }

    private BlockPos sign(ServerLevel world, BlockPos chest) {
        for (BlockPos half : both(world, chest)) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState state = world.getBlockState(half.relative(side));
                if (this.signs.containsKey(half.relative(side)) && state.getBlock() instanceof WallSignBlock && state.getValue(WallSignBlock.FACING) == side) {
                    return half.relative(side);
                }
            }
        }
        return null;
    }

    /** The player has a sign or a frame of his own there. */
    private static boolean taken(ServerLevel world, BlockPos chest) {
        return both(world, chest).stream().anyMatch(half -> Direction.Plane.HORIZONTAL.stream().anyMatch(side -> {
            BlockPos at = half.relative(side);
            BlockState state = world.getBlockState(at);
            return state.getBlock() instanceof WallSignBlock && state.getValue(WallSignBlock.FACING) == side
                || !world.getEntitiesOfClass(HangingEntity.class, new AABB(at), one -> one.getDirection() == side).isEmpty();
        }));
    }

    /** @param at where the sign hangs; @param side where it looks */
    private record Place(BlockPos at, Direction side) {
    }

    private static Place place(ServerLevel world, BlockPos chest) {
        for (BlockPos half : both(world, chest)) {
            BlockState state = world.getBlockState(half);
            Direction front = state.getBlock() instanceof ChestBlock ? state.getValue(ChestBlock.FACING) : state.getOptionalValue(BlockStateProperties.FACING).filter(side -> side.getAxis().isHorizontal()).orElse(null);
            for (Direction side : front != null ? List.of(front) : Direction.Plane.HORIZONTAL.stream().toList()) {
                if (world.getBlockState(half.relative(side)).isAir()) {
                    return new Place(half.relative(side), side);
                }
            }
        }
        return null;
    }

    /** One chest and what its sign has to say. */
    private record Work(BlockPos chest, String title) {
    }

    private List<Work> works(BoryaEntity who, ServerLevel world, boolean common) {
        for (BlockPos at : List.copyOf(this.signs.keySet())) {
            if (world.isLoaded(at) && !(world.getBlockState(at).getBlock() instanceof WallSignBlock)) {
                this.signs.remove(at);
                Direction.Plane.HORIZONTAL.stream().map(at::relative).filter(p -> chest(world, p)).forEach(this.bare::add);
            }
        }
        List<Work> all = new ArrayList<>();
        for (OwnChests.One one : OwnChests.of(world).all()) {
            if (world.isLoaded(one.where()) && chest(world, one.where()) && one.where().closerToCenterThan(who.position(), AT_HOME * 2.0)) {
                this.adds(world, all, one.where(), OWN + "\nНе трогать!");
            }
        }
        if (common) {
            HomeChests.all(who, world).forEach(p -> this.adds(world, all, p, title(Box.at(world, p))));
        }
        return all;
    }

    private void adds(ServerLevel world, List<Work> all, BlockPos chest, String title) {
        BlockPos sign = this.sign(world, chest);
        if (sign != null ? !title.equals(this.signs.get(sign)) : both(world, chest).stream().noneMatch(this.bare::contains) && !taken(world, chest) && place(world, chest) != null) {
            all.add(new Work(chest, title));
        }
    }

    private static int wood(Map<String, Integer> things) {
        return things.entrySet().stream().mapToInt(e -> e.getKey().endsWith("_planks") ? e.getValue() : e.getKey().endsWith("_log") ? e.getValue() * LOG : 0).sum();
    }

    /** The player has asked for it. @return how many signs he will write; -1 when there is no wood for them */
    public int begins(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        this.allowed = true;
        this.bare.clear();
        return this.goes(who, world, you, this.works(who, world, true));
    }

    private int goes(BoryaEntity who, ServerLevel world, ServerPlayer you, List<Work> works) {
        int need = PLANKS * (int)works.stream().filter(work -> this.sign(world, work.chest()) == null).count();
        int more = need - wood(Stock.bag(who));
        if (more > 0) {
            BlockPos store = Stock.chests(who, null).stream().filter(p -> wood(Stock.box(Box.at(world, p))) > 0).max(java.util.Comparator.comparingInt(p -> wood(Stock.box(Box.at(world, p))))).orElse(null);
            if (store == null && wood(Stock.bag(who)) < PLANKS) {
                return -1;
            }
            if (store != null) {
                who.life().chores.add(new Chore("берёт доски для табличек", store, 2.5, world.getGameTime() + LONG, () -> Box.at(world, store) != null, () -> {
                    Container box = Box.at(world, store);
                    int moved = Box.move(box, who.bag(), s -> Stock.plain(s) && Recipes.id(s).endsWith("_planks"), more);
                    if (moved < more) {
                        Box.move(box, who.bag(), s -> Stock.plain(s) && Recipes.id(s).endsWith("_log"), (more - moved + LOG - 1) / LOG);
                    }
                }));
            }
        }
        long until = world.getGameTime() + LONG;
        for (Work work : works) {
            until += EACH;
            who.life().chores.add(new Chore("подписывает сундук", work.chest(), 3.0, until, () -> chest(world, work.chest()), () -> this.writes(who, world, you, work)));
        }
        return works.size();
    }

    private void writes(BoryaEntity who, ServerLevel world, ServerPlayer you, Work work) {
        BlockPos at = this.sign(world, work.chest());
        if (at == null) {
            Place place = place(world, work.chest());
            String wood = place == null || taken(world, work.chest()) ? null : planks(who);
            if (wood == null) {
                return;
            }
            Block sign = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(wood.replace("_planks", "_wall_sign")));
            if (!(sign instanceof WallSignBlock) || !Stock.spend(who, Map.of(wood, PLANKS))) {
                return;
            }
            at = place.at();
            Life.puts(who, world, at, sign.defaultBlockState().setValue(WallSignBlock.FACING, place.side()));
        }
        if (world.getBlockEntity(at) instanceof SignBlockEntity board) {
            SignText text = new SignText();
            String[] lines = work.title().split("\n");
            for (int i = 0; i < lines.length; i++) {
                text = text.setMessage(i + 1, Component.literal(you == null ? lines[i] : PlayerLanguage.tr(you, lines[i])));
            }
            board.setText(text, true);
            board.setWaxed(true);
            board.setChanged();
            world.sendBlockUpdated(at, world.getBlockState(at), world.getBlockState(at), 3);
            this.signs.put(at.immutable(), work.title());
        }
    }

    /** Two planks of one wood in the bag, sawn from a log when there are none. */
    private static String planks(BoryaEntity who) {
        for (int turn = 0; turn < 2; turn++) {
            Map<String, Integer> bag = Stock.bag(who);
            String found = bag.keySet().stream().filter(id -> id.endsWith("_planks") && bag.get(id) >= PLANKS).findFirst().orElse(null);
            String log = bag.keySet().stream().filter(id -> id.endsWith("_log") && !id.startsWith("stripped_")).findFirst().orElse(null);
            if (found != null || log == null) {
                return found;
            }
            if (Stock.spend(who, Map.of(log, 1))) {
                Stock.gain(who, log.replace("_log", "_planks"), LOG);
            }
        }
        return null;
    }

    /** The things have been moved about: he looks at the signs again. */
    public void again() {
        this.day = -1L;
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        long time = world.getDayTime() % 24000L;
        if (who.tickCount % OFTEN != 0 || this.day == Life.day(world) || time < 500L || time > 11500L || who.home().home() == null || !Life.calm(who) || !who.life().chores.isEmpty()
            || Math.hypot(who.home().home().x() - who.getX(), who.home().home().z() - who.getZ()) > AT_HOME) {
            return;
        }
        this.day = Life.day(world);
        List<Work> works = this.works(who, world, this.allowed);
        // Without leave he spends only the wood he has with him, and only on his own chest.
        if (!works.isEmpty() && (this.allowed || wood(Stock.bag(who)) >= PLANKS * works.size())) {
            this.goes(who, world, you, works);
        } else if (!this.allowed && you != null && who.life().may(this.day, "таблички", EVERY) && this.works(who, world, true).size() > 1) {
            who.life().proposes(who, you, "таблички", EVERY, "Вечно ищу, где что лежит. Подписать сундуки?",
                () -> this.begins(who, world, you) < 0 ? "Досок нет. Дай немного, по две на табличку." : "Сейчас всё подпишу.");
        }
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag l = new CompoundTag();
        l.putBoolean("allowed", this.allowed);
        l.putLong("day", this.day);
        CompoundTag signs = new CompoundTag();
        this.signs.forEach((p, title) -> signs.putString(Long.toString(p.asLong()), title));
        l.put("signs", signs);
        l.putLongArray("bare", this.bare.stream().mapToLong(BlockPos::asLong).toArray());
        t.put("labels", l);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag l = t.getCompoundOrEmpty("labels");
        this.allowed = l.getBooleanOr("allowed", false);
        this.day = l.getLongOr("day", -1L);
        this.signs.clear();
        CompoundTag signs = l.getCompoundOrEmpty("signs");
        signs.keySet().forEach(p -> this.signs.put(BlockPos.of(Long.parseLong(p)), signs.getStringOr(p, "")));
        this.bare.clear();
        for (long at : l.getLongArray("bare").orElse(new long[0])) {
            this.bare.add(BlockPos.of(at));
        }
    }
}
