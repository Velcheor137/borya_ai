package net.donila.friend.task;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Things;
import net.donila.friend.home.OwnChests;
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

/** Takes his finds to his own chest, looks whether everything is there, and thinks of a chest when he has none. */
public final class Treasures implements Task {
    private static final Set<Item> LOVED = Set.of(
        Items.EMERALD, Items.AMETHYST_SHARD, Items.NAUTILUS_SHELL, Items.HEART_OF_THE_SEA, Items.ECHO_SHARD, Items.GOAT_HORN, Items.NAME_TAG, Items.ENCHANTED_BOOK,
        Items.TOTEM_OF_UNDYING, Items.ELYTRA, Items.RABBIT_FOOT, Items.PRISMARINE_CRYSTALS, Items.GLOW_BERRIES, Items.PHANTOM_MEMBRANE, Items.TURTLE_SCUTE, Items.ARMADILLO_SCUTE
    );
    private static final int LOOK_EVERY = 200;
    private static final int KINDS_FOR_CHEST = 3;
    private static final double NEAR = 32.0;
    private final ToTheChest walk = new ToTheChest();
    private OwnChests.One aim;
    private boolean ended;
    private long lookIn;
    private boolean may;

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
        return 1;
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
        for (OwnChests.One one : own.all()) {
            if (!world.isLoaded(one.where())) {
                continue;
            }
            BlockState state = world.getBlockState(one.where());
            if (!(state.getBlock() instanceof ChestBlock) && !(state.getBlock() instanceof BarrelBlock)) {
                own.remove(one.where());
                this.robbed(who, world, one);
            } else if (one.where().distSqr(who.blockPosition()) <= NEAR * NEAR && (this.aim == null || room(world, one.where()) && !room(world, this.aim.where()))) {
                this.aim = one;
            }
        }
        if (who.life().stash != null) {
            return this.aim != null;
        }
        if (who.resting()) {
            return false;
        }
        long day = world.getDayTime() / 24000L;
        if (this.aim != null) {
            return day != who.life().treasureDay && Box.has(who.bag(), Treasures::loved);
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
            who.life().stash = null;
            who.life().treasureDay = world.getDayTime() / 24000L;
            this.ended = true;
        }
    }

    private void trades(BoryaEntity who, ServerLevel world, Container box) {
        OwnChests own = OwnChests.of(world);
        ServerPlayer you = world.getNearestPlayer(who, 24.0) instanceof ServerPlayer near ? near : null;
        boolean first = this.aim.content().isEmpty() && this.aim.finds().isEmpty();
        OwnChests.Change change = own.look(this.aim, names(box));
        if (you != null && !first && !change.gone().isEmpty()) {
            BoryaChat.report(you, who, "А где " + words(change.gone()) + "? Тут кто-то лазил.", "Из личного сундука Бори пропало: " + words(change.gone()));
        } else if (you != null && !first && !change.come().isEmpty()) {
            BoryaChat.report(you, who, "Ой, " + words(change.come()) + "! Это мне подарок?", "В личный сундук Бори подложили: " + words(change.come()));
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
        long day = world.getDayTime() / 24000L;
        put.keySet().forEach(what -> own.remember(this.aim, what, day, who.life().foundAt(what, Where.word(world, who.blockPosition()))));
        own.left(this.aim, names(box));
        McFriend.LOGGER.info("Боря: личный сундук {} — положил {}", this.aim.where().toShortString(), put.size());
        if (you != null && !put.isEmpty()) {
            BoryaChat.report(you, who, who.life().stash == null ? "" : "Спрятал: " + words(put) + ".", "Боря положил в свой сундук: " + words(put));
        } else if (you != null && who.life().stash != null) {
            BoryaChat.report(you, who, "А прятать-то и нечего.", "В личный сундук ничего не положено");
        }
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
