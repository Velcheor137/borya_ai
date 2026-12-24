package net.donila.friend.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.Placed;
import net.donila.friend.life.Farm;
import net.donila.friend.life.Life;
import net.donila.friend.move.Terrain;
import net.donila.friend.skills.BranchPoints;
import net.donila.friend.skills.OpenSkills;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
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
    private static final Predicate<ItemStack> FENCE = s -> s.is(ItemTags.WOODEN_FENCES);
    private static final Predicate<ItemStack> GATE = s -> s.is(ItemTags.FENCE_GATES);
    private static final Predicate<ItemStack> LID = s -> s.is(ItemTags.WOODEN_TRAPDOORS);
    private static final Predicate<ItemStack> BUCKET = s -> s.is(Items.BUCKET) || s.is(Items.WATER_BUCKET);
    private static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "crimson", "warped");

    private enum Act {
        REAP, PICK, UNFENCE, CLEAR, FILL, DIP, WATER, LID, PATH, FENCE, TILL, PLANT, TORCH, FRUIT, GRASS, CHEST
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
    private int grass;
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
        if (plot == null || !Farm.able() || !HouseholdChests.mayWork(who) || who.errand() != null || who.life().craft != null || who.hasBagOverflow()
            || !plot.water().closerToCenterThan(who.position(), FAR) || !BlockStock.day(world) || Wood.rain(world, who) || !loaded(world, plot)) {
            return false;
        }
        // With the player he goes where the player goes, the farm waits unless it is right here.
        if (who.switched(Wheel.FOLLOWS) && !plot.covers(who.blockPosition(), 16)) {
            return false;
        }
        this.step = this.next(who, world, plot);
        return this.step != null;
    }

    private static boolean loaded(ServerLevel world, Farm.Plot plot) {
        return plot.cells().stream().allMatch(world::isLoaded);
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.done = 0;
        this.grass = 0;
        this.until = who.level().getGameTime() + SHIFT;
        this.sets(who, this.step);
    }

    private void sets(BoryaEntity who, Step next) {
        this.step = next;
        this.walks = true;
        if (next == null) {
            this.ended = true;
        } else if (next.act() == Act.CHEST) {
            this.toChest.began2(who, next.at());
        } else {
            this.walk.begin(who, GO_LONG);
        }
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || who.errand() != null || who.life().craft != null || !HouseholdChests.mayWork(who);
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
            this.sets(who, time >= this.until ? null : this.next(who, world, plot));
            return;
        }
        if (this.step.act() == Act.CHEST) {
            Step now = this.step;
            ToTheChest.Result result = this.toChest.tick(world, who, box -> HouseholdChests.takeFromBoxN(who, box, now.what(), now.count()));
            if (result != ToTheChest.Result.GO) {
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
        return new Step(act, at, act == Act.FENCE || act == Act.TORCH || act == Act.UNFENCE || act == Act.GRASS || act == Act.FRUIT || act == Act.PICK ? at : at.above(), act == Act.PICK ? 1.2 : HAND);
    }

    /** The beds are reached from the lane once the water is covered; until then there is nothing to spare. */
    private static Step inside(ServerLevel world, Farm.Plot plot, Act act, BlockPos at) {
        int z = plot.z(at);
        if (z == 0 && world.getBlockState(plot.water()).is(Blocks.WATER)) {
            z = 1;
        }
        return new Step(act, at, plot.at(0, z).above(), FROM_LANE);
    }

    private static boolean crop(BlockState s) {
        return s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock || s.getBlock() instanceof AttachedStemBlock || s.is(Blocks.PITCHER_CROP)
            || s.is(Blocks.TORCHFLOWER) || s.is(Blocks.TORCHFLOWER_CROP);
    }

    private static boolean fruit(BlockState s) {
        return s.is(Blocks.MELON) || s.is(Blocks.PUMPKIN);
    }

    private static boolean ripe(BlockState s) {
        return Farming.ripeHarvest(s) || s.is(Blocks.TORCHFLOWER) || fruit(s);
    }

    /** Grass, flowers and a bump of earth are taken away, but nothing that somebody has put here. */
    private static boolean clears(ServerLevel world, BlockPos p, BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !Placed.of(world).exists(p) && !s.hasBlockEntity()
            && (s.canBeReplaced() || s.is(BlockTags.FLOWERS) || s.is(BlockTags.DIRT) || s.is(Blocks.LEAF_LITTER));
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
        return plot.z(g) * 2 + (plot.x(g) > 0 ? 1 : 0);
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

    private Step next(BoryaEntity who, ServerLevel world, Farm.Plot plot) {
        long time = world.getGameTime();
        this.later.values().removeIf(to -> time >= to);
        Farm farm = who.life().farm;
        List<String> lacks = new ArrayList<>();
        Map<Act, BlockPos> best = new HashMap<>();
        List<BlockPos> cells = plot.cells();
        Map<Item, Integer> seeds = seeds(who);
        Map<Integer, Item> kinds = kinds(world, plot, seeds);

        boolean wet = world.getFluidState(plot.water()).isSource();
        boolean shovel = !WoodenThings.my(who, WoodenThings.Thing.SHOVEL).isEmpty();
        int posts = 0;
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
            if (bed && ripe(up)) {
                this.offers(best, who, Act.REAP, over);
            } else if (!ring && oldFence(plot, x, z) && (up.is(BlockTags.WOODEN_FENCES) || up.is(BlockTags.FENCE_GATES))) {
                this.offers(best, who, Act.UNFENCE, over);
            } else if (ring && (up.is(BlockTags.FENCES) || up.is(BlockTags.FENCE_GATES) || up.is(BlockTags.WALLS))) {
                if (plot.corner(x, z) && world.getBlockState(over.above()).isAir() && Box.has(who.bag(), s -> s.is(Items.TORCH))) {
                    this.offers(best, who, Act.TORCH, over.above());
                }
                continue;
            } else if (!crop(up) && clears(world, over, up)) {
                this.offers(best, who, Act.CLEAR, over);
            } else if (clears(world, over.above(), world.getBlockState(over.above()))) {
                this.offers(best, who, Act.CLEAR, over.above());
            } else if (x == 0 && z == 0 && !wet) {
                if (ground.is(BlockTags.DIRT) || ground.is(Blocks.DIRT_PATH) || ground.canBeReplaced()) {
                    this.offers(best, who, Act.WATER, g);
                }
            } else if (x == 0 && z == 0) {
                if (ground.is(Blocks.WATER) && up.isAir()) {
                    this.offers(best, who, Act.LID, g);
                }
            } else if (ground.canBeReplaced()) {
                this.offers(best, who, Act.FILL, g);
            } else if (ring && up.isAir()) {
                posts++;
                if (!gate) {
                    this.offers(best, who, Act.FENCE, over);
                }
            } else if (plot.lane(x, z) && shovel && up.isAir() && ground.is(BlockTags.DIRT)) {
                this.offers(best, who, Act.PATH, g);
            } else if (bed && up.isAir()) {
                Item kind = kinds.get(row(plot, g));
                boolean left = stems(kind) && Farm.fruitPlace(x);
                if (ground.is(BlockTags.DIRT) && wet && !left) {
                    this.offers(best, who, Act.TILL, g);
                } else if (ground.is(Blocks.FARMLAND) && !left) {
                    if (kind != null && seeds.containsKey(kind) && Farming.leavesRoom(world, over, Farming.crop(kind)) && SeasonalWork.canPlant(world, over, Farming.crop(kind))) {
                        this.offers(best, who, Act.PLANT, over);
                    } else {
                        empty = true;
                    }
                }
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
            if (Box.has(who.bag(), s -> s.is(Items.DIRT))) {
                return outside(Act.FILL, best.get(Act.FILL));
            }
            lacks.add("земля");
        }
        if (best.containsKey(Act.WATER) && !best.containsKey(Act.FILL)) {
            Step water = this.water(who, world, plot, lacks);
            if (water != null) {
                return water;
            }
        }
        if (best.containsKey(Act.LID)) {
            Step lid = this.with(who, world, lacks, "люк, чтобы накрыть воду", LID, () -> wooden(who, "_trapdoor"), 1, new Step(Act.LID, plot.water(), plot.at(0, 1).above(), HAND));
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
        if (best.containsKey(Act.TORCH)) {
            return outside(Act.TORCH, best.get(Act.TORCH));
        }
        farm.lacks = String.join(", ", lacks);
        if (who.life().craft != null) {
            return null;
        }
        if (empty || kinds.size() > new HashSet<>(kinds.values()).size()) {
            Step forage = this.forage(who, world, plot, empty && seeds.isEmpty());
            if (forage != null) {
                return forage;
            }
        }
        fruitIntoSeeds(who, world, seeds);
        if (!empty && lacks.isEmpty() && best.isEmpty()) {
            grows(who, world, plot, seeds);
        }
        return null;
    }

    private void offers(Map<Act, BlockPos> best, BoryaEntity who, Act act, BlockPos at) {
        BlockPos was = best.get(act);
        if (!this.later.containsKey(at) && (was == null || at.distToCenterSqr(who.position()) < was.distToCenterSqr(who.position()))) {
            best.put(act, at);
        }
    }

    /** Where the fence stood before the farm became bigger. */
    private static boolean oldFence(Farm.Plot plot, int x, int z) {
        for (int stage = 1; stage < plot.stage(); stage++) {
            if (new Farm.Plot(plot.water(), plot.gate(), stage).fence(x, z)) {
                return true;
            }
        }
        return false;
    }

    private ItemEntity lying(BoryaEntity who, ServerLevel world, Farm.Plot plot) {
        AABB box = plot.frame().box().inflate(2.0, 1.0, 2.0);
        return world.getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && e.getAge() > 20 && !this.later.containsKey(e.blockPosition())
                && (Farming.seed(e.getItem()) || Treasures.harvest(e.getItem()) || FENCE.or(GATE).or(LID).test(e.getItem()) || e.getItem().is(Items.DIRT)))
            .stream().min((a, b) -> Double.compare(who.distanceToSqr(a), who.distanceToSqr(b))).orElse(null);
    }

    /** A thing for the step: from the bag, from the chests of the home, made by himself, or asked for. */
    private Step with(BoryaEntity who, ServerLevel world, List<String> lacks, String words, Predicate<ItemStack> fits, Supplier<Item> makes, int count, Step then) {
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

    private Step water(BoryaEntity who, ServerLevel world, Farm.Plot plot, List<String> lacks) {
        BlockPos at = plot.water();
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
            if (!world.hasChunk(p.getX() >> 4, p.getZ() >> 4) || plot.covers(p, 0)) {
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
    private static void grows(BoryaEntity who, ServerLevel world, Farm.Plot plot, Map<Item, Integer> seeds) {
        Farm farm = who.life().farm;
        int spare = seeds.values().stream().mapToInt(Integer::intValue).sum();
        if (plot.stage() < Farm.STAGES && Life.day(world) > farm.grownDay && spare >= SEEDS_TO_GROW && FarmSite.uneven(world, plot.grown(), plot, who.home().home()) >= 0) {
            farm.grows(world);
            who.life().day.add("Боря расширил свою ферму", false);
            McFriend.LOGGER.info("Боря: ферма — расширяю, ступень {}", plot.stage() + 1);
        }
    }

    private boolean acts(BoryaEntity who, ServerLevel world, Farm.Plot plot, Step now) {
        BlockPos at = now.at();
        BlockState s = world.getBlockState(at);
        switch (now.act()) {
            case UNFENCE, CLEAR, GRASS, FRUIT -> {
                boolean fits = now.act() == Act.UNFENCE ? s.is(BlockTags.WOODEN_FENCES) || s.is(BlockTags.FENCE_GATES) : now.act() == Act.FRUIT ? wild(world, at) : clears(world, at, s);
                if (fits && !Burrow.diggingOut(who, world, at, this)) {
                    return false;
                }
                world.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.0)).forEach(e -> takes(who, e));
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
                if (s.is(BlockTags.DIRT) && world.getBlockState(at.above()).isAir()) {
                    HouseholdChests.wearTool(who, i -> i.is(ItemTags.SHOVELS));
                    puts(who, world, at, Blocks.DIRT_PATH.defaultBlockState(), SoundEvents.SHOVEL_FLATTEN);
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
                    puts(who, world, at, gate ? post.setValue(FenceGateBlock.FACING, plot.gate()) : Block.updateFromNeighbourShapes(post, world, at), SoundEvents.WOOD_PLACE);
                }
            }
            case TORCH -> {
                if (s.isAir() && spends(who, i -> i.is(Items.TORCH)) != null) {
                    puts(who, world, at, Blocks.TORCH.defaultBlockState(), SoundEvents.WOOD_PLACE);
                }
            }
            case TILL -> {
                if (s.is(BlockTags.DIRT) && Box.has(who.bag(), Farming.THIS_HOE)) {
                    HouseholdChests.wearTool(who, Farming.THIS_HOE);
                    puts(who, world, at, Blocks.FARMLAND.defaultBlockState(), SoundEvents.HOE_TILL);
                }
            }
            case PLANT -> plants(who, world, plot, at);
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
