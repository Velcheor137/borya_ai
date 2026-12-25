package net.donila.friend.chat;

import java.util.Comparator;
import java.util.Locale;
import net.donila.friend.box.Box;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.life.Life;
import net.donila.friend.life.Places;
import net.donila.friend.life.TradeOrder;
import net.donila.friend.life.Traders;
import net.donila.friend.task.Trades;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/** «Продай урожай», «купи книгу на починку». */
final class TradeDeeds {
    private static final int MOST = 256;

    private record Offer(AbstractVillager seller, MerchantOffer offer) {
    }

    private TradeDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply) {
        String what = reply.call().choice().toLowerCase(Locale.ROOT).replace("minecraft:", "").strip();
        return deed == Deed.SELL ? sell(player, borya, reply, what.startsWith("урож") || what.startsWith("вс") ? "" : what) : buy(player, borya, reply, what);
    }

    private static Deeds.Outcome sell(ServerPlayer player, BoryaEntity borya, Reply reply, String what) {
        TradeOrder order = new TradeOrder(player.getUUID(), true, what, Math.clamp(reply.call().number(), 0, MOST), reply.call().text().toLowerCase(Locale.ROOT).startsWith("вс"), Life.day(borya.level()));
        boolean stored = Trades.store(borya, order) != null;
        boolean has = Box.has(borya.bag(), s -> Trades.goods(order, s));
        if (!stored && !has) {
            return Deeds.refuse(player, borya, what.isEmpty() ? "Продавать пока нечего: лишнего урожая нет." : "Нечего продавать, у меня такого нет.", "Не сделано: у Бори нет того, что просят продать");
        }
        boolean here = Trades.earns(borya, order, player) > 0;
        if (!here && !stored && !Trades.around(borya).isEmpty()) {
            order.fetched = true;
            TradeOrder all = new TradeOrder(order.whose, true, what, order.number, true, order.day);
            all.fetched = true;
            return Trades.earns(borya, all, player) > 0
                ? Deeds.refuse(player, borya, "Не сегодня: они уже набрали и просят больше за изумруд. Скажи «продай всё» — продам и так.", "Не сделано: цена сейчас невыгодная, лучше прийти завтра; продать всё равно можно, если игрок попросит продать всё")
                : Deeds.refuse(player, borya, "Тут это никто не берёт. Или мало для сделки.", "Не сделано: рядом никто такое не скупает, или вещей не хватает на одну сделку");
        }
        begins(borya, order, here || stored);
        if (here || stored) {
            return Deeds.say(player, borya, Deeds.spoken(reply, "Сейчас поторгуюсь!"), "Боря пошёл продавать: " + (what.isEmpty() ? "лишний урожай" : what));
        }
        Traders.Trader known = borya.life().traders.buyer(what, world(borya), player.blockPosition());
        return Deeds.say(player, borya, "Товар при мне, а торговцев рядом нет. " + (known == null ? "Веди в деревню." : "Знаю одного: " + known.job() + ", " + known.way(player.blockPosition()) + ". Пошли туда."),
            "Боря взялся продать " + (what.isEmpty() ? "лишний урожай" : what) + ", как только игрок приведёт его к жителям");
    }

    private static Deeds.Outcome buy(ServerPlayer player, BoryaEntity borya, Reply reply, String what) {
        if (what.isEmpty()) {
            return Deeds.refuse(player, borya, "А что купить-то?", "Не сделано: игрок не сказал, что купить");
        }
        TradeOrder order = new TradeOrder(player.getUUID(), false, what, Math.clamp(reply.call().number(), 1, MOST), false, Life.day(borya.level()));
        Offer best = Trades.around(borya).stream().flatMap(one -> one.getOffers().stream().filter(offer -> Traders.is(what, offer.getResult())).map(offer -> new Offer(one, offer)))
            .min(Comparator.<Offer>comparingInt(one -> one.offer().isOutOfStock() ? 1 : 0)
                .thenComparingDouble(one -> (double)Trades.price(one.seller(), one.offer(), player) / one.offer().getResult().getCount())).orElse(null);
        if (best == null) {
            return elsewhere(player, borya, what);
        }
        if (best.offer().isOutOfStock()) {
            return Deeds.refuse(player, borya, "Раскупили! Завтра опять будет.", "Не сделано: у торговца это кончилось, товар появится, когда он поработает");
        }
        int times = Math.ceilDiv(order.number, best.offer().getResult().getCount());
        int price = Trades.price(best.seller(), best.offer(), player) * times;
        String lacks = lacks(borya, best.offer().getBaseCostA(), price);
        ItemStack also = best.offer().getCostB();
        String more = also.isEmpty() ? "" : lacks(borya, also, also.getCount() * times);
        if (!lacks.isEmpty() || !more.isEmpty()) {
            String all = lacks + (lacks.isEmpty() || more.isEmpty() ? "" : ", ") + more;
            return Deeds.refuse(player, borya, "Продают: " + Traders.name(best.offer().getResult()) + ". Дай мне ещё: " + all + ", и куплю.", "Не сделано: Боре не хватает на покупку, нужно ещё: " + all);
        }
        begins(borya, order, true);
        return Deeds.say(player, borya, Deeds.spoken(reply, "Сейчас куплю!"), "Боря пошёл покупать: " + Traders.name(best.offer().getResult()) + ", всего отдаст " + price + " × " + best.offer().getBaseCostA().getHoverName().getString());
    }

    private static void begins(BoryaEntity borya, TradeOrder order, boolean now) {
        order.waits = !now;
        borya.life().trade = order;
        borya.waitsTo(0L);
    }

    private static String lacks(BoryaEntity borya, ItemStack what, int need) {
        int has = Box.count(borya.bag(), s -> s.is(what.getItem()));
        return has >= need ? "" : what.getHoverName().getString() + " — " + (need - has);
    }

    /** Nobody here sells it: maybe he remembers who does. */
    private static Deeds.Outcome elsewhere(ServerPlayer player, BoryaEntity borya, String what) {
        Traders.Trader known = borya.life().traders.seller(what, world(borya), player.blockPosition());
        if (known == null) {
            return Deeds.refuse(player, borya, "Не видел, чтобы такое продавали. Дойдём до деревни — присмотрюсь.", "Не сделано: Боря не знает, кто это продаёт");
        }
        return MoreDeeds.ask(player, borya, "Тут не продают, но я видел: " + known.job() + ", " + known.way(player.blockPosition()) + ". Отвести?", () -> {
            borya.leadHome(player);
            borya.life().leadTo = new Places.Place(known.job(), known.job(), known.world(), known.at(), known.day(), "");
            return Deeds.say(player, borya, "Пошли, отведу.", "Боря ведёт игрока к торговцу: " + known.job());
        });
    }

    private static String world(BoryaEntity borya) {
        return borya.level().dimension().identifier().toString();
    }
}
