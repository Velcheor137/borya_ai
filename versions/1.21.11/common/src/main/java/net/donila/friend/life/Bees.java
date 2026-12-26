package net.donila.friend.life;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Marks;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.task.CraftsForYou;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Hives by the home: a campfire below so that the bees stay calm, flowers beside, and the honey when it is ready. */
public final class Bees implements Part {
    private static final int OFTEN = 100;
    private static final int EVERY = 4;
    private static final int YARD = 28;
    private static final int WILD = 48;
    private static final int LONG = 2400;
    private static final int EACH = 300;
    private static final int MOST = 6;
    private static final int COMBS = 3;
    private static final int SMOKE = 5;
    private static final int BLOOM = 5;
    private static final int FLOWERS = 3;
    private static final double AT_HOME = 40.0;
    private static final List<String> KINDS = List.of("dandelion", "poppy", "cornflower", "oxeye_daisy", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "lily_of_the_valley", "blue_orchid");
    private boolean allowed;
    private long day = -1L;

    /** Hives and nests around, the nearest first. */
    private static List<BlockPos> hives(ServerLevel world, BlockPos from, int far) {
        return world.getPoiManager().findAll(kind -> kind.is(PoiTypeTags.BEE_HOME), p -> true, from, far, PoiManager.Occupancy.ANY)
            .filter(p -> world.isLoaded(p) && world.getBlockState(p).is(BlockTags.BEEHIVES)).map(BlockPos::immutable).sorted(Comparator.comparingDouble(from::distSqr)).limit(MOST).toList();
    }

    private static BlockPos home(BoryaEntity who) {
        HomeMemory.Home home = who.home().home();
        return home == null ? null : BlockPos.containing(home.x(), home.lower(), home.z());
    }

    /** Hives by the home, or two or three to be put up on campfires with a row of flowers in front. */
    static Map<BlockPos, BlockState> drawing(BlockPos middle, int hives, List<String> flowers) {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int i = 0; i < hives; i++) {
            BlockPos at = middle.offset(hives == 1 ? 0 : hives == 2 ? 2 * i - 1 : 2 * i - 2, 0, -1);
            cells.put(at.below(), Blocks.CAMPFIRE.defaultBlockState());
            cells.put(at, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.FACING, Direction.SOUTH));
        }
        for (int i = 0; i < flowers.size() && i < BLOOM; i++) {
            cells.put(middle.offset(i % 2 == 0 ? i / 2 : -(i + 1) / 2, 0, 1), flower(flowers.get(i)));
        }
        return cells;
    }

    private static BlockState flower(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id)).defaultBlockState();
    }

    /** What he answers when he is asked for an apiary: a question to be answered with «да», or only words. */
    public record Answer(String said, java.util.function.Supplier<String> yes, boolean done) {
    }

    public Answer asked(BoryaEntity who, ServerPlayer you) {
        ServerLevel world = (ServerLevel)who.level();
        BlockPos home = home(who);
        if (home == null) {
            return new Answer("А где наш дом? Пасека нужна у дома.", null, false);
        }
        Map<String, Integer> stock = Stock.all(who, you, false);
        int more = Math.min(3, stock.getOrDefault("beehive", 0) + stock.getOrDefault("honeycomb", 0) / COMBS);
        List<BlockPos> near = hives(world, home, YARD);
        if (more > 0 && near.size() < MOST) {
            BlockPos at = Site.near(world, who.home().home(), who.life().farm, 2, 3);
            if (at == null) {
                return new Answer("Ровного места у дома нет, пасеку негде ставить.", null, false);
            }
            List<String> flowers = KINDS.stream().flatMap(id -> java.util.Collections.nCopies(Math.min(2, stock.getOrDefault(id, 0)), id).stream()).toList();
            Blueprint plan = new Blueprint(you.getUUID(), world.dimension().identifier().toString(), "строит пасеку", drawing(at, more, flowers));
            Marks.frame(you, List.of(plan.bounds()), 1200);
            return new Answer("Пасеку вот тут? Ульев " + more + ", под каждым костёр, чтобы пчёлы не злились.", () -> {
                this.allowed = true;
                return TapeServer.plan(you, who, plan);
            }, true);
        }
        List<BlockPos> wild = near.isEmpty() ? hives(world, you.blockPosition(), WILD) : near;
        if (wild.isEmpty()) {
            return new Answer("Для улья нужны соты, по три на улей, а ни улья, ни гнезда рядом не видно. Найди пчёл, я соберу.", null, false);
        }
        this.allowed = true;
        this.day = Life.day(world);
        int begun = this.round(who, world, you, wild);
        Marks.show(you, wild);
        return new Answer(begun > 0 ? near.isEmpty() ? "Вон гнездо! Займусь им, а будут соты — поставлю ульи у дома." : "Пошёл к пчёлам. Без паники, у меня костёр."
            : lacking(who, world, wild), null, true);
    }

    /** Why there is nothing to do by the hives now. */
    private static String lacking(BoryaEntity who, ServerLevel world, List<BlockPos> hives) {
        if (hives.stream().anyMatch(p -> !CampfireBlock.isSmokeyPos(world, p))) {
            return "Без костра не полезу. Дай костёр или брёвен, палок и угля на него.";
        }
        return hives.stream().anyMatch(p -> honey(world, p)) ? "Мёд готов, а собирать нечем. Дай ножницы или пустых бутылочек." : "Там всё хорошо. Пчёлы работают, мёда пока нет.";
    }

    private static boolean honey(ServerLevel world, BlockPos hive) {
        return world.getBlockState(hive).getOptionalValue(BeehiveBlock.HONEY_LEVEL).orElse(0) >= BeehiveBlock.MAX_HONEY_LEVELS;
    }

    /** Where the campfire goes: on the ground below, or in the ground when the hive stands on it. */
    static BlockPos fire(ServerLevel world, BlockPos hive) {
        for (int down = 1; down <= SMOKE; down++) {
            BlockPos p = hive.below(down);
            if (!world.getBlockState(p).isAir() && !world.getBlockState(p).canBeReplaced()) {
                return down > 1 ? p.above() : world.getBlockState(p).is(BlockTags.DIRT) && !world.getBlockState(p.below()).isAir() ? p : null;
            }
        }
        return null;
    }

    private int round(BoryaEntity who, ServerLevel world, ServerPlayer you, List<BlockPos> hives) {
        int begun = 0;
        long until = world.getGameTime() + LONG;
        int fires = Stock.bag(who).getOrDefault("campfire", 0);
        int needs = 0;
        for (BlockPos hive : hives) {
            until += EACH;
            boolean smoke = CampfireBlock.isSmokeyPos(world, hive);
            BlockPos fire = smoke ? null : fire(world, hive);
            if (fire != null && needs++ < fires) {
                smoke = true;
                begun++;
                who.life().chores.add(new Chore("ставит костёр под улей", fire, 4.0, until, () -> !CampfireBlock.isSmokeyPos(world, hive) && world.getBlockState(hive).is(BlockTags.BEEHIVES), () -> {
                    boolean soil = world.getBlockState(fire).is(BlockTags.DIRT);
                    if (Stock.spend(who, Map.of("campfire", 1))) {
                        Life.puts(who, world, fire, Blocks.CAMPFIRE.defaultBlockState());
                        if (soil) {
                            Stock.gain(who, "dirt", 1);
                        }
                    }
                }));
            }
            if (smoke && honey(world, hive) && tool(who) != null) {
                begun++;
                who.life().chores.add(new Chore("собирает мёд", hive, 4.0, until, () -> honey(world, hive) && CampfireBlock.isSmokeyPos(world, hive), () -> this.takes(who, world, hive)));
            }
            begun += this.plants(who, world, hive, until);
        }
        if (needs > fires && who.life().craft == null && you != null && CraftsForYou.plan(who, you, "campfire", needs - fires, false).ready()) {
            // The next round puts them.
            who.life().craft = new CraftOrder(you.getUUID(), "campfire", needs - fires, CraftOrder.To.WORK);
            this.day = -1L;
            begun++;
        } else if (hives.stream().anyMatch(p -> honey(world, p)) && tool(who) == null && who.life().craft == null && you != null && CraftsForYou.plan(who, you, "shears", 1, false).ready()) {
            who.life().craft = new CraftOrder(you.getUUID(), "shears", 1, CraftOrder.To.WORK);
            this.day = -1L;
            begun++;
        }
        begun += this.breeds(who, world, hives, until);
        return begun;
    }

    /** Shears for the combs, or a bottle for the honey itself. */
    private static ItemStack tool(BoryaEntity who) {
        ItemStack bottle = null;
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack one = who.bag().getItem(slot);
            if (one.is(Items.SHEARS)) {
                return one;
            }
            bottle = one.is(Items.GLASS_BOTTLE) ? one : bottle;
        }
        return bottle;
    }

    private void takes(BoryaEntity who, ServerLevel world, BlockPos hive) {
        ItemStack tool = tool(who);
        BlockState state = world.getBlockState(hive);
        if (tool == null || !(state.getBlock() instanceof BeehiveBlock block)) {
            return;
        }
        boolean cuts = tool.is(Items.SHEARS);
        if (cuts) {
            tool.hurtAndBreak(1, who, EquipmentSlot.MAINHAND);
        } else {
            tool.shrink(1);
        }
        world.playSound(null, hive, cuts ? SoundEvents.BEEHIVE_SHEAR : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        block.resetHoneyLevel(world, state, hive);
        Stock.gain(who, cuts ? "honeycomb" : "honey_bottle", cuts ? COMBS : 1);
        who.life().haul.add(cuts ? Items.HONEYCOMB : Items.HONEY_BOTTLE);
        who.life().day.add("Боря собрал мёд, и ни одна пчела не укусила", false);
    }

    /** A flower a round, until there are enough of them; without one in the bag he picks it farther off. */
    private int plants(BoryaEntity who, ServerLevel world, BlockPos hive, long until) {
        long blooms = BlockPos.betweenClosedStream(hive.offset(-BLOOM, -SMOKE, -BLOOM), hive.offset(BLOOM, 2, BLOOM)).filter(p -> world.getBlockState(p).is(BlockTags.FLOWERS)).count();
        BlockPos at = blooms >= FLOWERS ? null : BlockPos.betweenClosedStream(hive.offset(-3, -SMOKE, -3), hive.offset(3, 1, 3)).map(BlockPos::immutable)
            .filter(p -> world.getBlockState(p).isAir() && world.getBlockState(p.below()).is(BlockTags.DIRT) && Math.abs(p.getX() - hive.getX()) + Math.abs(p.getZ() - hive.getZ()) >= 2 && !who.life().farm.has(world, p))
            .min(Comparator.comparingDouble(hive::distSqr)).orElse(null);
        if (at == null) {
            return 0;
        }
        String kind = kind(who);
        if (kind != null) {
            who.life().chores.add(new Chore("сажает цветок у улья", at, 3.0, until, () -> world.getBlockState(at).isAir(), () -> {
                String has = kind(who);
                if (has != null && flower(has).canSurvive(world, at) && Stock.spend(who, Map.of(has, 1))) {
                    Life.puts(who, world, at, flower(has));
                }
            }));
            return 1;
        }
        BlockPos grows = BlockPos.betweenClosedStream(hive.offset(-24, -6, -24), hive.offset(24, 6, 24)).filter(p -> world.isLoaded(p) && KINDS.contains(Recipes.id(world.getBlockState(p).getBlock().asItem()))
            && !p.closerThan(hive, BLOOM + 3) && !Placed.of(world).exists(p) && !who.life().farm.has(world, p)).map(BlockPos::immutable).min(Comparator.comparingDouble(hive::distSqr)).orElse(null);
        if (grows == null) {
            return 0;
        }
        who.life().chores.add(new Chore("срывает цветок для пчёл", grows, 2.5, until, () -> world.getBlockState(grows).is(BlockTags.FLOWERS), () -> {
            String picked = Recipes.id(world.getBlockState(grows).getBlock().asItem());
            world.destroyBlock(grows, false, who);
            Stock.gain(who, picked, 1);
            this.day = -1L;
        }));
        return 1;
    }

    private static String kind(BoryaEntity who) {
        Map<String, Integer> bag = Stock.bag(who);
        return KINDS.stream().filter(id -> bag.getOrDefault(id, 0) > 0).findFirst().orElse(null);
    }

    /** A flower for each of two bees, while the hives have room for more of them. */
    private int breeds(BoryaEntity who, ServerLevel world, List<BlockPos> hives, long until) {
        AABB yard = new AABB(hives.get(0)).inflate(16.0);
        List<Bee> all = world.getEntitiesOfClass(Bee.class, yard, Bee::isAlive);
        List<Bee> ready = all.stream().filter(bee -> !bee.isBaby() && bee.canFallInLove() && bee.getAge() == 0 && !bee.isAngry()).limit(2).toList();
        if (ready.size() < 2 || all.size() >= hives.size() * 3 || Stock.bag(who).entrySet().stream().filter(e -> KINDS.contains(e.getKey())).mapToInt(Map.Entry::getValue).sum() < 2) {
            return 0;
        }
        who.life().chores.add(new Chore("подкармливает пчёл", hives.get(0), 5.0, until, () -> ready.stream().allMatch(bee -> bee.isAlive() && bee.canFallInLove()), () -> {
            for (Bee bee : ready) {
                String flower = kind(who);
                if (flower != null && Stock.spend(who, Map.of(flower, 1))) {
                    bee.setInLove(null);
                }
            }
        }));
        return 1;
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        long time = world.getDayTime() % 24000L;
        BlockPos home = home(who);
        if (who.tickCount % OFTEN != 0 || this.day == Life.day(world) || time < 1000L || time > 10500L || home == null || you == null || !Life.calm(who) || !who.life().chores.isEmpty()
            || Math.hypot(home.getX() - who.getX(), home.getZ() - who.getZ()) > AT_HOME || !this.allowed && !who.life().may(Life.day(world), "пасека", EVERY)) {
            return;
        }
        List<BlockPos> hives = hives(world, home, YARD);
        if (hives.isEmpty()) {
            this.day = Life.day(world);
        } else if (this.allowed) {
            this.day = Life.day(world);
            this.round(who, world, you, hives);
        } else {
            who.life().proposes(who, you, "пасека", EVERY, "Можно я за пчёлами присмотрю? Цветов посажу, костёр под улей поставлю, мёд соберу.", () -> {
                this.allowed = true;
                this.day = -1L;
                return "Пчёлы, я ваш новый начальник!";
            });
        }
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        t.putBoolean("bees", this.allowed);
        t.putLong("beesDay", this.day);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.allowed = t.getBooleanOr("bees", false);
        this.day = t.getLongOr("beesDay", -1L);
    }
}
