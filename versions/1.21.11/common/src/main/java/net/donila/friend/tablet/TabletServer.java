package net.donila.friend.tablet;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.chat.Rights;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.item.ModItems;
import net.donila.friend.life.BookOrder;
import net.donila.friend.platform.Platform;
import net.donila.friend.task.RollsBooks;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The server side of the tablet: which book Borya looks for and how it goes. */
public final class TabletServer {
    public static final String START = "start";
    public static final String RESUME = "resume";
    public static final String NEXT = "next";
    public static final String CANCEL = "cancel";
    private static final int OFTEN = 10;
    private static final double NEAR = 32.0;
    private static final Map<UUID, CompoundTag> SENT = new HashMap<>();

    private TabletServer() {
    }

    public static void register() {
        Platform.get().network().c2s(TabletOrder.TYPE, TabletOrder.CODEC);
        Platform.get().network().s2c(TabletState.TYPE, TabletState.CODEC);
        Platform.get().network().onServer(TabletOrder.TYPE, (packet, context) -> context.server().execute(() -> ordered(context.player(), packet.data())));
        Platform.get().events().serverTickEnd(TabletServer::tick);
        Platform.get().events().playerJoin((player, server) -> SENT.remove(player.getUUID()));
        Platform.get().events().playerDisconnect((player, server) -> SENT.remove(player.getUUID()));
        Platform.get().events().serverStopping(server -> SENT.clear());
    }

    private static boolean holds(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.TABLET) || player.getOffhandItem().is(ModItems.TABLET);
    }

    private static void ordered(ServerPlayer player, CompoundTag t) {
        if (player == null || t == null || player.isSpectator() || !holds(player)) {
            return;
        }
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null) {
            return;
        }
        BookOrder now = borya.life().book;
        String wrong = "";
        switch (t.getStringOr("action", "")) {
            case START -> wrong = begin(player, borya, BlockPos.of(t.getLongOr("lectern", 0L)), t.getStringOr("spell", ""), t.getIntOr("level", 1), t.getIntOr("most", 0));
            case RESUME -> {
                if (now != null && yours(player, now)) {
                    goesOn(borya, now);
                }
            }
            case NEXT -> {
                if (now != null && now.found != null && yours(player, now)) {
                    now.found = null;
                    now.skips = true;
                    goesOn(borya, now);
                }
            }
            case CANCEL -> {
                if (now != null && yours(player, now)) {
                    borya.life().dropsBook();
                }
            }
            default -> {
            }
        }
        send(player, wrong);
    }

    private static boolean yours(ServerPlayer player, BookOrder order) {
        return order.whose.equals(player.getUUID()) || !Rights.guest(player);
    }

    private static void goesOn(BoryaEntity borya, BookOrder order) {
        order.paused = false;
        order.trouble = "";
        order.stuck = 0;
        borya.flip(Wheel.FOLLOWS, false);
        borya.waitsTo(0L);
    }

    /** All that librarians sell in this world, with what mods and data packs have added. */
    public static List<Holder<Enchantment>> spells(net.minecraft.core.HolderLookup.Provider world) {
        return world.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.TRADEABLE).map(all -> all.stream().toList()).orElse(List.of());
    }

    /** By the id or by the name in the language of the game. @return {@code null} when librarians sell no such book */
    public static Holder<Enchantment> spell(ServerLevel world, String words) {
        String clean = words.toLowerCase(Locale.ROOT).replaceFirst("^(minecraft:)?enchanted_book:", "").strip();
        if (clean.isEmpty()) {
            return null;
        }
        List<Holder<Enchantment>> all = spells(world.registryAccess());
        return all.stream().filter(one -> one.getRegisteredName().equals(clean) || one.getRegisteredName().equals("minecraft:" + clean.replace(' ', '_'))).findFirst()
            .or(() -> all.stream().filter(one -> one.value().description().getString().toLowerCase(Locale.ROOT).equals(clean)).findFirst())
            .or(() -> all.stream().filter(one -> one.value().description().getString().toLowerCase(Locale.ROOT).contains(clean)).findFirst()).orElse(null);
    }

    /**
     * @param most the highest price that will do, this one included, 0 for any
     * @return why not, in Russian for the translation, or an empty string when he has set to it
     */
    public static String begin(ServerPlayer player, BoryaEntity borya, BlockPos lectern, String spell, int level, int most) {
        ServerLevel world = (ServerLevel)borya.level();
        Holder<Enchantment> book = spell(world, spell);
        BookOrder now = borya.life().book;
        if (now != null && now.works() && !yours(player, now)) {
            return "Боря уже ищет книгу для другого игрока";
        }
        if (now != null && now.taken != null) {
            return "Боря сначала вернёт на место прежнюю кафедру";
        }
        if (book == null) {
            return "Такую книгу библиотекари не продают";
        }
        if (world.enabledFeatures().contains(FeatureFlags.TRADE_REBALANCE)) {
            return "В этом мире включена новая торговля, книги там зависят от деревни";
        }
        if (!player.blockPosition().closerThan(lectern, NEAR) || !world.isLoaded(lectern)) {
            return "Кафедра далеко, подойди к ней";
        }
        BlockState state = world.getBlockState(lectern);
        if (!state.is(Blocks.LECTERN)) {
            return RollsBooks.NO_LECTERN;
        }
        if (state.getValue(LecternBlock.HAS_BOOK)) {
            return RollsBooks.HAS_BOOK;
        }
        int least = Math.clamp(level, book.value().getMinLevel(), book.value().getMaxLevel());
        if (most > 0 && most < BookOrder.price(least, book.is(EnchantmentTags.DOUBLE_TRADE_PRICE))[0]) {
            return "Так дёшево эта книга не бывает";
        }
        BookOrder order = new BookOrder(player.getUUID(), world.dimension().identifier().toString(), lectern, book.getRegisteredName(), least);
        order.most = Math.max(0, most);
        borya.life().book = order;
        goesOn(borya, order);
        return "";
    }

    private static String status(BoryaEntity borya, BookOrder order) {
        if (order.found != null) {
            return "Нашёл!";
        }
        return order.paused ? "Остановился" : !order.step.isEmpty() ? order.step : borya.level().getDayTime() % 24000L >= 12000L ? "Ждёт утра" : "Скоро начнёт";
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % OFTEN == 0) {
            server.getPlayerList().getPlayers().stream().filter(TabletServer::holds).forEach(player -> send(player, null));
        }
    }

    /** @param wrong why the last order was not taken, {@code null} when there was none */
    private static void send(ServerPlayer player, String wrong) {
        CompoundTag t = new CompoundTag();
        BoryaEntity borya = Wheel.nearest2(player);
        t.putBoolean("borya", borya != null);
        BookOrder order = borya == null ? null : borya.life().book;
        if (order != null) {
            CompoundTag o = new CompoundTag();
            o.putString("spell", order.spell);
            o.putInt("level", order.level);
            o.putInt("most", order.most);
            o.putInt("tries", order.tries);
            o.putString("status", status(borya, order));
            o.putString("trouble", order.trouble);
            o.putBoolean("paused", order.paused);
            o.putBoolean("yours", yours(player, order));
            if (order.found != null) {
                o.put("found", order.found.save());
            }
            ListTag seen = new ListTag();
            order.seen.forEach(one -> seen.add(one.save()));
            o.put("seen", seen);
            t.put("order", o);
        }
        if (wrong != null) {
            t.putString("wrong", wrong);
            SENT.remove(player.getUUID());
            Platform.get().sendToPlayer(player, new TabletState(t));
        } else if (!t.equals(SENT.put(player.getUUID(), t))) {
            Platform.get().sendToPlayer(player, new TabletState(t));
        }
    }
}
