package net.donila.friend.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.BoryaBed;
import net.donila.friend.home.Placed;
import net.donila.friend.life.Farm;
import net.donila.friend.life.Life;
import net.donila.friend.move.Terrain;
import net.donila.friend.skills.BranchPoints;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.tape.Area;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Builds his farm step by step and looks after it. What to do next he sees from the world itself, so nothing is lost by a stop. */
public final class OwnFarm implements Task {
    private static final int LOOK_EVERY = 60;
    private static final int SHIFT = 2400;
    private static final int GO_LONG = 800;
    private static final int PAUSE = 6;
    private static final int LATER = 2400;
    private static final int AGAIN = 1200;
    private static final double FAR = 64.0;
    private static final double HAND = 3.2;
    /** From the lane he reaches the farthest bed. */
    private static final double FROM_LANE = 5.0;
    private static final int WATER_FAR = 48;
    private static final int GRASS_FAR = 20;
    private static final int GRASS_AT_ONCE = 16;
    private static final int LOGS = 8;
    private static final int SEEDS_TO_GROW = 8;
    private static final int EARTH_FAR = 11;
    private static final int EARTH_AT_ONCE = 16;
    /** Seeds nobody eats: what he has above {@link #SEEDS_KEPT} of a kind goes into the composter. */
    private static final List<Item> SPARE = List.of(Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS);
    private static final int SEEDS_KEPT = 16;
    private static final int WHEAT_FOR_HAY = 9;
    private static final int TORCHES = 8;
    private static final Predicate<ItemStack> FENCE = s -> s.is(ItemTags.WOODEN_FENCES);
    private static final Predicate<ItemStack> GATE = s -> s.is(ItemTags.FENCE_GATES);
    private static final Predicate<ItemStack> LID = s -> s.is(ItemTags.WOODEN_TRAPDOORS);
    private static final Predicate<ItemStack> LAMP = s -> s.is(Items.LANTERN) || s.is(Items.SOUL_LANTERN);
    private static final Predicate<ItemStack> LIGHT = LAMP.or(s -> s.is(Items.TORCH));
    private static final Predicate<ItemStack> HAY = s -> s.is(Items.HAY_BLOCK);
    private static final Predicate<ItemStack> HEAD = s -> s.is(Items.CARVED_PUMPKIN) || s.is(Items.JACK_O_LANTERN) || s.is(Items.PUMPKIN);
    /** The torchflower is a crop, and the wither rose bites. */
    private static final Predicate<ItemStack> FLOWER = s -> s.is(ItemTags.SMALL_FLOWERS) && !s.is(Items.TORCHFLOWER) && !s.is(Items.WITHER_ROSE);
    private static final Predicate<ItemStack> BUCKET = s -> s.is(Items.BUCKET) || s.is(Items.WATER_BUCKET);
    private static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "crimson", "warped");

    private enum Act {
        REAP("Собирает урожай"), PICK("Подбирает упавшее"), UNFENCE("Переносит забор"), CLEAR("Расчищает место"), EARTH("Берёт землю"), FILL("Засыпает ямы"),
        DIP("Набирает воду"), WATER("Разливает воду"), LID("Накрывает воду"), PATH("Делает дорожку"), FENCE("Ставит забор"), TILL("Вскапывает грядки"),
        PLANT("Сажает семена"), BONE("Подкармливает посадки"), TORCH("Ставит факелы"), FRUIT("Ищет тыквы и арбузы"), GRASS("Ищет семена в траве"),
        CHEST("Берёт вещи из сундука"), SET("Обустраивает ферму"), ADORN("Украшает ферму"), FLOWER("Ищет цветы"), COMPOST("Делает костную муку"), STORE("Складывает урожай");

        /** In Russian for the window. */
        private final String words;

        Act(String words) {
            this.words = words;
        }
    }

    /** @param stand where he goes for it, his feet; @param reach how near he has to be */
    private record Step(Act act, BlockPos at, BlockPos stand, double reach, Predicate<ItemStack> what, int count) {
        private Step(Act act, BlockPos at, BlockPos stand, double reach) {
            this(act, at, stand, reach, null, 0);
        }
    }

    private final Walk walk = new Walk();
    private final ToTheChest toChest = new ToTheChest();
    private final Map<BlockPos, Long> later = new HashMap<>();
    /** When he may look for a thing in the chests and make it again. */
    private final Map<String, Long> again = new HashMap<>();
    private Step step;
    private boolean ended;
    private boolean walks;
    private long lookIn;
    private long until;
    private long pause;
    private long forageIn;
    private long flowersIn;
    /** What the last look at the beds has shown: some lie empty, something is still to be done, one kind grows in several rows. */
    private boolean empty;
    private boolean open;
    private boolean alike;
    /** A post has no torch, and he has none either. */
    private boolean dark;
    private int grass;
    /** Blocks of earth he still wants to dig before he fills the holes. */
    private int earth;
    private int done;

    @Override
    public String name() {
        return "занимается своей фермой";
    }

    @Override
    public int rank() {
        return Farming.RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "развивает свою ферму";
    }

    @Override
    public boolean ownWork(BoryaEntity who) {
        return true;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        long time = who.level().getGameTime();
        if (time < this.lookIn && time > this.lookIn - LATER || !(who.level() instanceof ServerLevel world)) {
            return false;
        }
        this.lookIn = time + LOOK_EVERY;
        Farm.Plot plot = who.life().farm.plot(world);
        if (plot == null || !waits(who, world, plot).isEmpty()) {
            return false;
        }
        this.step = this.next(who, world);
        return this.step != null;
    }

    /** Why he does not work there now, in Russian for the window, or an empty string. */
    public static String waits(BoryaEntity who, ServerLevel world, Farm.Plot plot) {
        if (who.life().farm.paused) {
            return "Работа на паузе";
        }
        if (!Farm.able()) {
            return "Нужны навыки огорода";
        }
        // With the player he goes where the player goes, the farm waits unless it is right here.
        List<Farm.Section> all = who.life().farm.sections();
        if (who.switched(Wheel.FOLLOWS) && all.stream().noneMatch(one -> one.plot().covers(who.blockPosition(), 16))) {
            return "Ходит за тобой, а не на ферму";
        }
        if (!BlockStock.day(world)) {
            return "Ждёт утра";
        }
        if (Wood.rain(world, who)) {
            return "Ждёт, пока кончится дождь";
        }
        if (all.stream().noneMatch(one -> one.plot().water().closerToCenterThan(who.position(), FAR) && loaded(world, one.plot()))) {
            return "Он далеко от фермы";
        }
        if (who.life().craft != null) {
            return "Мастерит";
        }
        return !HouseholdChests.mayWork(who) || who.errand() != null || who.hasBagOverflow() ? "Занят другим делом" : "";
    }

    /** What he does there this moment, in Russian for the window. */
    public String now() {
        return this.step == null ? "" : this.step.act().words;
    }

    private static boolean loaded(ServerLevel world, Farm.Plot plot) {
        return plot.cells().stream().allMatch(world::isLoaded);
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.done = 0;
        this.grass = 0;
        this.earth = 0;
        this.until = who.level().getGameTime() + SHIFT;
        this.sets(who, this.step);
    }

    private void sets(BoryaEntity who, Step next) {
        this.step = next;
        this.walks = true;
        if (next == null) {
            this.ended = true;
        } else if (next.act() == Act.CHEST || next.act() == Act.STORE) {
            this.toChest.began2(who, next.at());
        } else {
            this.walk.begin(who, GO_LONG);
        }
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || who.life().farm.paused || who.errand() != null || who.life().craft != null || !HouseholdChests.mayWork(who);
    }

    @Override
    public void end(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world) {
            this.toChest.closes2(world);
            if (this.step != null) {
                world.destroyBlockProgress(who.getId(), this.step.at(), -1);
            }
        }
        this.toChest.stop(who);
        this.walk.stop(who);
        this.step = null;
        if (this.done > 1) {
            BranchPoints.earned2(who, OpenSkills.GARDEN, this.done / 2);
        }
    }

    @Override
    public void tick(BoryaEntity who) {
        Farm.Plot plot = who.level() instanceof ServerLevel here ? who.life().farm.plot(here) : null;
        if (plot == null || !(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        long time = world.getGameTime();
        if (time < this.pause) {
            return;
        }
        if (this.step == null) {
            this.sets(who, time >= this.until ? null : this.next(who, world));
            return;
        }
        if (this.step.act() == Act.CHEST || this.step.act() == Act.STORE) {
            Step now = this.step;
            ToTheChest.Result result = this.toChest.tick(world, who, box -> {
                if (now.act() == Act.STORE) {
                    Treasures.putsSpare(who, box);
                } else {
                    HouseholdChests.takeFromBoxN(who, box, now.what(), now.count());
                }
            });
            if (result != ToTheChest.Result.GO) {
                if (result == ToTheChest.Result.READY) {
                    who.life().farm.did(now.act().words);
                } else if (now.act() == Act.STORE) {
                    this.later.put(now.at(), time + LATER);
                }
                this.step = null;
            }
            return;
        }
        Gaze.eye3(who, Vec3.atCenterOf(this.step.at()));
        if (this.walks && !this.near(who, plot)) {
            if (this.walk.tick(who, this.step.stand(), 0.6) == Walk.Result.NO) {
                this.later.put(this.step.at(), time + LATER);
                this.step = null;
            }
            return;
        }
        if (this.walks) {
            this.walk.stop(who);
            this.walks = false;
        }
        if (this.acts(who, world, plot, this.step)) {
            this.done++;
            who.life().farm.did(this.step.act().words);
            this.step = null;
            this.pause = time + PAUSE;
        }
    }

    private boolean near(BoryaEntity who, Farm.Plot plot) {
        BlockPos at = this.step.at();
        double far = Math.hypot(who.getX() - at.getX() - 0.5, who.getZ() - at.getZ() - 0.5);
        boolean level = Math.abs(who.getY() - at.getY()) < 3.0 && who.onGround();
        // The beds he works on from the lane, so that nothing is trampled down.
        return level && far <= this.step.reach() && (this.step.reach() < FROM_LANE || plot.lane(plot.x(who.blockPosition()), plot.z(who.blockPosition())));
    }

    private static Step outside(Act act, BlockPos at) {
        return new Step(act, at, act == Act.FENCE || act == Act.TORCH || act == Act.UNFENCE || act == Act.GRASS || act == Act.FLOWER || act == Act.FRUIT || act == Act.PICK ? at : at.above(), act == Act.PICK ? 1.2 : HAND);
    }

    /** The next cell of the lane. */
    private static int besides(Farm.Plot plot, int lane, int z) {
        return plot.lane(lane, z + 1) ? z + 1 : z - 1;
    }

    /** The beds are reached from the lane once the water is covered; until then there is nothing to spare. */
    private static Step inside(ServerLevel world, Farm.Plot plot, Act act, BlockPos at) {
        int lane = plot.laneOf(plot.x(at));
        int z = plot.z(at);
        if (plot.spring(lane, z) && world.getBlockState(plot.at(lane, z)).is(Blocks.WATER)) {
            z = besides(plot, lane, z);
        }
        return new Step(act, at, plot.at(lane, z).above(), FROM_LANE);
    }

    static boolean crop(BlockState s) {
        return s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock || s.getBlock() instanceof AttachedStemBlock || s.is(Blocks.PITCHER_CROP)
            || s.is(Blocks.TORCHFLOWER) || s.is(Blocks.TORCHFLOWER_CROP);
    }

    private static boolean fruit(BlockState s) {
        return s.is(Blocks.MELON) || s.is(Blocks.PUMPKIN);
    }

    private static boolean ripe(BlockState s) {
        return Farming.ripeHarvest(s) || s.is(Blocks.TORCHFLOWER) || fruit(s);
    }

    /** Grass, flowers, a bump of earth and what is left of old beds are taken away, but nothing else that somebody has put here. */
    private static boolean clears(ServerLevel world, BlockPos p, BlockState s) {
        return FarmSite.soil(s) || crop(s) || !s.isAir() && s.getFluidState().isEmpty() && !Placed.of(world).exists(p) && !s.hasBlockEntity()
            && (s.canBeReplaced() || s.is(BlockTags.FLOWERS) || s.is(Blocks.LEAF_LITTER));
    }

    /** A flower he has planted along the fence himself: when the fence moves, it gives way. */
    private static boolean ownFlower(Farm farm, BlockPos p, BlockState s) {
        return farm.adorned.contains(p.asLong()) && s.is(BlockTags.FLOWERS);
    }

    /** What grows here, by the seed one would sow for it. */
    private static Item kind(BlockState s) {
        if (s.is(Blocks.ATTACHED_MELON_STEM)) {
            return Items.MELON_SEEDS;
        }
        if (s.is(Blocks.ATTACHED_PUMPKIN_STEM)) {
            return Items.PUMPKIN_SEEDS;
        }
        return s.is(Blocks.TORCHFLOWER) ? Items.TORCHFLOWER_SEEDS : Farming.sown(s.getBlock());
    }

    private static boolean stems(Item kind) {
        return kind == Items.MELON_SEEDS || kind == Items.PUMPKIN_SEEDS;
    }

    private static Map<Item, Integer> seeds(BoryaEntity who) {
        Map<Item, Integer> all = new LinkedHashMap<>();
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack one = who.bag().getItem(slot);
            if (Farming.seed(one)) {
                all.merge(one.getItem(), one.getCount(), Integer::sum);
            }
        }
        return all;
    }

    /** A row is four beds on one side of the lane. */
    private static int row(Farm.Plot plot, BlockPos g) {
        int x = plot.x(g);
        int lane = plot.laneOf(x);
        return (plot.z(g) * 2 * Farm.LONGEST + lane) * 2 + (x > lane ? 1 : 0);
    }

    /** What belongs into each row, by what grows there and what he has. */
    private static Map<Integer, Item> kinds(ServerLevel world, Farm.Plot plot, Map<Item, Integer> seeds) {
        Map<Integer, Map<Item, Integer>> rows = new LinkedHashMap<>();
        for (BlockPos g : plot.cells()) {
            if (plot.bed(plot.x(g), plot.z(g))) {
                Map<Item, Integer> row = rows.computeIfAbsent(row(plot, g), key -> new LinkedHashMap<>());
                Item kind = kind(world.getBlockState(g.above()));
                if (kind != null) {
                    row.merge(kind, 1, Integer::sum);
                }
            }
        }
        List<Item> sown = Farm.sow(List.copyOf(rows.values()), seeds);
        Map<Integer, Item> kinds = new HashMap<>();
        int index = 0;
        for (Integer row : rows.keySet()) {
            kinds.put(row, sown.get(index++));
        }
        return kinds;
    }

    /** The beds of every section come first, then what makes the farm bigger and prettier. */
    private Step next(BoryaEntity who, ServerLevel world) {
        long time = world.getGameTime();
        this.later.values().removeIf(to -> time >= to);
        Farm farm = who.life().farm;
        Set<String> lacks = new LinkedHashSet<>();
        this.empty = false;
        this.open = false;
        this.alike = false;
        this.dark = false;
        farm.full = false;
        List<Farm.Section> sections = farm.sections();
        for (int i = 0; i < sections.size(); i++) {
            Farm.Plot plot = farm.plot(world);
            Step step = loaded(world, plot) ? this.works(who, world, plot, lacks) : null;
            if (step != null) {
                return step;
            }
            farm.turns();
        }
        farm.lacks = String.join(Farm.AND, lacks);
        if (who.life().craft != null) {
            return null;
        }
        Farm.Plot plot = farm.plot(world);
        Map<Item, Integer> seeds = seeds(who);
        boolean bare = this.empty && seeds.isEmpty();
        BlockPos stored = bare ? chest(world, farm, box -> Box.has(box, Farming::seed)) : null;
        if (stored != null) {
            return new Step(Act.CHEST, stored, stored, 0.0, Farming::seed, SEEDS_KEPT);
        }
        if (this.empty || this.alike) {
            Step forage = this.forage(who, world, plot, bare);
            if (forage != null) {
                return forage;
            }
        }
        fruitIntoSeeds(who, world, seeds);
        if (!this.empty && lacks.isEmpty() && !this.open) {
            if (seeds.values().stream().mapToInt(Integer::intValue).sum() >= SEEDS_TO_GROW && grows(who, world, farm)) {
                return null;
            }
            if (this.dark) {
                this.makes(who, world, Items.TORCH, TORCHES);
                if (who.life().craft != null) {
                    return null;
                }
            }
        }
        Step compost = this.compost(who, world, farm, this.empty ? null : spare(seeds), lacks.isEmpty());
        if (compost != null) {
            return compost;
        }
        Step store = this.store(who, world, farm, lacks.isEmpty());
        return store != null || this.empty || this.open || !lacks.isEmpty() ? store : this.adorns(who, world, farm);
    }

    /** What is to be done on the beds of one section. */
    private Step works(BoryaEntity who, ServerLevel world, Farm.Plot plot, Set<String> lacks) {
        Farm farm = who.life().farm;
        Map<Act, BlockPos> best = new HashMap<>();
        List<BlockPos> cells = plot.cells();
        Map<Item, Integer> seeds = seeds(who);
        Map<Integer, Item> kinds = kinds(world, plot, seeds);

        boolean shovel = !WoodenThings.my(who, WoodenThings.Thing.SHOVEL).isEmpty();
        boolean meal = Box.has(who.bag(), s -> s.is(Items.BONE_MEAL));
        int posts = 0;
        int holes = 0;
        boolean empty = false;
        for (BlockPos g : cells) {
            int x = plot.x(g);
            int z = plot.z(g);
            BlockPos over = g.above();
            BlockState ground = world.getBlockState(g);
            BlockState up = world.getBlockState(over);
            boolean bed = plot.bed(x, z);
            boolean ring = plot.fence(x, z);
            boolean gate = plot.gate(x, z);
            boolean spring = plot.spring(x, z);
            boolean wet = (bed || spring) && world.getFluidState(plot.springOf(x, z)).isSource();
            if (bed && ripe(up)) {
                this.offers(best, who, Act.REAP, over);
            } else if (!ring && plot.oldFence(x, z) && (up.is(BlockTags.WOODEN_FENCES) || up.is(BlockTags.FENCE_GATES))) {
                this.offers(best, who, Act.UNFENCE, over);
            } else if (ring && (up.is(BlockTags.FENCES) || up.is(BlockTags.FENCE_GATES) || up.is(BlockTags.WALLS))) {
                if (plot.light(x, z) && world.getBlockState(over.above()).isAir()) {
                    if (Box.has(who.bag(), s -> s.is(Items.TORCH))) {
                        this.offers(best, who, Act.TORCH, over.above());
                    } else {
                        this.dark = true;
                    }
                }
                continue;
            } else if (!(bed && crop(up)) && (clears(world, over, up) || ownFlower(farm, over, up))) {
                this.offers(best, who, Act.CLEAR, over);
            } else if (clears(world, over.above(), world.getBlockState(over.above()))) {
                this.offers(best, who, Act.CLEAR, over.above());
            } else if (spring && !wet) {
                if (FarmSite.soil(ground) || ground.canBeReplaced()) {
                    this.offers(best, who, Act.WATER, g);
                }
            } else if (spring) {
                if (ground.is(Blocks.WATER) && up.isAir()) {
                    this.offers(best, who, Act.LID, g);
                }
            } else if (ground.canBeReplaced()) {
                holes++;
                this.offers(best, who, Act.FILL, g);
            } else if (ring && up.isAir()) {
                posts++;
                if (!gate) {
                    this.offers(best, who, Act.FENCE, over);
                }
            } else if (plot.lane(x, z) && shovel && up.isAir() && (ground.is(BlockTags.DIRT) || ground.is(Blocks.FARMLAND))) {
                this.offers(best, who, Act.PATH, g);
            } else if (bed && up.isAir()) {
                Item kind = kinds.get(row(plot, g));
                boolean left = stems(kind) && Farm.fruitPlace(x - plot.laneOf(x));
                if ((ground.is(BlockTags.DIRT) || ground.is(Blocks.DIRT_PATH)) && wet && !left) {
                    this.offers(best, who, Act.TILL, g);
                } else if (ground.is(Blocks.FARMLAND) && !left) {
                    if (kind != null && seeds.containsKey(kind) && Farming.leavesRoom(world, over, Farming.crop(kind)) && SeasonalWork.canPlant(world, over, Farming.crop(kind))) {
                        this.offers(best, who, Act.PLANT, over);
                    } else {
                        empty = true;
                    }
                }
            } else if (bed && meal && crop(up) && up.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(world, over, up)) {
                this.offers(best, who, Act.BONE, over);
            }
        }

        BlockPos act = best.get(Act.REAP);
        if (act != null) {
            return inside(world, plot, Act.REAP, act);
        }
        ItemEntity lies = this.lying(who, world, plot);
        if (lies != null) {
            return outside(Act.PICK, lies.blockPosition());
        }
        for (Act one : List.of(Act.UNFENCE, Act.CLEAR)) {
            if (best.containsKey(one)) {
                return outside(one, best.get(one));
            }
        }
        if (best.containsKey(Act.FILL)) {
            boolean has = Box.has(who.bag(), s -> s.is(Items.DIRT));
            farm.earth = has ? farm.earth : 0;
            this.earth = has ? this.earth : Math.max(this.earth, Math.min(holes, EARTH_AT_ONCE));
            Step dig = this.earth > 0 ? this.earth(who, world, farm) : null;
            if (dig != null) {
                return dig;
            }
            if (has) {
                return outside(Act.FILL, best.get(Act.FILL));
            }
            lacks.add("земля");
        }
        if (best.containsKey(Act.WATER) && !best.containsKey(Act.FILL)) {
            Step water = this.water(who, world, best.get(Act.WATER), lacks);
            if (water != null) {
                return water;
            }
        }
        if (best.containsKey(Act.LID)) {
            BlockPos open = best.get(Act.LID);
            int lane = plot.x(open);
            Step lid = this.with(who, world, lacks, "люк, чтобы накрыть воду", LID, () -> wooden(who, "_trapdoor"), 1, new Step(Act.LID, open, plot.at(lane, besides(plot, lane, plot.z(open))).above(), HAND));
            if (lid != null) {
                return lid;
            }
        }
        if (best.containsKey(Act.PATH)) {
            return outside(Act.PATH, best.get(Act.PATH));
        }
        if (best.containsKey(Act.FENCE)) {
            Step fence = this.with(who, world, lacks, "забор", FENCE, () -> wooden(who, "_fence"), posts, outside(Act.FENCE, best.get(Act.FENCE)));
            if (fence != null) {
                return fence;
            }
        } else if (posts > 0) {
            // The gate comes last: until then he walks out through the gap.
            BlockPos at = plot.cells().stream().filter(g -> plot.gate(plot.x(g), plot.z(g))).findFirst().orElseThrow().above();
            Step gate = this.later.containsKey(at) ? null : this.with(who, world, lacks, "калитка", GATE, () -> wooden(who, "_fence_gate"), 1, outside(Act.FENCE, at));
            if (gate != null) {
                return gate;
            }
        }
        if (best.containsKey(Act.TILL)) {
            Step till = this.with(who, world, lacks, "мотыга", Farming.THIS_HOE, () -> WoodenThings.stoneByHim(who) >= 2 ? Items.STONE_HOE : Items.WOODEN_HOE, 1, inside(world, plot, Act.TILL, best.get(Act.TILL)));
            if (till != null) {
                return till;
            }
        }
        if (best.containsKey(Act.PLANT)) {
            return inside(world, plot, Act.PLANT, best.get(Act.PLANT));
        }
        if (best.containsKey(Act.BONE)) {
            return inside(world, plot, Act.BONE, best.get(Act.BONE));
        }
        if (best.containsKey(Act.TORCH)) {
            return outside(Act.TORCH, best.get(Act.TORCH));
        }
        if (empty && seeds.isEmpty()) {
            lacks.add("семена");
        }
        this.empty |= empty;
        this.open |= !best.isEmpty();
        this.alike |= kinds.size() > new HashSet<>(kinds.values()).size();
        return null;
    }

    /**
     * An ornament beside the farm or on its fence.
     *
     * @param at the place for it, for a path the ground
     * @param stand where he goes for it
     * @param what what it takes, {@code null} for a path
     */
    private record Ornament(BlockPos at, BlockPos stand, Predicate<ItemStack> what) {
    }

    /** A path to the gate with a light on both sides of it, flowers along the fence and a scarecrow at the corner. */
    private static List<Ornament> ornaments(Farm.Plot plot) {
        int front = -plot.end() - 1;
        List<Ornament> all = new ArrayList<>();
        for (int z : new int[] {front, front - 1}) {
            all.add(new Ornament(plot.at(0, z), plot.at(0, z).above(), null));
        }
        for (int x : new int[] {1, -1}) {
            all.add(new Ornament(plot.at(x, -plot.end()).above(2), plot.at(0, front).above(), LIGHT));
        }
        for (int x : new int[] {3, 4, -3, -4}) {
            if (x > plot.left()) {
                all.add(new Ornament(plot.at(x, front).above(), plot.at(x, front).above(), FLOWER));
            }
        }
        for (int z = 1 - plot.end(); z < plot.back(); z += 2) {
            for (int x : new int[] {plot.right() + 1, plot.left() - 1}) {
                all.add(new Ornament(plot.at(x, z).above(), plot.at(x, z).above(), FLOWER));
            }
        }
        BlockPos corner = plot.at(plot.right(), front).above();
        BlockPos before = plot.at(plot.right(), front - 1).above();
        all.add(new Ornament(corner, before, FENCE));
        all.add(new Ornament(corner.above(), before, HAY));
        all.add(new Ornament(corner.above(2), before, HEAD));
        return all;
    }

    /** Only out of what he has himself: the player's lanterns stay in the chests. */
    private Step adorns(BoryaEntity who, ServerLevel world, Farm farm) {
        boolean flowers = false;
        for (int i = 0; i < farm.sections().size(); i++, farm.turns()) {
            Farm.Section section = farm.section();
            if (!loaded(world, section.plot()) || FarmSite.growing(world, farm, section, who.home().home())) {
                continue;
            }
            for (Ornament one : ornaments(section.plot())) {
                if (!this.fits(who, world, farm, one)) {
                    continue;
                }
                if (one.what() == null) {
                    return outside(Act.PATH, one.at());
                }
                if (one.what() == FENCE && !Box.has(who.bag(), HAY)) {
                    // A post alone is no scarecrow.
                    BlockPos wheat = chest(world, farm, box -> Box.count(box, s -> s.is(Items.WHEAT)) >= WHEAT_FOR_HAY);
                    if (Box.count(who.bag(), s -> s.is(Items.WHEAT)) >= WHEAT_FOR_HAY) {
                        this.makes(who, world, Items.HAY_BLOCK, 1);
                    } else if (wheat != null) {
                        return new Step(Act.CHEST, wheat, wheat, 0.0, s -> s.is(Items.WHEAT), WHEAT_FOR_HAY);
                    }
                } else if (Box.has(who.bag(), one.what())) {
                    Predicate<ItemStack> what = one.what() == LIGHT && Box.has(who.bag(), LAMP) ? LAMP : one.what();
                    return new Step(Act.ADORN, one.at(), one.stand(), HAND, what, 1);
                } else if (one.what() == FENCE) {
                    this.makes(who, world, wooden(who, "_fence"), 1);
                } else if (one.what() == LIGHT) {
                    this.makes(who, world, Items.TORCH, TORCHES);
                }
                flowers |= one.what() == FLOWER;
                if (who.life().craft != null) {
                    return null;
                }
            }
        }
        return flowers ? this.flower(who, world, farm) : null;
    }

    private boolean fits(BoryaEntity who, ServerLevel world, Farm farm, Ornament one) {
        BlockPos at = one.at();
        if (farm.adorned.contains(at.asLong()) || this.later.containsKey(at) || who.home().home() != null && BoryaBed.inHome(who.home().home(), at)) {
            return false;
        }
        if (one.what() == null) {
            return world.getBlockState(at).is(BlockTags.DIRT) && world.getBlockState(at.above()).isAir() && !WoodenThings.my(who, WoodenThings.Thing.SHOVEL).isEmpty();
        }
        BlockState s = world.getBlockState(at);
        BlockState under = world.getBlockState(at.below());
        return s.canBeReplaced() && s.getFluidState().isEmpty() && (one.what() == FLOWER ? under.is(BlockTags.DIRT) : one.what() == HEAD ? under.is(Blocks.HAY_BLOCK)
            : one.what() == FENCE ? FarmSite.soil(under) : under.is(BlockTags.WOODEN_FENCES));
    }

    private void makes(BoryaEntity who, ServerLevel world, Item item, int need) {
        long time = world.getGameTime();
        String key = item == null ? "" : Recipes.id(item);
        if (item != null && time >= this.again.getOrDefault(key, 0L) && world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer you) {
            this.again.put(key, time + AGAIN);
            ClearsArea.makes(who, you.getUUID(), item, need);
        }
    }

    /** A wild flower nearby, not one the player has planted. */
    private Step flower(BoryaEntity who, ServerLevel world, Farm farm) {
        long time = world.getGameTime();
        if (time < this.flowersIn) {
            return null;
        }
        BlockPos at = farm.yard().water();
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-GRASS_FAR, 0, -GRASS_FAR), at.offset(GRASS_FAR, 0, GRASS_FAR))) {
            if (!world.hasChunk(p.getX() >> 4, p.getZ() >> 4)) {
                continue;
            }
            BlockPos top = p.atY(world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()));
            BlockState s = world.getBlockState(top);
            if (FLOWER.test(new ItemStack(s.getBlock())) && clears(world, top, s) && !farm.adorned.contains(top.asLong()) && !this.later.containsKey(top) && Math.abs(top.getY() - at.getY()) <= 8
                && (best == null || top.distSqr(who.blockPosition()) < best.distSqr(who.blockPosition()))) {
                best = top;
            }
        }
        if (best == null) {
            this.flowersIn = time + LATER;
            return null;
        }
        return outside(Act.FLOWER, best);
    }

    /** The harvest he does not need goes into a chest by the gate. */
    private Step store(BoryaEntity who, ServerLevel world, Farm farm, boolean makes) {
        if (who.life().craft != null || Treasures.spare(who) < Treasures.SPARE) {
            return null;
        }
        BlockPos at = chest(world, farm, ClearsArea::roomIn);
        if (at != null) {
            return this.later.containsKey(at) ? null : new Step(Act.STORE, at, at, 0.0);
        }
        return makes ? this.puts(who, world, farm, Items.CHEST) : null;
    }

    /** @return a chest by the gate, or {@code null} */
    public static BlockPos chest(ServerLevel world, Farm farm, Predicate<Container> fits) {
        return gatePlaces(farm).stream().filter(p -> world.getBlockState(p).is(Blocks.CHEST) && Box.at(world, p) instanceof Container box && fits.test(box)).findFirst().orElse(null);
    }

    /** Earth for the holes from around the farm: bumps first, and never deeper than one block. */
    private Step earth(BoryaEntity who, ServerLevel world, Farm farm) {
        BlockPos at = farm.section().plot().water();
        Area.Part frame = farm.section().plot().frame();
        List<Farm.Plot> all = farm.sections().stream().map(Farm.Section::last).toList();
        BlockPos best = null;
        double price = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(frame.x1() - EARTH_FAR, at.getY(), frame.z1() - EARTH_FAR, frame.x2() + EARTH_FAR, at.getY(), frame.z2() + EARTH_FAR)) {
            if (all.stream().anyMatch(last -> last.covers(p, 2)) || !world.hasChunk(p.getX() >> 4, p.getZ() >> 4)) {
                continue;
            }
            BlockPos top = p.atY(world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1);
            double far = top.distSqr(who.blockPosition()) + (top.getY() > at.getY() ? 0.0 : 1000.0);
            if (far < price && Math.abs(top.getY() - at.getY()) <= 4 && !this.later.containsKey(top) && world.getBlockState(top).is(BlockTags.DIRT)
                && !Placed.of(world).exists(top) && !crop(world.getBlockState(top.above())) && (who.home().home() == null || !BoryaBed.inHome(who.home().home(), top.above()))
                && Direction.Plane.HORIZONTAL.stream().map(top::relative).allMatch(q -> world.getFluidState(q).isEmpty()
                    && world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ()) - 1 <= top.getY())) {
                price = far;
                best = top;
            }
        }
        return best == null ? null : new Step(Act.EARTH, best, best.above(), HAND);
    }

    /** @return a kind of seeds there are too many of, or {@code null} */
    private static Item spare(Map<Item, Integer> seeds) {
        return SPARE.stream().filter(kind -> seeds.getOrDefault(kind, 0) > SEEDS_KEPT).findFirst().orElse(null);
    }

    /** Beside the way to the gate, clear of the farm as big as it may get. */
    private static List<BlockPos> gatePlaces(Farm farm) {
        Farm.Plot last = farm.yard();
        List<BlockPos> all = new ArrayList<>();
        for (int x : new int[] {1, -1, 2, -2}) {
            for (int up : new int[] {1, 0, 2}) {
                all.add(last.at(x, -last.end() - 1).above(up));
            }
        }
        return all;
    }

    /** @return the composter by the farm, or {@code null} */
    public static BlockPos composter(ServerLevel world, Farm farm) {
        return gatePlaces(farm).stream().filter(p -> world.getBlockState(p).is(Blocks.COMPOSTER)).findFirst().orElse(null);
    }

    /**
     * Seeds he has too many of turn into bone meal.
     *
     * @param spare what goes in, {@code null} when there is nothing to spare
     * @param makes whether he may spend wood on a composter: the farm itself comes first
     */
    private Step compost(BoryaEntity who, ServerLevel world, Farm farm, Item spare, boolean makes) {
        Farm.Plot last = farm.yard();
        BlockPos at = composter(world, farm);
        if (at != null) {
            int level = world.getBlockState(at).getValue(ComposterBlock.LEVEL);
            boolean work = level == ComposterBlock.READY || level < ComposterBlock.MAX_LEVEL && spare != null;
            return work && !this.later.containsKey(at) ? new Step(Act.COMPOST, at, last.at(0, -last.end() - 1).atY(at.getY()), HAND) : null;
        }
        return spare == null || !makes ? null : this.puts(who, world, farm, Items.COMPOSTER);
    }

    /** One more thing beside the gate: from the bag, from the chests of the home or made by himself. The player is not bothered about it. */
    private Step puts(BoryaEntity who, ServerLevel world, Farm farm, Item thing) {
        BlockPos place = gatePlaces(farm).stream()
            .filter(p -> !this.later.containsKey(p) && FarmSite.soil(world.getBlockState(p.below())) && WoodenThings.maySetDown(world, who, p)).findFirst().orElse(null);
        if (place == null) {
            return null;
        }
        Predicate<ItemStack> what = s -> s.is(thing);
        if (Box.has(who.bag(), what)) {
            Farm.Plot last = farm.yard();
            return new Step(Act.SET, place, last.at(0, -last.end() - 1).atY(place.getY()), HAND, what, 1);
        }
        long time = world.getGameTime();
        String key = Recipes.id(new ItemStack(thing));
        if (time < this.again.getOrDefault(key, 0L)) {
            return null;
        }
        this.again.put(key, time + AGAIN);
        BlockPos chest = HouseholdChests.foundChest(who, world, what);
        if (chest != null) {
            return new Step(Act.CHEST, chest, chest, 0.0, what, 1);
        }
        if (world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer you && !ClearsArea.makes(who, you.getUUID(), thing, 1) && who.firewood() == null) {
            SeasonalWork.requestWood(who, LOGS);
        }
        return null;
    }

    private void offers(Map<Act, BlockPos> best, BoryaEntity who, Act act, BlockPos at) {
        BlockPos was = best.get(act);
        if (!this.later.containsKey(at) && (was == null || at.distToCenterSqr(who.position()) < was.distToCenterSqr(who.position()))) {
            best.put(act, at);
        }
    }

    private ItemEntity lying(BoryaEntity who, ServerLevel world, Farm.Plot plot) {
        AABB box = plot.frame().box().inflate(2.0, 1.0, 2.0);
        // The earth he digs falls out away from the farm.
        AABB here = who.getBoundingBox().inflate(3.0);
        return world.getEntitiesOfClass(ItemEntity.class, box.minmax(here), e -> (box.intersects(e.getBoundingBox()) || e.getItem().is(Items.DIRT) && here.intersects(e.getBoundingBox())) && e.isAlive() && e.getAge() > 20 && !this.later.containsKey(e.blockPosition())
                && (Farming.seed(e.getItem()) || Treasures.harvest(e.getItem()) || FENCE.or(GATE).or(LID).test(e.getItem()) || e.getItem().is(Items.DIRT)))
            .stream().min((a, b) -> Double.compare(who.distanceToSqr(a), who.distanceToSqr(b))).orElse(null);
    }

    /** A thing for the step: from the bag, from the chests of the home, made by himself, or asked for. */
    private Step with(BoryaEntity who, ServerLevel world, Set<String> lacks, String words, Predicate<ItemStack> fits, Supplier<Item> makes, int count, Step then) {
        if (Box.has(who.bag(), fits)) {
            return then;
        }
        long time = world.getGameTime();
        lacks.add(words);
        if (time < this.again.getOrDefault(words, 0L) || who.life().craft != null) {
            return null;
        }
        this.again.put(words, time + AGAIN);
        BlockPos chest = HouseholdChests.foundChest(who, world, fits);
        if (chest != null) {
            return new Step(Act.CHEST, chest, chest, 0.0, fits, count);
        }
        ServerPlayer you = world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer near ? near : null;
        Item item = makes.get();
        if (you == null || item != null && ClearsArea.makes(who, you.getUUID(), item, count)) {
            return null;
        }
        if (item == null && who.firewood() == null) {
            SeasonalWork.requestWood(who, LOGS);
        } else if (who.life().offers(Life.day(world), "ферма: " + words, 2)) {
            BoryaChat.tells(you, who, "Для своей фермы Боре не хватает вещи: " + words + ". Сделать её ему не из чего. Попроси у игрока.",
                "Мне для фермы нужно вот что: " + words + ". Не поможешь?", () -> true);
        }
        return null;
    }

    /** The kind of wood he has most of. @return {@code null} when there is none at all */
    private static Item wooden(BoryaEntity who, String what) {
        Map<String, Integer> has = Stock.all(who, null, false);
        String best = null;
        int most = 0;
        for (String wood : WOODS) {
            int planks = has.getOrDefault(wood + "_planks", 0) + 4 * (has.getOrDefault(wood + "_log", 0) + has.getOrDefault(wood + "_stem", 0));
            if (planks > most) {
                most = planks;
                best = wood;
            }
        }
        return best == null || most < 6 ? null : Recipes.item(best + what);
    }

    private Step water(BoryaEntity who, ServerLevel world, BlockPos at, Set<String> lacks) {
        boolean holds = Direction.stream().filter(side -> side != Direction.UP).allMatch(side -> world.getBlockState(at.relative(side)).isFaceSturdy(world, at.relative(side), side.getOpposite())
            || world.getBlockState(at.relative(side)).is(Blocks.FARMLAND) || world.getBlockState(at.relative(side)).is(Blocks.DIRT_PATH));
        if (!holds) {
            return null;
        }
        if (Box.has(who.bag(), s -> s.is(Items.WATER_BUCKET))) {
            return outside(Act.WATER, at);
        }
        Step bucket = this.with(who, world, lacks, "ведро", BUCKET, () -> Items.BUCKET, 1, new Step(Act.DIP, at, at, HAND));
        if (bucket == null || bucket.act() == Act.CHEST) {
            return bucket;
        }
        long time = world.getGameTime();
        if (time >= this.again.getOrDefault("вода", 0L)) {
            // Two more sources beside it: what he takes fills up at once.
            Shore.Spot spot = Shore.find(world, at, WATER_FAR, 2, 1.0, HAND, who.getBbHeight());
            if (spot != null && !this.later.containsKey(spot.water())) {
                return new Step(Act.DIP, spot.water(), spot.bank(), HAND + 0.5);
            }
            this.again.put("вода", time + AGAIN);
        }
        lacks.add("вода, рядом её нет");
        return null;
    }

    /** Seeds come out of the grass; a wild pumpkin or a melon is a find. */
    private Step forage(BoryaEntity who, ServerLevel world, Farm.Plot plot, boolean needs) {
        long time = world.getGameTime();
        if (time < this.forageIn || this.grass >= GRASS_AT_ONCE) {
            return null;
        }
        BlockPos at = plot.water();
        BlockPos best = null;
        boolean wild = false;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-GRASS_FAR, 0, -GRASS_FAR), at.offset(GRASS_FAR, 0, GRASS_FAR))) {
            if (!world.hasChunk(p.getX() >> 4, p.getZ() >> 4) || who.life().farm.has(world, p)) {
                continue;
            }
            BlockPos top = p.atY(world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()));
            BlockState on = world.getBlockState(top);
            boolean found = wild(world, top.below()) && !Box.has(who.bag(), s -> s.is(world.getBlockState(top.below()).getBlock().asItem()));
            boolean blade = needs && (on.is(Blocks.SHORT_GRASS) || on.is(Blocks.TALL_GRASS) || on.is(Blocks.FERN) || on.is(Blocks.LARGE_FERN));
            BlockPos goal = found ? top.below() : top;
            if ((found || blade && !wild) && !this.later.containsKey(goal) && Math.abs(goal.getY() - at.getY()) <= 8
                && (best == null || found && !wild || goal.distSqr(who.blockPosition()) < best.distSqr(who.blockPosition()))) {
                best = goal.immutable();
                wild |= found;
            }
        }
        if (best == null) {
            this.forageIn = time + LATER;
            return null;
        }
        this.grass++;
        if (this.grass >= GRASS_AT_ONCE) {
            this.forageIn = time + AGAIN;
            this.grass = 0;
        }
        return outside(wild ? Act.FRUIT : Act.GRASS, best);
    }

    /** Nobody's: not put by a player, without a stem and without a bed around. */
    private static boolean wild(ServerLevel world, BlockPos p) {
        return fruit(world.getBlockState(p)) && !Placed.of(world).exists(p)
            && BlockPos.betweenClosedStream(p.offset(-3, -1, -3), p.offset(3, 0, 3)).noneMatch(q -> world.getBlockState(q).is(Blocks.FARMLAND) || crop(world.getBlockState(q)));
    }

    private static void fruitIntoSeeds(BoryaEntity who, ServerLevel world, Map<Item, Integer> seeds) {
        if (!(world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer you)) {
            return;
        }
        if (!seeds.containsKey(Items.PUMPKIN_SEEDS) && Box.has(who.bag(), s -> s.is(Items.PUMPKIN))) {
            ClearsArea.makes(who, you.getUUID(), Items.PUMPKIN_SEEDS, 4);
        } else if (!seeds.containsKey(Items.MELON_SEEDS) && Box.count(who.bag(), s -> s.is(Items.MELON_SLICE)) >= 4) {
            ClearsArea.makes(who, you.getUUID(), Items.MELON_SEEDS, 4);
        }
    }

    /** Everything is sown and there are seeds to spare: a little more ground, when nothing of the player's is there. */
    private static boolean grows(BoryaEntity who, ServerLevel world, Farm farm) {
        farm.full = true;
        for (int i = 0; i < farm.sections().size(); i++) {
            if (!loaded(world, farm.section().plot())) {
                farm.full = false;
            } else if (FarmSite.growing(world, farm, farm.section(), who.home().home())) {
                farm.full = false;
                if (Life.day(world) > farm.grownDay) {
                    farm.grows(world);
                    who.life().day.add("Боря расширил свою ферму", false);
                    McFriend.LOGGER.info("Боря: ферма — расширяю, ступень {}", farm.section().plot().stage());
                    return true;
                }
            }
            farm.turns();
        }
        return false;
    }

    private boolean acts(BoryaEntity who, ServerLevel world, Farm.Plot plot, Step now) {
        BlockPos at = now.at();
        BlockState s = world.getBlockState(at);
        switch (now.act()) {
            case UNFENCE, CLEAR, EARTH, GRASS, FLOWER, FRUIT -> {
                boolean fits = now.act() == Act.UNFENCE ? s.is(BlockTags.WOODEN_FENCES) || s.is(BlockTags.FENCE_GATES) : now.act() == Act.FRUIT ? wild(world, at) : clears(world, at, s) || now.act() == Act.CLEAR && ownFlower(who.life().farm, at, s);
                if (fits && !Burrow.diggingOut(who, world, at, this)) {
                    return false;
                }
                world.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.0)).forEach(e -> takes(who, e));
                if (now.act() == Act.EARTH) {
                    this.earth--;
                    who.life().farm.earth++;
                }
            }
            case PICK -> world.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.5)).forEach(e -> {
                if (!takes(who, e)) {
                    this.later.put(e.blockPosition(), world.getGameTime() + LATER);
                }
            });
            case REAP -> {
                if (ripe(s)) {
                    List<ItemStack> loot = Block.getDrops(s, world, at, null, who, new ItemStack(Items.IRON_HOE));
                    world.destroyBlock(at, false, who);
                    HouseholdChests.placedDrop(who, loot);
                    who.swing(InteractionHand.MAIN_HAND);
                    world.sendParticles(ParticleTypes.COMPOSTER, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 6, 0.25, 0.2, 0.25, 0.02);
                }
            }
            case FILL -> {
                if (s.canBeReplaced() && !stands(who, world, at) && spends(who, i -> i.is(Items.DIRT)) != null) {
                    who.life().farm.earth = Math.max(0, who.life().farm.earth - 1);
                    puts(who, world, at, Blocks.DIRT.defaultBlockState(), SoundEvents.GRASS_PLACE);
                }
            }
            case DIP -> {
                if (Shore.open(world, at) && spends(who, i -> i.is(Items.BUCKET)) != null) {
                    HouseholdChests.placedThing(who, new ItemStack(Items.WATER_BUCKET));
                    who.swing(InteractionHand.MAIN_HAND);
                    world.playSound(null, at, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
            }
            case WATER -> {
                if (!world.getFluidState(at).isSource() && spends(who, i -> i.is(Items.WATER_BUCKET)) != null) {
                    HouseholdChests.placedThing(who, new ItemStack(Items.BUCKET));
                    puts(who, world, at, Blocks.WATER.defaultBlockState(), SoundEvents.BUCKET_EMPTY);
                }
            }
            case LID -> {
                Item lid = s.is(Blocks.WATER) && !stands(who, world, at) ? spends(who, LID) : null;
                if (lid instanceof BlockItem block) {
                    puts(who, world, at, block.getBlock().defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.WATERLOGGED, true)
                        .setValue(TrapDoorBlock.FACING, plot.gate()), SoundEvents.WOOD_PLACE);
                }
            }
            case PATH -> {
                if (FarmSite.soil(s) && world.getBlockState(at.above()).isAir()) {
                    HouseholdChests.wearTool(who, i -> i.is(ItemTags.SHOVELS));
                    puts(who, world, at, Blocks.DIRT_PATH.defaultBlockState(), SoundEvents.SHOVEL_FLATTEN);
                    if (!who.life().farm.has(world, at)) {
                        who.life().farm.adorned.add(at.asLong());
                    }
                }
            }
            case FENCE -> {
                if (stands(who, world, at)) {
                    this.steps(who, world, plot, at);
                    return true;
                }
                boolean gate = plot.gate(plot.x(at), plot.z(at));
                Item item = s.isAir() ? spends(who, gate ? GATE : FENCE) : null;
                if (item instanceof BlockItem block) {
                    BlockState post = block.getBlock().defaultBlockState();
                    if (gate && !world.getBlockState(at.below()).is(BlockTags.DIRT)) {
                        // An old bed or a path stays under a gate, unlike under a fence, and it is too low for him to walk through.
                        world.setBlock(at.below(), Blocks.DIRT.defaultBlockState(), 3);
                    }
                    puts(who, world, at, gate ? post.setValue(FenceGateBlock.FACING, plot.gate()) : Block.updateFromNeighbourShapes(post, world, at), SoundEvents.WOOD_PLACE);
                }
            }
            case TORCH -> {
                if (s.isAir() && spends(who, i -> i.is(Items.TORCH)) != null) {
                    puts(who, world, at, Blocks.TORCH.defaultBlockState(), SoundEvents.WOOD_PLACE);
                }
            }
            case TILL -> {
                if ((s.is(BlockTags.DIRT) || s.is(Blocks.DIRT_PATH)) && Box.has(who.bag(), Farming.THIS_HOE)) {
                    HouseholdChests.wearTool(who, Farming.THIS_HOE);
                    puts(who, world, at, Blocks.FARMLAND.defaultBlockState(), SoundEvents.HOE_TILL);
                }
            }
            case PLANT -> plants(who, world, plot, at);
            case BONE -> {
                for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
                    if (who.bag().getItem(slot).is(Items.BONE_MEAL) && BoneMealItem.growCrop(who.bag().getItem(slot), world, at)) {
                        who.bag().setChanged();
                        who.swing(InteractionHand.MAIN_HAND);
                        world.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, at, 15);
                        break;
                    }
                }
            }
            case SET -> {
                if (WoodenThings.maySetDown(world, who, at) && spends(who, now.what()) instanceof BlockItem block) {
                    BlockState thing = block.getBlock().defaultBlockState();
                    puts(who, world, at, thing.is(Blocks.CHEST) ? thing.setValue(ChestBlock.FACING, plot.gate()) : thing, SoundEvents.WOOD_PLACE);
                }
            }
            case ADORN -> {
                if (!s.canBeReplaced() || stands(who, world, at)) {
                    this.later.put(at, world.getGameTime() + AGAIN);
                } else if (spends(who, now.what()) instanceof BlockItem block) {
                    BlockState thing = block.getBlock() == Blocks.PUMPKIN ? Blocks.CARVED_PUMPKIN.defaultBlockState() : block.getBlock().defaultBlockState();
                    if (thing.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                        thing = thing.setValue(BlockStateProperties.HORIZONTAL_FACING, plot.gate());
                    }
                    puts(who, world, at, Block.updateFromNeighbourShapes(thing, world, at), thing.getSoundType().getPlaceSound());
                    who.life().farm.adorned.add(at.asLong());
                }
            }
            case COMPOST -> composts(who, world, at, s);
            default -> {
            }
        }
        return true;
    }

    private static void plants(BoryaEntity who, ServerLevel world, Farm.Plot plot, BlockPos at) {
        if (!world.getBlockState(at).isAir() || !world.getBlockState(at.below()).is(Blocks.FARMLAND)) {
            return;
        }
        Item kind = kinds(world, plot, seeds(who)).get(row(plot, at));
        if (kind != null && spends(who, i -> i.is(kind)) != null) {
            puts(who, world, at, Farming.crop(kind).defaultBlockState(), SoundEvents.CROP_PLANTED);
        }
    }

    private static void composts(BoryaEntity who, ServerLevel world, BlockPos at, BlockState s) {
        if (!s.is(Blocks.COMPOSTER)) {
            return;
        }
        if (s.getValue(ComposterBlock.LEVEL) == ComposterBlock.READY) {
            HouseholdChests.placedThing(who, new ItemStack(Items.BONE_MEAL));
            puts(who, world, at, s.setValue(ComposterBlock.LEVEL, 0), SoundEvents.COMPOSTER_EMPTY);
            return;
        }
        Item spare = spare(seeds(who));
        if (spare != null && s.getValue(ComposterBlock.LEVEL) < ComposterBlock.MAX_LEVEL && spends(who, i -> i.is(spare)) != null) {
            BlockState now = ComposterBlock.insertItem(who, s, world, new ItemStack(spare), at);
            world.levelEvent(LevelEvent.COMPOSTER_FILL, at, now == s ? 0 : 1);
            who.swing(InteractionHand.MAIN_HAND);
        }
    }

    /** What is sown there: how many of each kind and how many of them are ripe. */
    public static Map<Item, int[]> crops(ServerLevel world, List<Farm.Plot> plots) {
        Map<Item, int[]> all = new LinkedHashMap<>();
        for (Farm.Plot plot : plots) {
            for (BlockPos g : plot.cells()) {
                BlockState up = world.getBlockState(g.above());
                Item kind = plot.bed(plot.x(g), plot.z(g)) ? kind(up) : null;
                if (kind != null) {
                    int[] count = all.computeIfAbsent(kind, key -> new int[2]);
                    count[0]++;
                    count[1] += ripe(up) ? 1 : 0;
                }
            }
        }
        return all;
    }

    private static void puts(BoryaEntity who, ServerLevel world, BlockPos at, BlockState state, SoundEvent sound) {
        if (!world.getBlockState(at).isAir() && state.is(Blocks.WATER)) {
            world.destroyBlock(at, false, who);
        }
        world.setBlock(at, state, 3);
        world.playSound(null, at, sound, SoundSource.BLOCKS, 0.9F, 1.0F);
        who.swing(InteractionHand.MAIN_HAND);
    }

    private static boolean stands(BoryaEntity who, ServerLevel world, BlockPos at) {
        return !world.getEntitiesOfClass(LivingEntity.class, new AABB(at), LivingEntity::isAlive).isEmpty();
    }

    /** He is in his own way: a step aside, and the post goes up later. */
    private void steps(BoryaEntity who, ServerLevel world, Farm.Plot plot, BlockPos at) {
        this.later.put(at, world.getGameTime() + 60L);
        if (who.getBoundingBox().intersects(new AABB(at))) {
            BlockPos lane = plot.at(0, 1).above();
            if (Terrain.standable(world, lane, who.getBbHeight())) {
                who.sendTo(lane);
            }
        }
    }

    /** One thing out of the bag. @return what it was, or {@code null} */
    private static Item spends(BoryaEntity who, Predicate<ItemStack> what) {
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack one = who.bag().getItem(slot);
            if (!one.isEmpty() && what.test(one)) {
                Item item = one.getItem();
                one.shrink(1);
                who.bag().setChanged();
                return item;
            }
        }
        return null;
    }

    private static boolean takes(BoryaEntity who, ItemEntity lying) {
        return lying.isAlive() && who.pull(lying);
    }
}
