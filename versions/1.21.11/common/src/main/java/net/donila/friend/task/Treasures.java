package net.donila.friend.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Stock;
import net.donila.friend.diary.Where;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.BoryaSack;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Things;
import net.donila.friend.home.OwnChests;
import net.donila.friend.module.emotecraft.BoryaGesture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lives with his own chest: looks what has been put in and takes what he needs, brings his finds and the spare harvest, notices when
 * something is gone, and thinks of a chest when he has none.
 */
public final class Treasures implements Task {
    /** As much as he keeps of the harvest: less would send him to the chest after every few beds. */
    private static final int SEEDS = 32;
    private static final Set<Item> LOVED = Set.of(
        Items.EMERALD, Items.AMETHYST_SHARD, Items.NAUTILUS_SHELL, Items.HEART_OF_THE_SEA, Items.ECHO_SHARD, Items.GOAT_HORN, Items.NAME_TAG, Items.ENCHANTED_BOOK,
        Items.TOTEM_OF_UNDYING, Items.ELYTRA, Items.RABBIT_FOOT, Items.PRISMARINE_CRYSTALS, Items.GLOW_BERRIES, Items.PHANTOM_MEMBRANE, Items.TURTLE_SCUTE, Items.ARMADILLO_SCUTE
    );
    static final int RANK = 1;
    private static final int LOOK_EVERY = 200;
    private static final int KINDS_FOR_CHEST = 3;
    private static final double NEAR = 48.0;
    /** After a visit that has changed nothing: a full bag, no way. */
    private static final int REST = 2400;
    /** So much harvest and fish he carries around before he takes it to a chest. */
    static final int SPARE = 32;
    private static final List<Item> TOOLS = List.of(Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE, Items.IRON_SWORD);

    /** He goes for it when he has less than {@code low}, and takes up to {@code full}. */
    private record Want(Predicate<ItemStack> what, int low, int full) {
    }

    private final ToTheChest walk = new ToTheChest();
    private OwnChests.One aim;
    private boolean ended;
    private long lookIn;
    private boolean may;
    private long restTo;

    /** His little treasures: not food, tools or materials he works with. */
    public static boolean loved(ItemStack stack) {
        return !stack.isEmpty() && (LOVED.contains(stack.getItem()) || stack.has(DataComponents.JUKEBOX_PLAYABLE) || stack.is(ItemTags.DECORATED_POT_SHERDS)
            || Flowers.kind(stack) != null);
    }

    public static Map<String, Integer> names(Container box) {
        Map<String, Integer> all = new LinkedHashMap<>();
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            if (!box.getItem(slot).isEmpty()) {
                all.merge(box.getItem(slot).getHoverName().getString(), box.getItem(slot).getCount(), Integer::sum);
            }
        }
        return all;
    }

    static String words(Map<String, Integer> things) {
        return things.entrySet().stream().limit(4).map(e -> e.getKey() + (e.getValue() > 1 ? " ×" + e.getValue() : "")).collect(Collectors.joining(", "));
    }

    @Override
    public String name() {
        return "возится со своим сундуком";
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "прячет свои находки";
    }

    @Override
    public boolean ownWork(BoryaEntity who) {
        return who.life().stash == null;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        long time = who.level().getGameTime();
        if (time < this.lookIn && time > this.lookIn - LOOK_EVERY && who.life().stash == null) {
            return this.may;
        }
        this.lookIn = time + LOOK_EVERY;
        this.may = who.level() instanceof ServerLevel world && !who.isSleeping() && !who.inFaint() && !who.ordered() && this.chooses(who, world, time);
        return this.may;
    }

    private boolean chooses(BoryaEntity who, ServerLevel world, long time) {
        OwnChests own = OwnChests.of(world);
        this.aim = null;
        List<OwnChests.One> near = new ArrayList<>();
        for (OwnChests.One one : own.all()) {
            if (!world.isLoaded(one.where())) {
                continue;
            }
            BlockState state = world.getBlockState(one.where());
            if (!(state.getBlock() instanceof ChestBlock) && !(state.getBlock() instanceof BarrelBlock)) {
                own.remove(one.where());
                this.robbed(who, world, one);
            } else if (one.where().distSqr(who.blockPosition()) <= NEAR * NEAR) {
                near.add(one);
            }
        }
        if (who.life().stash != null) {
            this.aim = near.stream().filter(one -> room(world, one.where())).findFirst().orElse(near.isEmpty() ? null : near.get(0));
            return this.aim != null;
        }
        if (who.resting()) {
            return false;
        }
        long day = world.getDayTime() / 24000L;
        if (!near.isEmpty()) {
            boolean brings = day != who.life().treasureDay && Box.has(who.bag(), Treasures::loved) || spare(who) >= SPARE;
            if (time >= this.restTo || who.life().looksIntoChest) {
                this.aim = near.stream().filter(one -> who.life().looksIntoChest || this.calls(who, world, one)).findFirst()
                    .orElse(brings ? near.stream().filter(one -> room(world, one.where())).findFirst().orElse(null) : null);
            }
            return this.aim != null;
        }
        long kinds = count(who);
        if (kinds >= KINDS_FOR_CHEST && own.all().isEmpty() && who.home().home() != null && who.byHome() && who.life().craft == null && who.life().offers(day, "сундук", 3)
            && world.getNearestPlayer(who, 16.0) instanceof ServerPlayer you) {
            BoryaChat.offer(you, who, "У меня уже столько находок! Можно я поставлю дома свой сундук?", () -> {
                who.life().craft = new CraftOrder(you.getUUID(), "chest", 1, CraftOrder.To.OWN);
                return "Ура! Сейчас сделаю.";
            });
        }
        return false;
    }

    /** Somebody has put something in or taken it out, or there is what he needs just now. */
    private boolean calls(BoryaEntity who, ServerLevel world, OwnChests.One one) {
        Container box = Box.inside(world, one.where());
        return box != null && (!names(box).equals(one.content()) || wants(who, box).stream().anyMatch(want -> count(who, want.what()) < want.low() && Box.has(box, want.what())));
    }

    private static int count(BoryaEntity who, Predicate<ItemStack> what) {
        return Box.count(who.bag(), what) + (what.test(who.getMainHandItem()) ? who.getMainHandItem().getCount() : 0);
    }

    /** What he is glad to have from his chest: food, blocks, light, better tools, a rod, and things for his farm. */
    private static List<Want> wants(BoryaEntity who, Container box) {
        List<Want> all = new ArrayList<>(List.of(
            new Want(Eat::maySelf, 4, 16),
            new Want(s -> BoryaSack.brick(s) >= 2, 16, 64),
            new Want(s -> s.is(Items.TORCH), 4, 16),
            new Want(s -> s.is(Items.FISHING_ROD), 1, 1)
        ));
        if (count(who, s -> s.is(Items.BOW)) > 0) {
            all.add(new Want(s -> s.is(ItemTags.ARROWS), 8, 64));
        }
        for (Item tool : TOOLS) {
            int kind = BoryaSack.own2(new ItemStack(tool));
            int best = value(who.getMainHandItem(), kind);
            for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
                best = Math.max(best, value(who.bag().getItem(slot), kind));
            }
            int has = best;
            all.add(new Want(s -> value(s, kind) > has, 1, 1));
        }
        if (who.life().farm.exists()) {
            all.add(new Want(s -> s.is(Items.BUCKET) || s.is(Items.WATER_BUCKET), 1, 1));
            all.add(new Want(s -> s.is(ItemTags.LOGS), 4, 16));
            for (int slot = 0; slot < box.getContainerSize(); slot++) {
                Item seed = box.getItem(slot).getItem();
                if (Farming.seed(box.getItem(slot))) {
                    all.add(new Want(s -> s.is(seed), 1, SEEDS));
                }
            }
        }
        return all;
    }

    /** How good a tool of this kind is, zero for anything else and for what he cannot use yet. */
    private static int value(ItemStack stack, int kind) {
        if (stack.isEmpty() || BoryaSack.own2(stack) != kind || !BoryaSack.alongStrength(stack)) {
            return 0;
        }
        return stack.is(ItemTags.SWORDS) ? Gear.tierSword(stack) : 1 + (int)(10.0F * stack.getDestroySpeed(sample(stack)));
    }

    private static BlockState sample(ItemStack tool) {
        return (tool.is(ItemTags.PICKAXES) ? Blocks.STONE : tool.is(ItemTags.AXES) ? Blocks.OAK_LOG : tool.is(ItemTags.HOES) ? Blocks.HAY_BLOCK : Blocks.DIRT).defaultBlockState();
    }

    /** What has grown on the farm and what he has caught. */
    static boolean harvest(ItemStack stack) {
        return keeps(stack) >= 0;
    }

    /** How much of the harvest he keeps with him, -1 when it is something else. */
    static int keeps(ItemStack stack) {
        if (Farming.seed(stack)) {
            return 32;
        } else if (stack.is(ItemTags.FISHES) || stack.is(Items.MELON_SLICE)) {
            return 24;
        } else {
            return stack.is(Items.WHEAT) || stack.is(Items.BEETROOT) ? 8 : stack.is(Items.PUMPKIN) || stack.is(Items.MELON) ? 4 : -1;
        }
    }

    private static Map<Item, Integer> harvest(BoryaEntity who) {
        Map<Item, Integer> all = new LinkedHashMap<>();
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack one = who.bag().getItem(slot);
            if (harvest(one)) {
                all.merge(one.getItem(), one.getCount(), Integer::sum);
            }
        }
        return all;
    }

    static int spare(BoryaEntity who) {
        if (who.life().trade != null && who.life().trade.sells) {
            return 0;
        }
        return harvest(who).entrySet().stream().mapToInt(e -> Math.max(0, e.getValue() - keeps(new ItemStack(e.getKey())))).sum();
    }

    static void putsSpare(BoryaEntity who, Container box) {
        harvest(who).forEach((item, n) -> Box.move(who.bag(), box, s -> s.is(item), n - keeps(new ItemStack(item))));
    }

    private static long count(BoryaEntity who) {
        Set<Item> kinds = new HashSet<>();
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            if (loved(who.bag().getItem(slot))) {
                kinds.add(who.bag().getItem(slot).getItem());
            }
        }
        return kinds.size();
    }

    private static boolean room(ServerLevel world, BlockPos p) {
        Container box = Box.inside(world, p);
        return box != null && ClearsArea.roomIn(box);
    }

    /** The chest is gone: he picks up what has fallen out and does not consider the place his own any more. */
    private void robbed(BoryaEntity who, ServerLevel world, OwnChests.One one) {
        if (world.getNearestPlayer(who, 48.0) instanceof ServerPlayer you) {
            BoryaChat.report(you, who, "Мой сундук! Кто его сломал?", "Личный сундук Бори сломан");
            Errands.gather(you, who, Things.ALL, 0, one.where(), 6, true);
        }
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.walk.began2(who, this.aim.where());
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || this.aim == null || who.isSleeping();
    }

    @Override
    public void end(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world) {
            this.walk.closes2(world);
        }
        this.walk.stop(who);
        this.may = false;
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        ToTheChest.Result result = this.walk.tick(world, who, box -> this.trades(who, world, box));
        if (result != ToTheChest.Result.GO) {
            if (result == ToTheChest.Result.NOT_STEPPED_TO && who.life().stash != null) {
                who.refusals().add("спрятать_в_свой_сундук", "до своего сундука не дойти", world.getGameTime());
            }
            if (result == ToTheChest.Result.NOT_STEPPED_TO) {
                this.restTo = world.getGameTime() + REST;
            }
            who.life().stash = null;
            who.life().looksIntoChest = false;
            who.life().treasureDay = world.getDayTime() / 24000L;
            this.ended = true;
        }
    }

    private void trades(BoryaEntity who, ServerLevel world, Container box) {
        OwnChests own = OwnChests.of(world);
        ServerPlayer you = world.getNearestPlayer(who, 24.0) instanceof ServerPlayer near ? near : null;
        OwnChests.Change change = own.look(this.aim, names(box));
        if (you != null && !change.gone().isEmpty()) {
            BoryaChat.report(you, who, "А где " + words(change.gone()) + "? Тут кто-то лазил.", "Из личного сундука Бори пропало: " + words(change.gone()));
        }
        Predicate<ItemStack> which = who.life().stash == null ? Treasures::loved : Errands.mayGive(who.life().stash);
        Map<String, Integer> before = new HashMap<>(names(who.bag()));
        Box.move(who.bag(), box, which, Integer.MAX_VALUE);
        Map<String, Integer> after = names(who.bag());
        Map<String, Integer> put = new LinkedHashMap<>();
        before.forEach((what, n) -> {
            if (after.getOrDefault(what, 0) < n) {
                put.put(what, n - after.getOrDefault(what, 0));
            }
        });
        Map<String, Integer> took = new LinkedHashMap<>();
        Set<String> sown = new HashSet<>();
        if (who.life().stash == null) {
            putsSpare(who, box);
            took.putAll(this.takes(who, box));
            for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
                if (Farming.seed(who.bag().getItem(slot))) {
                    sown.add(who.bag().getItem(slot).getHoverName().getString());
                }
            }
        }
        long day = world.getDayTime() / 24000L;
        put.keySet().forEach(what -> own.remember(this.aim, what, day, who.life().foundAt(what, Where.word(world, who.blockPosition()))));
        own.left(this.aim, names(box));
        McFriend.LOGGER.info("Боря: личный сундук {} — положил {}, взял {}, прибавилось {}", this.aim.where().toShortString(), put.size(), took.size(), change.come().size());
        if (put.isEmpty() && took.isEmpty() && change.come().isEmpty()) {
            this.restTo = world.getGameTime() + REST;
        }
        if (you != null && !change.come().isEmpty()) {
            who.startGesture(BoryaGesture.NOD);
            BoryaChat.tells(you, who, "Боря заглянул в свой личный сундук, а туда подложили: " + words(change.come())
                    + (took.isEmpty() ? ". Пусть пока полежит там." : ". Себе он взял: " + words(took) + ".") + " Поблагодари игрока.",
                "Ой, " + words(change.come()) + "! Это мне? Спасибо!" + (took.isEmpty() ? "" : " Возьму с собой: " + words(took) + "."), () -> true);
            return;
        }
        if (you != null && !took.isEmpty()) {
            // Seeds for the beds are his daily work, he does not talk about them each time.
            boolean seeds = took.keySet().stream().allMatch(what -> sown.contains(what));
            BoryaChat.report(you, who, seeds ? "" : "Взял из своего сундука: " + words(took) + ".", "Боря взял из своего сундука: " + words(took));
        }
        if (you != null && !put.isEmpty()) {
            BoryaChat.report(you, who, who.life().stash == null ? "" : "Спрятал: " + words(put) + ".", "Боря положил в свой сундук: " + words(put));
        } else if (you != null && who.life().stash != null) {
            BoryaChat.report(you, who, "А прятать-то и нечего.", "В личный сундук ничего не положено");
        }
    }

    private Map<String, Integer> takes(BoryaEntity who, Container box) {
        Map<String, Integer> before = names(box);
        for (Want want : wants(who, box)) {
            Box.move(box, who.bag(), want.what().and(s -> !loved(s)), want.full() - count(who, want.what()));
        }
        Map<String, Integer> after = names(box);
        Map<String, Integer> took = new LinkedHashMap<>();
        before.forEach((what, n) -> {
            if (after.getOrDefault(what, 0) < n) {
                took.put(what, n - after.getOrDefault(what, 0));
            }
        });
        return took;
    }

    /** One chest out of the bag, put up like a player does it. */
    static boolean putUp(BoryaEntity who, ServerLevel world, BlockPos where) {
        if (!WoodenThings.maySetDown(world, who, where) || !Stock.spend(who, Map.of("chest", 1))) {
            return false;
        }
        Direction toward = Direction.getApproximateNearest(who.getX() - (where.getX() + 0.5), 0.0, who.getZ() - (where.getZ() + 0.5));
        BlockState state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, toward.getAxis().isHorizontal() ? toward : Direction.NORTH);
        world.setBlock(where, state, 3);
        world.playSound(null, where, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        who.swing(InteractionHand.MAIN_HAND);
        return true;
    }
}