package net.donila.friend.tape;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Rights;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.item.ModItems;
import net.donila.friend.life.Farm;
import net.donila.friend.move.Breaking;
import net.donila.friend.okno.TaskLine;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.donila.friend.task.BuildsPlan;
import net.donila.friend.task.ClearsArea;
import net.donila.friend.task.HomeChests;
import net.donila.friend.task.Task;
import net.donila.friend.task.WoodenThings;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The server side of the tape: takes the order to clear or fill an area and tells how it goes. */
public final class TapeServer {
    public static final String START = "start";
    public static final String PAUSE = "pause";
    public static final String RESUME = "resume";
    public static final String CANCEL = "cancel";
    public static final String SWAP = "swap";
    public static final String SAMPLE = "sample";
    private static final int KINDS = 6;
    private static final int OFTEN = 10;
    static final double NEAR = 96.0;
    private static final Map<UUID, CompoundTag> SENT = new HashMap<>();

    private TapeServer() {
    }

    public static void register() {
        Platform.get().network().c2s(TapeOrder.TYPE, TapeOrder.CODEC);
        Platform.get().network().s2c(TapeState.TYPE, TapeState.CODEC);
        Platform.get().network().onServer(TapeOrder.TYPE, (packet, context) -> context.server().execute(() -> ordered(context.player(), packet.data())));
        Platform.get().events().serverTickEnd(TapeServer::tick);
        Platform.get().events().playerJoin((player, server) -> SENT.remove(player.getUUID()));
        Platform.get().events().playerDisconnect((player, server) -> SENT.remove(player.getUUID()));
        Platform.get().events().serverStopping(server -> SENT.clear());
    }

    private static boolean holds(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.TAPE) || player.getOffhandItem().is(ModItems.TAPE);
    }

    private static void ordered(ServerPlayer player, CompoundTag t) {
        if (player == null || t == null || player.isSpectator() || !holds(player)) {
            return;
        }
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null) {
            return;
        }
        String action = t.getStringOr("action", "");
        List<Area.Part> parts = Area.load(t.getIntArray("parts").orElse(new int[0]));
        if (action.equals(START)) {
            start(player, borya, parts, t.getStringOr("fill", ""));
        } else if (action.equals(SWAP) && Area.wrong(parts).isEmpty()) {
            Item with = BuiltInRegistries.ITEM.getValue(Identifier.parse(t.getStringOr("fill", "air")));
            say(player, borya, swap(player, borya, parts, null, with));
        } else if (action.equals(SAMPLE) && Area.wrong(parts).isEmpty()) {
            say(player, borya, sample(player, borya, House.cells((ServerLevel)borya.level(), Blueprint.bounds(corners(parts)), p -> true)));
        } else if (!FarmOrders.ordered(player, borya, action, parts)) {
            change(player, borya, action);
        }
        send(player);
    }

    private static void say(ServerPlayer player, BoryaEntity borya, String words) {
        BoryaChat.report(player, borya, words, "Рулетка: " + words);
    }

    private static List<BlockPos> corners(List<Area.Part> parts) {
        return parts.stream().flatMap(part -> java.util.stream.Stream.of(new BlockPos(part.x1(), part.y1(), part.z1()), new BlockPos(part.x2(), part.y2(), part.z2()))).toList();
    }

    /** Another block instead of what stands there. @param from only this one, {@code null} for any; @return what he says */
    public static String swap(ServerPlayer player, BoryaEntity borya, List<Area.Part> parts, Block from, Item with) {
        if (!Clearing.fits(new ItemStack(with)) || !(with instanceof BlockItem block)) {
            return "Из этого не построишь.";
        }
        ServerLevel world = (ServerLevel)borya.level();
        Area area = new Area(parts);
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int y = area.bottom(); y <= area.top(); y++) {
            for (BlockPos p : area.layer(y)) {
                BlockState now = world.getBlockState(p);
                if (!now.is(block.getBlock()) && (from == null ? !now.getCollisionShape(world, p).isEmpty() : now.is(from)) && ClearsArea.digs(world, p)) {
                    cells.put(p, block.getBlock().defaultBlockState());
                }
            }
        }
        return cells.isEmpty() ? "А тут и менять нечего." : cells.size() > Blueprint.MOST ? "Слишком много. Давай по частям."
            : plan(player, borya, new Blueprint(player.getUUID(), world.dimension().identifier().toString(), "меняет блоки", cells));
    }

    /** Remembers a building to make another one like it. */
    public static String sample(ServerPlayer player, BoryaEntity borya, Map<BlockPos, BlockState> cells) {
        if (cells == null || cells.values().stream().allMatch(BlockState::isAir)) {
            return "Не пойму, где тут постройка.";
        }
        borya.life().sample = new Blueprint(player.getUUID(), borya.level().dimension().identifier().toString(), "образец", cells);
        // The side the player looks at is the front.
        borya.life().front = player.getDirection().getOpposite();
        return "Запомнил этот домик. Посмотри, где ставить, и скажи: построй такой же.";
    }

    /** Takes the drawing now, or after the works he has already. @return what he says */
    public static String plan(ServerPlayer player, BoryaEntity borya, Blueprint plan) {
        ServerLevel world = (ServerLevel)borya.level();
        plan.total = (int)plan.cells.entrySet().stream().filter(e -> !Blueprint.same(world.getBlockState(e.getKey()), e.getValue())).count();
        if (plan.total == 0) {
            return "А тут уже всё так и есть.";
        }
        if (borya.clearing() != null || borya.life().plan != null || !borya.life().queue.isEmpty()) {
            return borya.life().waits(plan.save()) ? "Запомнил, сделаю после того, что уже начал." : "Столько дел сразу не упомню. Давай сначала эти.";
        }
        borya.life().plan = plan;
        borya.flip(Wheel.FOLLOWS, false);
        borya.waitsTo(0L);
        return "Ладно, сделаю, как буду свободен.";
    }

    /** What is missing for the drawing, in words, or an empty string. */
    public static String lacks(BoryaEntity borya, Blueprint plan) {
        Map<String, Integer> stock = Stock.all(borya, null, false);
        Map<String, Integer> need = new LinkedHashMap<>();
        plan.needs(borya.level()::getBlockState).forEach((item, n) -> {
            int more = n - stock.getOrDefault(Recipes.id(item), 0);
            if (more > 0 && need.size() < KINDS) {
                need.put(Recipes.id(item), more);
            }
        });
        return CraftOrder.words(need);
    }

    /** @param have blocks for the building that he has with him or in a chest beside the area */
    public record Estimate(int total, int kept, int have) {
    }

    public static Estimate estimate(BoryaEntity borya, List<Area.Part> parts, Item fill) {
        ServerLevel world = (ServerLevel)borya.level();
        Area area = new Area(parts);
        int total = 0;
        int kept = 0;
        for (int y = area.bottom(); y <= area.top(); y++) {
            for (BlockPos p : area.layer(y)) {
                if (fill != null) {
                    total += ClearsArea.fills(world, p) ? 1 : 0;
                } else if (ClearsArea.digs(world, p)) {
                    total++;
                } else if (world.isLoaded(p)) {
                    BlockState state = world.getBlockState(p);
                    if (Breaking.breakable(world, p, state) && state.getFluidState().isEmpty()) {
                        kept++;
                    }
                }
            }
        }
        int have = 0;
        if (fill != null) {
            BlockPos chest = ClearsArea.chestNear(borya, world, area, box -> Box.has(box, s -> s.is(fill)));
            have = ClearsArea.blocks(borya, fill) + (chest == null ? 0 : Box.count(Box.at(world, chest), s -> s.is(fill)));
        }
        return new Estimate(total, kept, have);
    }

    /** @return {@code true} when he has taken the area */
    public static boolean start(ServerPlayer player, BoryaEntity borya, List<Area.Part> parts, String block) {
        Identifier id = block.isEmpty() ? null : Identifier.tryParse(block);
        Item fill = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
        if (!block.isEmpty() && (fill == null || !Clearing.fits(new ItemStack(fill)))) {
            return false;
        }
        if (!Area.wrong(parts).isEmpty() || !(borya.level() instanceof ServerLevel world)) {
            return false;
        }
        Area area = new Area(parts);
        if (area.distance(player.getX(), player.getY(), player.getZ()) > NEAR) {
            BoryaChat.report(player, borya, "Это далеко. Подойди к участку поближе.", "Участок слишком далеко от игрока");
            return false;
        }
        Clearing work = new Clearing(player.getUUID(), world.dimension().identifier().toString(), area);
        work.fill = fill;
        Estimate estimate = estimate(borya, parts, fill);
        work.total = estimate.total();
        work.kept = estimate.kept();
        if (work.total == 0) {
            if (fill != null) {
                BoryaChat.report(player, borya, "А тут уже всё занято, строить негде.", "На участке нет свободного места для блоков");
            } else {
                BoryaChat.report(player, borya, "А тут и копать нечего.", "На участке нет блоков, которые можно убрать");
            }
            return false;
        }
        if (borya.clearing() != null || borya.life().plan != null || !borya.life().queue.isEmpty()) {
            boolean waits = borya.life().waits(work.save());
            BoryaChat.report(player, borya, waits ? "Запомнил, сделаю после того, что уже начал." : "Столько дел сразу не упомню. Давай сначала эти.",
                waits ? "Новый участок в очереди, перед ним работ: " + borya.life().queue.size() : "Боря не взял участок: в очереди уже много работ");
            return waits;
        }
        borya.clearing(work);
        borya.flip(Wheel.FOLLOWS, false);
        borya.waitsTo(0L);
        if (fill != null) {
            BoryaChat.report(player, borya, "Ладно, застрою, как буду свободен.", "Боря взялся застроить участок, блоков: " + work.total);
        } else {
            BoryaChat.report(player, borya, "Ого, сколько тут. Ладно, раскопаю, как буду свободен.", "Боря взялся расчистить участок, блоков: " + work.total);
        }
        return true;
    }

    /** The host of the world may stop the work of a guest too. */
    private static boolean yours(ServerPlayer player, UUID whose) {
        return whose.equals(player.getUUID()) || Rights.host(player);
    }

    /** @return {@code false} when there is no such work of this player */
    public static boolean change(ServerPlayer player, BoryaEntity borya, String action) {
        Clearing work = borya.clearing();
        Blueprint plan = borya.life().plan;
        if (work == null && plan != null && yours(player, plan.whose)) {
            plan.paused = action.equals(PAUSE);
            if (action.equals(CANCEL)) {
                borya.life().finished(plan);
                borya.life().plan = null;
            } else if (action.equals(RESUME)) {
                borya.flip(Wheel.FOLLOWS, false);
                borya.waitsTo(0L);
            }
            return action.equals(PAUSE) || action.equals(RESUME) || action.equals(CANCEL);
        }
        if (work == null || !yours(player, work.whose)) {
            return false;
        }
        switch (action) {
            case PAUSE -> work.paused = true;
            case RESUME -> {
                work.paused = false;
                borya.flip(Wheel.FOLLOWS, false);
                borya.waitsTo(0L);
            }
            case CANCEL -> {
                borya.life().finished(work);
                if (work.laid.isEmpty() || work.tidy) {
                    borya.clearing(null);
                } else {
                    // His temporary stairs must not stay behind.
                    work.tidy = true;
                    work.paused = false;
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** What he is busy with, in Russian for the translation. */
    public static String status(BoryaEntity borya, Clearing work) {
        Task task = borya.tasks().current();
        if (task instanceof ClearsArea) {
            return work.tidy ? "Убирает лесенку" : work.fill != null ? "Строит" : "Копает";
        }
        return work.paused || task == null || task.rank() <= 0 ? work.waits.isEmpty() ? "Скоро начнёт" : work.waits : TaskLine.from(borya).lines();
    }

    public static String status(BoryaEntity borya, Blueprint plan) {
        Task task = borya.tasks().current();
        return task instanceof BuildsPlan ? "Строит" : plan.waits.isEmpty() ? "Скоро начнёт" : plan.waits;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % OFTEN == 0) {
            server.getPlayerList().getPlayers().stream().filter(TapeServer::holds).forEach(TapeServer::send);
        }
    }

    private static void send(ServerPlayer player) {
        CompoundTag t = new CompoundTag();
        BoryaEntity borya = Wheel.nearest2(player);
        t.putBoolean("borya", borya != null);
        Clearing work = borya == null ? null : borya.clearing();
        if (work != null) {
            t.putIntArray("parts", work.area.save());
            t.putBoolean("yours", yours(player, work.whose));
            t.putInt("total", work.total);
            t.putInt("dug", work.dug);
            t.putInt("kept", work.kept);
            t.putInt("left", work.left.size());
            t.putInt("minutes", work.dug < 20 ? 0 : (int)Math.ceil((double)work.spent / work.dug * Math.max(0, work.total - work.dug) / 1200.0));
            t.putBoolean("paused", work.paused);
            t.putString("status", status(borya, work));
            Item fill = work.fill;
            if (fill != null) {
                t.put("fill", Mc.save(new ItemStack(fill), player.registryAccess()));
                t.putInt("have", ClearsArea.blocks(borya, fill));
                t.putBoolean("tidy", work.tidy);
            }
            t.putBoolean("chest", ClearsArea.chestNear(borya, (ServerLevel)borya.level(), work.area, fill == null ? ClearsArea::roomIn : box -> Box.has(box, s -> s.is(fill))) != null);
        }
        Blueprint plan = borya == null || work != null ? null : borya.life().plan;
        if (plan != null) {
            t.putIntArray("parts", new Area(List.of(plan.bounds())).save());
            t.putBoolean("yours", yours(player, plan.whose));
            t.putInt("total", plan.total);
            t.putInt("dug", plan.done);
            t.putInt("left", plan.left.size());
            t.putInt("minutes", plan.done < 20 ? 0 : (int)Math.ceil((double)plan.spent / plan.done * Math.max(0, plan.total - plan.done) / 1200.0));
            t.putBoolean("paused", plan.paused);
            t.putString("status", status(borya, plan));
        }
        if (borya != null) {
            t.putInt("queue", borya.life().queue.size());
            t.putBoolean("home", HomeChests.reaches(borya));
            t.putBoolean("able", Farm.able());
            CompoundTag farm = FarmOrders.state(player, borya);
            if (farm != null) {
                t.put("farm", farm);
            }
            ListTag tools = new ListTag();
            for (WoodenThings.Thing thing : List.of(WoodenThings.Thing.PICKAXE, WoodenThings.Thing.SHOVEL, WoodenThings.Thing.AXE)) {
                CompoundTag one = new CompoundTag();
                WoodenThings.my(borya, thing).stream().findFirst().ifPresent(s -> one.put("item", Mc.save(s.copyWithCount(1), player.registryAccess())));
                tools.add(one);
            }
            t.put("tools", tools);
        }
        if (!t.equals(SENT.put(player.getUUID(), t))) {
            Platform.get().sendToPlayer(player, new TapeState(t));
        }
    }
}
