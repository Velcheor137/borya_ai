package net.donila.friend.life;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Gesture;
import net.donila.friend.errand.Marks;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.task.CraftsForYou;
import net.donila.friend.task.Foe;
import net.donila.friend.task.OtherWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Supper together: a table under a roof by the home, in the evening something cooked, and he remembers what the player likes. */
public final class Supper implements Part {
    private static final List<String> DISHES = List.of("rabbit_stew", "pumpkin_pie", "mushroom_stew", "beetroot_soup", "cooked_beef", "cooked_porkchop", "cooked_mutton", "cooked_chicken", "cooked_rabbit", "cooked_salmon", "cooked_cod",
        "baked_potato", "honey_bottle", "bread", "cookie");
    private static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak");
    private static final int OFTEN = 20;
    private static final int COOKS = 11000;
    private static final int LATE = 13500;
    private static final int PORTIONS = 2;
    private static final int COOKS_LONG = 3600;
    private static final int WAITS = 1800;
    private static final int TASTES = 160;
    /** Long enough for another question of his to be over first. */
    private static final int ASKS_LONG = 3600;
    private static final int TABLE_EVERY = 4;
    /** Nobody has come so many times: he calls more seldom. */
    private static final int IGNORED = 2;
    private static final int SELDOM = 3;
    private static final int RECENT = 3;
    private static final int LOVED = 3;
    private static final double AT_TABLE = 4.5;
    private static final double CALLS = 48.0;
    private static final int LOG = 4;
    /** Planks for the big one with a roof and for the table alone. */
    private static final int BIG = 45;
    private static final int SMALL = 14;

    private enum Now {
        NOTHING,
        COOKS,
        CALLS,
        WAITS,
        ASKS
    }

    /** The table itself, and in which world it is. */
    private BlockPos table;
    private String world = "";
    private long day = -1L;
    private int ignored;
    private final Map<UUID, Map<String, Integer>> likes = new HashMap<>();
    /** What there was lately, the last one last. */
    private final List<String> recent = new ArrayList<>();
    private Now now = Now.NOTHING;
    private String dish = "";
    private long until;

    /** @return the best of what can be cooked: liked, but not the same thing every evening */
    static String pick(List<String> can, Map<String, Integer> likes, List<String> recent) {
        return can.stream().max(Comparator.<String>comparingInt(one -> 2 * likes.getOrDefault(one, 0) - (recent.contains(one) ? 1 + 3 * (recent.lastIndexOf(one) + 1 + RECENT - recent.size()) : 0))
            .thenComparingInt(one -> -DISHES.indexOf(one))).orElse("");
    }

    /** What stands where: posts, a roof, a table with two seats and light. {@code big} without it is the table alone. */
    static Map<BlockPos, BlockState> drawing(BlockPos middle, String wood, boolean big, Direction front) {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        BlockState fence = block(wood + "_fence").defaultBlockState();
        cells.put(middle, fence);
        cells.put(middle.above(), block(wood + "_pressure_plate").defaultBlockState());
        for (Direction side : List.of(front.getClockWise(), front.getCounterClockWise())) {
            // The back of the seat is away from the table.
            cells.put(middle.relative(side), block(wood + "_stairs").defaultBlockState().setValue(StairBlock.FACING, side));
        }
        cells.put(middle.relative(front.getOpposite()).relative(front.getClockWise()), Blocks.TORCH.defaultBlockState());
        if (big) {
            cells.put(middle.relative(front.getOpposite()).relative(front.getCounterClockWise()), Blocks.TORCH.defaultBlockState());
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                    if (Math.abs(x) == 2 && Math.abs(z) == 2) {
                        for (int y = 0; y < 3; y++) {
                            cells.put(middle.offset(x, y, z), fence);
                        }
                    }
                    cells.put(middle.offset(x, 3, z), block(wood + "_slab").defaultBlockState().setValue(SlabBlock.TYPE, edge ? SlabType.BOTTOM : SlabType.TOP));
                }
            }
        }
        return cells;
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
    }

    private static int wood(Map<String, Integer> stock, String wood) {
        return stock.getOrDefault(wood + "_planks", 0) + LOG * stock.getOrDefault(wood + "_log", 0);
    }

    /** Where and of what he would build it. */
    private record Project(Blueprint plan, BlockPos table, boolean big, int lacks) {
    }

    private static Project project(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        HomeMemory.Home home = who.home().home();
        if (home == null) {
            return null;
        }
        BlockPos at = Site.near(in, home, who.life().farm, 2, 4);
        boolean big = at != null;
        if (!big) {
            at = Site.near(in, home, who.life().farm, 1, 3);
        }
        if (at == null) {
            return null;
        }
        Map<String, Integer> stock = Stock.all(who, you, false);
        String loved = who.memories().favouriteWood(you.getUUID());
        int need = big ? BIG : SMALL;
        String wood = WOODS.contains(loved) && wood(stock, loved) >= need ? loved : WOODS.stream().max(Comparator.comparingInt(one -> wood(stock, one))).orElse("oak");
        Direction front = Direction.getApproximateNearest(home.x() - at.getX(), 0.0, home.z() - at.getZ());
        Blueprint plan = new Blueprint(you.getUUID(), in.dimension().identifier().toString(), big ? "строит беседку" : "ставит стол", drawing(at, wood, big, front.getAxis().isHorizontal() ? front : Direction.NORTH));
        return new Project(plan, at, big, Math.max(0, need - wood(stock, wood)));
    }

    /** A question about the table, and what he does after «да». */
    public record Offer(String question, java.util.function.Supplier<String> yes) {
    }

    /** @return {@code null} when there is no room for a table */
    public Offer offer(BoryaEntity who, ServerPlayer you) {
        ServerLevel in = (ServerLevel)who.level();
        Project project = project(who, in, you);
        if (project == null) {
            return null;
        }
        Marks.frame(you, List.of(project.plan().bounds()), 1200);
        String lacks = project.lacks() == 0 ? "" : " Дерева не хватит, надо ещё брёвен " + (project.lacks() + LOG - 1) / LOG + ".";
        return new Offer((project.big() ? "Поставлю тут беседку со столом, будем вместе ужинать?" : "Поставлю тут стол, будем вместе ужинать?") + lacks, () -> {
            this.table = project.table();
            this.world = project.plan().dimension;
            return TapeServer.plan(you, who, project.plan());
        });
    }

    /** The player has a table of his own. */
    public void tableAt(ServerLevel in, BlockPos at) {
        this.table = at.immutable();
        this.world = in.dimension().identifier().toString();
    }

    public boolean hasTable(BoryaEntity who, ServerLevel in) {
        if (this.table == null || !this.world.equals(in.dimension().identifier().toString())) {
            return false;
        }
        if (in.isLoaded(this.table) && in.getBlockState(this.table).isAir() && who.life().plan == null && who.life().queue.isEmpty()) {
            this.table = null;
            return false;
        }
        return true;
    }

    public void likes(UUID who, String what, int points) {
        this.likes.computeIfAbsent(who, key -> new HashMap<>()).merge(what, points, (a, b) -> Math.clamp(a + b, -LOVED, LOVED));
    }

    /** The dish the player likes most, or an empty string. */
    public String loved(UUID who) {
        return this.likes.getOrDefault(who, Map.of()).entrySet().stream().filter(e -> e.getValue() > 0).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
    }

    private static boolean can(BoryaEntity who, ServerPlayer you, Map<String, Integer> stock, String dish) {
        return stock.getOrDefault(dish, 0) >= PORTIONS || CraftsForYou.plan(who, you, dish, PORTIONS, false).ready();
    }

    /** @param want a dish by its id, or an empty string for any; @return whether he has set to it */
    public boolean cooks(BoryaEntity who, ServerPlayer you, String want) {
        Map<String, Integer> stock = Stock.all(who, you, false);
        this.dish = want.isEmpty() ? pick(DISHES.stream().filter(one -> can(who, you, stock, one)).toList(), this.likes.getOrDefault(you.getUUID(), Map.of()), this.recent) : can(who, you, stock, want) ? want : "";
        if (this.dish.isEmpty()) {
            return false;
        }
        this.now = Now.COOKS;
        this.day = Life.day(who.level());
        this.until = who.level().getGameTime() + COOKS_LONG;
        int more = PORTIONS - this.has(who);
        if (more <= 0) {
            return true;
        }
        ServerLevel in = (ServerLevel)who.level();
        BlockPos store = Stock.chests(who, you).stream().filter(p -> Stock.box(Box.at(in, p)).getOrDefault(this.dish, 0) >= more).findFirst().orElse(null);
        if (store != null) {
            who.life().chores.add(new Chore("достаёт ужин", store, 2.5, this.until, () -> Box.at(in, store) != null, () -> Box.move(Box.at(in, store), who.bag(), s -> Stock.plain(s) && Recipes.id(s).equals(this.dish), more)));
        } else {
            who.life().craft = new CraftOrder(you.getUUID(), this.dish, more, CraftOrder.To.WORK);
        }
        return true;
    }

    /** @return whether there was a supper to call off */
    public boolean stops(BoryaEntity who) {
        boolean was = this.busy();
        if (was) {
            who.waitsTo(0L);
            this.over();
        }
        return was;
    }

    public boolean busy() {
        return this.now == Now.COOKS || this.now == Now.CALLS || this.now == Now.WAITS;
    }

    private int has(BoryaEntity who) {
        return Stock.bag(who).getOrDefault(this.dish, 0);
    }

    private void over() {
        this.now = Now.NOTHING;
        this.dish = "";
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || !OtherWorld.top(in)) {
            return;
        }
        long time = in.getGameTime();
        switch (this.now) {
            case COOKS -> this.cooking(who, in, you, time);
            case CALLS -> {
                if (who.life().chores.isEmpty() && this.now == Now.CALLS) {
                    // He could not get to the table.
                    this.over();
                }
            }
            case WAITS -> this.waiting(who, you, time);
            case ASKS -> this.asks(who, you, time);
            default -> this.evening(who, in, you);
        }
    }

    private void evening(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        long day = Life.day(in);
        long clock = in.getDayTime() % 24000L;
        if (you == null || !Life.calm(who) || !who.life().chores.isEmpty()) {
            return;
        }
        if (!this.hasTable(who, in)) {
            if (this.table == null && who.tickCount % 200 == 0 && clock > 1000L && clock < 10000L && who.home().home() != null && who.life().may(day, "стол", TABLE_EVERY)
                && Math.hypot(who.home().home().x() - who.getX(), who.home().home().z() - who.getZ()) <= CALLS) {
                Offer offer = this.offer(who, you);
                if (offer != null) {
                    who.life().proposes(who, you, "стол", TABLE_EVERY, offer.question(), offer.yes());
                }
            }
            return;
        }
        if (this.day == day || clock < COOKS || clock > LATE || in.isRaining() || this.ignored >= IGNORED && day - this.day < SELDOM || !this.table.closerToCenterThan(you.position(), CALLS)
            || !this.table.closerToCenterThan(who.position(), CALLS)) {
            return;
        }
        this.day = day;
        this.cooks(who, you, "");
    }

    private void cooking(BoryaEntity who, ServerLevel in, ServerPlayer you, long time) {
        if (this.has(who) >= PORTIONS && who.life().craft == null) {
            String name = Recipes.name(this.dish);
            this.now = Now.CALLS;
            this.until = time + WAITS;
            BlockPos at = this.table;
            who.life().chores.add(new Chore("накрывает на стол", at, 2.2, this.until, () -> this.now == Now.CALLS, () -> {
                this.now = Now.WAITS;
                this.until = in.getGameTime() + WAITS;
                who.waitsTo(this.until);
                in.playSound(null, at, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.7F, 1.4F);
                if (you != null && you.isAlive()) {
                    Marks.show(you, List.of(at));
                    BoryaChat.tells(you, who, "Боря приготовил ужин: " + name + ", и ждёт игрока у стола. Позови его к столу одной фразой и назови блюдо.", "Ужин готов: " + name + ". Садись к столу!", () -> this.now == Now.WAITS);
                }
            }));
        } else if (time > this.until || who.life().craft == null && who.life().chores.isEmpty()) {
            this.over();
        }
    }

    private void waiting(BoryaEntity who, ServerPlayer you, long time) {
        if (time > this.until || Foe.nearbyDangerous(who)) {
            this.ignored++;
            who.waitsTo(0L);
            if (you != null && time > this.until) {
                BoryaChat.report(you, who, "Остыло всё. Ладно, твою порцию приберёг.", "Игрок не пришёл на ужин, его порция осталась у Бори");
            }
            this.over();
            return;
        }
        if (you == null || !this.table.closerToCenterThan(you.position(), AT_TABLE) || !this.table.closerToCenterThan(who.position(), AT_TABLE + 1.0)) {
            return;
        }
        this.ignored = 0;
        this.recent.add(this.dish);
        if (this.recent.size() > RECENT) {
            this.recent.remove(0);
        }
        String name = Recipes.name(this.dish);
        if (Stock.spend(who, Map.of(this.dish, 1))) {
            who.level().playSound(null, who.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.8F, 1.1F);
        }
        Errands.bring(you, who, Recipes.item(this.dish), 1);
        who.waitsTo(0L);
        who.askedGesture(Gesture.SIT);
        who.life().day.add("Боря с игроком ужинали вместе: " + name, false);
        who.life().closer(who, you, "ужин вместе", 2);
        this.now = Now.ASKS;
        this.until = time + ASKS_LONG;
    }

    /** A little later, when it has been tasted. */
    private void asks(BoryaEntity who, ServerPlayer you, long time) {
        if (time > this.until || you == null) {
            this.over();
            return;
        }
        if (time < this.until - ASKS_LONG + TASTES || Life.busy(you) || !Life.free(who)) {
            return;
        }
        String what = this.dish;
        UUID id = you.getUUID();
        if (BoryaChat.offer(you, who, "Ну как, вкусно?", () -> {
            this.likes(id, what, 1);
            return "Запомнил, буду готовить чаще!";
        }, () -> this.likes(id, what, -1))) {
            this.over();
        }
    }

    public String words(UUID you) {
        String loved = this.loved(you);
        return (this.table == null ? "" : "У вас есть стол для ужина") + (loved.isEmpty() ? "" : (this.table == null ? "Л" : ", л") + "юбимое блюдо игрока: " + Recipes.name(loved))
            + (this.now == Now.COOKS ? ", Боря готовит ужин: " + Recipes.name(this.dish) : this.now == Now.WAITS ? ", ужин на столе, Боря ждёт игрока: " + Recipes.name(this.dish) : "");
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag s = new CompoundTag();
        if (this.table != null) {
            s.putLong("table", this.table.asLong());
        }
        s.putString("world", this.world);
        s.putLong("day", this.day);
        s.putInt("ignored", this.ignored);
        s.putString("recent", String.join(",", this.recent));
        CompoundTag all = new CompoundTag();
        this.likes.forEach((who, dishes) -> {
            CompoundTag one = new CompoundTag();
            dishes.forEach(one::putInt);
            all.put(who.toString(), one);
        });
        s.put("likes", all);
        t.put("supper", s);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag s = t.getCompoundOrEmpty("supper");
        this.table = s.contains("table") ? BlockPos.of(s.getLongOr("table", 0L)) : null;
        this.world = s.getStringOr("world", "");
        this.day = s.getLongOr("day", -1L);
        this.ignored = s.getIntOr("ignored", 0);
        this.recent.clear();
        String recent = s.getStringOr("recent", "");
        if (!recent.isEmpty()) {
            this.recent.addAll(List.of(recent.split(",")));
        }
        this.likes.clear();
        CompoundTag all = s.getCompoundOrEmpty("likes");
        for (String who : all.keySet()) {
            CompoundTag one = all.getCompoundOrEmpty(who);
            one.keySet().forEach(dish -> this.likes(UUID.fromString(who), dish, one.getIntOr(dish, 0)));
        }
        this.over();
    }
}
