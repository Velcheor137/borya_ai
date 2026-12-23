package net.donila.friend.tape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.item.ModItems;
import net.donila.friend.move.Breaking;
import net.donila.friend.okno.TaskLine;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.donila.friend.task.ClearsArea;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** The server side of the tape: takes the order to clear or fill an area and tells how it goes. */
public final class TapeServer {
    public static final String START = "start";
    public static final String PAUSE = "pause";
    public static final String RESUME = "resume";
    public static final String CANCEL = "cancel";
    private static final int OFTEN = 10;
    private static final double NEAR = 96.0;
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
        if (action.equals(START)) {
            start(player, borya, Area.load(t.getIntArray("parts").orElse(new int[0])), t.getStringOr("fill", ""));
        } else {
            change(player, borya, action);
        }
        send(player);
    }

    private static void start(ServerPlayer player, BoryaEntity borya, List<Area.Part> parts, String block) {
        Identifier id = block.isEmpty() ? null : Identifier.tryParse(block);
        Item fill = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
        if (!block.isEmpty() && (fill == null || !Clearing.fits(new ItemStack(fill)))) {
            return;
        }
        if (!Area.wrong(parts).isEmpty() || !(borya.level() instanceof ServerLevel world)) {
            return;
        }
        if (borya.clearing() != null) {
            BoryaChat.report(player, borya, "У меня уже есть участок. Сначала с ним разберусь.", "Боря не взял новый участок: прежний не закончен");
            return;
        }
        Area area = new Area(parts);
        if (area.distance(player.getX(), player.getY(), player.getZ()) > NEAR) {
            BoryaChat.report(player, borya, "Это далеко. Подойди к участку поближе.", "Участок слишком далеко от игрока");
            return;
        }
        Clearing work = new Clearing(player.getUUID(), world.dimension().identifier().toString(), area);
        work.fill = fill;
        for (int y = area.bottom(); y <= area.top(); y++) {
            for (BlockPos p : area.layer(y)) {
                if (fill != null) {
                    work.total += ClearsArea.fills(world, p) ? 1 : 0;
                } else if (ClearsArea.digs(world, p)) {
                    work.total++;
                } else if (world.isLoaded(p)) {
                    BlockState state = world.getBlockState(p);
                    if (Breaking.breakable(world, p, state) && state.getFluidState().isEmpty()) {
                        work.kept++;
                    }
                }
            }
        }
        if (work.total == 0) {
            if (fill != null) {
                BoryaChat.report(player, borya, "А тут уже всё занято, строить негде.", "На участке нет свободного места для блоков");
            } else {
                BoryaChat.report(player, borya, "А тут и копать нечего.", "На участке нет блоков, которые можно убрать");
            }
            return;
        }
        borya.clearing(work);
        borya.flip(Wheel.FOLLOWS, false);
        borya.waitsTo(0L);
        if (fill != null) {
            BoryaChat.report(player, borya, "Ладно, застрою, как буду свободен.", "Боря взялся застроить участок, блоков: " + work.total);
        } else {
            BoryaChat.report(player, borya, "Ого, сколько тут. Ладно, раскопаю, как буду свободен.", "Боря взялся расчистить участок, блоков: " + work.total);
        }
    }

    /** @return {@code false} when there is no such work of this player */
    public static boolean change(ServerPlayer player, BoryaEntity borya, String action) {
        Clearing work = borya.clearing();
        if (work == null || !work.whose.equals(player.getUUID())) {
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
            t.putBoolean("yours", work.whose.equals(player.getUUID()));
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
        if (borya != null) {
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
