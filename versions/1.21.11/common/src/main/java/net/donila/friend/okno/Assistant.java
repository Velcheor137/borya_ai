package net.donila.friend.okno;

import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.chat.Reply;
import net.donila.friend.chat.Rights;
import net.donila.friend.diagnostics.Report;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errand;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Moment;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.donila.friend.skills.BoryaSkills;
import net.donila.friend.task.OtherWorld;
import net.donila.friend.task.Task;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The server side of the window tabs: takes the orders and tells what can be ordered. */
public final class Assistant {
    public static final int BAG = 27;
    public static final String STOP = "стоп";
    public static final String REPORT = "отчёт";
    /** A click on a cell of his bag, and on a cell of the player's own inventory. */
    public static final String GIVE_SLOT = "из_мешка";
    public static final String TAKE_SLOT = "из_инвентаря";
    private static final int OFTEN = 10;
    private static final int LONGEST = 200;
    private static final int RADIUS = 32;
    private static final double THROWS = 8.0;

    private Assistant() {
    }

    public static void register() {
        Platform.get().network().c2s(OrderPacket.TYPE, OrderPacket.CODEC);
        Platform.get().network().s2c(AssistantState.TYPE, AssistantState.CODEC);
        Platform.get().network().onServer(OrderPacket.TYPE, (packet, context) -> context.server().execute(() -> ordered(context.player(), packet.data())));
        Platform.get().events().serverTickEnd(Assistant::tick);
    }

    private static void ordered(ServerPlayer player, CompoundTag t) {
        if (player == null || t == null || player.isSpectator()) {
            return;
        }
        String action = text(t, "action");
        BoryaEntity borya = Wheel.nearest2(player);
        switch (action) {
            case STOP -> BoryaChat.pressed(player, STOP);
            case REPORT -> {
                if (borya != null) {
                    Report.save(borya, player);
                }
            }
            case GIVE_SLOT -> {
                if (borya != null && !busy(player, borya)) {
                    Errands.giveSlot(player, borya, t.getIntOr("slot", -1), t.getIntOr("number", 0) == 1);
                }
            }
            case TAKE_SLOT -> {
                if (borya != null) {
                    hands(player, borya, t.getIntOr("slot", -1), t.getIntOr("number", 0) == 1);
                }
            }
            default -> {
                Moment usual = Moment.of(player);
                BlockPos point = t.contains("point") ? BlockPos.of(t.getLongOr("point", 0L)) : null;
                boolean near = point != null && point.distSqr(player.blockPosition()) <= 4.0 * RADIUS * RADIUS;
                BoryaChat.order(
                    player,
                    new Reply.Call(action, t.getIntOr("number", 0), text(t, "choice"), text(t, "text"), text(t, "place")),
                    near ? new Moment(point, usual.player(), Math.clamp(t.getIntOr("radius", 0), 0, RADIUS)) : usual
                );
            }
        }
        if (player.containerMenu instanceof BoryaWindow window) {
            send(player, window);
        }
    }

    private static String text(CompoundTag t, String key) {
        return ChatText.shorten(t.getStringOr(key, ""), LONGEST);
    }

    /** A click on him with Shift: what is in the hand is for him, an empty hand sends him after the player or leaves him here. */
    public static void touched(ServerPlayer player, BoryaEntity borya) {
        if (player.getMainHandItem().isEmpty()) {
            BoryaChat.order(player, new Reply.Call(borya.switched(Wheel.FOLLOWS) && borya.calledBy(player) ? "ждать_здесь" : "идти_за_игроком", 0, "", "", ""), Moment.of(player));
        } else {
            hands(player, borya, player.getInventory().getSelectedSlot(), false);
        }
    }

    /** A guest does not call him away from the work for somebody else. */
    private static boolean busy(ServerPlayer player, BoryaEntity borya) {
        ServerPlayer other = Rights.disturbs(player, borya);
        if (other != null) {
            BoryaChat.busy(player, borya, other);
        }
        return other != null;
    }

    /** The player throws the thing, and he comes for it: thanks, tries on and refuses exactly as with any gift. */
    private static void hands(ServerPlayer player, BoryaEntity borya, int slot, boolean one) {
        ItemStack stack = slot < 0 || slot >= player.getInventory().getContainerSize() ? ItemStack.EMPTY : player.getInventory().getItem(slot);
        if (!stack.isEmpty() && player.distanceTo(borya) <= THROWS * 4.0 && !busy(player, borya)) {
            player.drop(stack.split(one ? 1 : stack.getCount()), false, true);
            player.getInventory().setChanged();
            if (borya.errand() == null || borya.errand().kind != Errand.Kind.GIFT) {
                Errands.gift(player, borya);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % OFTEN != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof BoryaWindow window) {
                send(player, window);
            }
        }
    }

    private static void send(ServerPlayer player, BoryaWindow window) {
        BoryaEntity borya = window.whose();
        if (borya == null) {
            return;
        }
        CompoundTag t = new CompoundTag();
        t.put("orders", BoryaChat.orders(player, borya));
        t.put("memories", BoryaChat.memories(player, borya));
        t.put("finds", BoryaChat.finds(borya));
        t.putInt("slots", BoryaSkills.bagSlots());
        Task task = borya.tasks().current();
        t.putString("why", task == null ? "" : task.why(borya));
        t.putBoolean("follows", borya.switched(Wheel.FOLLOWS) && borya.calledBy(player));
        HomeMemory.Home home = borya.home().home();
        if (home != null && borya.level() instanceof ServerLevel world && OtherWorld.top(world)) {
            t.putString("home", HomeMemory.floor(world, home, borya.getBbHeight()).toShortString());
        }
        ListTag bag = new ListTag();
        for (int slot = 0; slot < BAG; slot++) {
            ItemStack stack = borya.bag().getItem(slot);
            if (!stack.isEmpty()) {
                CompoundTag one = new CompoundTag();
                one.putInt("slot", slot);
                one.putInt("count", stack.getCount());
                one.put("item", Mc.save(stack.copyWithCount(1), player.registryAccess()));
                bag.add(one);
            }
        }
        t.put("bag", bag);
        Platform.get().sendToPlayer(player, new AssistantState(t));
    }
}
