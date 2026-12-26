package net.donila.friend.client;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.donila.friend.life.BookOrder;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.platform.Platform;
import net.donila.friend.tablet.TabletOrder;
import net.donila.friend.tablet.TabletServer;
import net.donila.friend.talk.Language;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/** The page about the librarian: which book he is to sell and for how much, and how Borya gets on with it. */
@ClientOnly
final class TabletBooks implements TabletScreen.Page {
    private static final int ROWS = 10;
    private static final int ROW = 16;
    private static final int LIST = TabletScreen.TOP + 18;
    /** The right column, where the chosen book is. */
    private static final int X = 160;
    private static final int ROOM = TabletScreen.RIGHT - X;
    private String chosen = "";
    private int level = 1;
    /** The highest price that will do, 0 for any. */
    private int most;
    private int offset;
    /** Where the price is now, for the wheel of the mouse. */
    private int priceY = -1;
    private int low;
    private int high;

    @Override
    public Item icon() {
        return Items.ENCHANTED_BOOK;
    }

    @Override
    public String title() {
        return "Книга у библиотекаря";
    }

    @Override
    public void draw(GuiGraphics g, TabletScreen on) {
        this.priceY = -1;
        List<Holder<Enchantment>> all = TabletServer.spells(on.game().level.registryAccess()).stream().sorted(Comparator.comparing(TabletBooks::name)).toList();
        if (TabletScreen.state.contains("order")) {
            this.work(g, on, all, TabletScreen.state.getCompoundOrEmpty("order"));
        } else {
            this.books(g, on, all);
            Paint.fill(g, 153, TabletScreen.TOP, 154, TabletScreen.BOTTOM, TabletScreen.LINE);
            this.choice(g, on, all);
        }
    }

    private static String name(Holder<Enchantment> one) {
        return one.value().description().getString();
    }

    private static String level(int level) {
        return Component.translatable("enchantment.level." + level).getString();
    }

    private void books(GuiGraphics g, TabletScreen on, List<Holder<Enchantment>> all) {
        String typed = on.searches(g).strip().toLowerCase(Locale.ROOT);
        List<Holder<Enchantment>> fit = all.stream().filter(one -> name(one).toLowerCase(Locale.ROOT).contains(typed)).toList();
        this.offset = Math.clamp(this.offset, 0, Math.max(0, fit.size() - ROWS));
        if (fit.isEmpty()) {
            on.lines(g, Language.tr("Такой книги нет"), TabletScreen.LEFT + 4, LIST + 4, 100, 3, TabletScreen.PALE);
        }
        for (int row = 0; row < ROWS && row + this.offset < fit.size(); row++) {
            Holder<Enchantment> one = fit.get(row + this.offset);
            String id = one.getRegisteredName();
            int x1 = TabletScreen.LEFT;
            int x2 = x1 + 104;
            int y = LIST + row * ROW;
            boolean is = id.equals(this.chosen);
            if (is) {
                on.box(g, x1, y, x2, y + ROW - 1, 0xFFE2D3A2, 0xFFB79A56);
            } else if (on.over(x1, y, x2, y + ROW)) {
                Paint.fill(g, x1, y, x2, y + ROW - 1, 0xFFEBDFBC);
            }
            int max = one.value().getMaxLevel();
            String top = max > 1 ? level(max) : "";
            on.text(g, name(one), x1 + 4, y + 4, 94 - (top.isEmpty() ? 0 : on.wide(top) + 4), TabletScreen.INK);
            on.text(g, top, x2 - 4 - on.wide(top), y + 4, 30, TabletScreen.PALE);
            on.press(x1, y, x2, y + ROW, () -> {
                this.chosen = id;
                this.level = max;
                this.most = 0;
            });
        }
        if (fit.size() > ROWS) {
            int tall = ROWS * ROW - 1;
            int knob = Math.max(12, tall * ROWS / fit.size());
            int from = LIST + (tall - knob) * this.offset / (fit.size() - ROWS);
            Paint.fill(g, 146, LIST, 148, LIST + tall, 0xFFE2D6B4);
            Paint.fill(g, 146, from, 148, from + knob, TabletScreen.PALE);
        }
    }

    private void choice(GuiGraphics g, TabletScreen on, List<Holder<Enchantment>> all) {
        Holder<Enchantment> book = all.stream().filter(one -> one.getRegisteredName().equals(this.chosen)).findFirst().orElse(null);
        if (book == null) {
            on.item(g, Items.LECTERN, X + ROOM / 2 - 16, TabletScreen.TOP + 4, 2.0F);
            on.lines(g, Language.tr("Выбери книгу слева. Боря встанет у кафедры и будет её ломать и ставить, пока житель не предложит такую."), X, TabletScreen.TOP + 44, ROOM, 8, TabletScreen.INK);
        } else {
            this.wish(g, on, all.size(), book);
        }
        boolean near = TabletScreen.state.getBooleanOr("borya", false);
        String wrong = TabletScreen.state.getStringOr("wrong", "");
        if (wrong.isEmpty()) {
            this.mark(g, on, 171, TabletScreen.lectern != null, TabletScreen.lectern != null ? "Кафедра выбрана" : "Нажми планшетом на кафедру");
            this.mark(g, on, 182, near, near ? "Боря рядом" : "Бори рядом нет");
        } else {
            on.lines(g, Language.tr(wrong), X, 165, ROOM, 3, TabletScreen.RED);
        }
        on.button(g, X, 195, TabletScreen.RIGHT, TabletScreen.BOTTOM, Language.tr(book == null ? "Выбери книгу" : "Пусть Боря ищет"), book != null && TabletScreen.lectern != null && near, false, () -> {
            CompoundTag order = order(TabletServer.START);
            order.putLong("lectern", TabletScreen.lectern.asLong());
            order.putString("spell", this.chosen);
            order.putInt("level", this.level);
            order.putInt("most", this.any() ? 0 : this.price());
            Platform.get().sendToServer(new TabletOrder(order));
        });
    }

    /** What the book is to be: the level and the price. */
    private void wish(GuiGraphics g, TabletScreen on, int count, Holder<Enchantment> book) {
        Enchantment spell = book.value();
        int min = spell.getMinLevel();
        int max = spell.getMaxLevel();
        boolean dear = book.is(EnchantmentTags.DOUBLE_TRADE_PRICE);
        this.level = Math.clamp(this.level, min, max);
        on.item(g, Items.ENCHANTED_BOOK, X - 1, TabletScreen.TOP - 2, 1.0F);
        on.text(g, name(book), X + 18, TabletScreen.TOP + 3, ROOM - 18, TabletScreen.BLUE);
        int y = TabletScreen.TOP + 18;
        if (max > min) {
            on.text(g, Language.tr("Уровень не ниже"), X, y, ROOM, TabletScreen.PALE);
            int step = Math.min(28, (ROOM + 3) / (max - min + 1));
            for (int n = min; n <= max; n++) {
                int one = n;
                int x = X + (n - min) * step;
                on.button(g, x, y + 10, x + step - 3, y + 24, level(n), true, n == this.level, () -> this.level = one);
            }
            y += 29;
        }

        this.low = BookOrder.price(this.level, dear)[0];
        this.high = BookOrder.price(max, dear)[1];
        this.priceY = y;
        String title = Language.tr(this.any() ? "Цена" : "Цена до (включительно)");
        String price = this.any() ? Language.tr("любая") : String.valueOf(this.price());
        int wide = Math.min(56, on.wide(price));
        on.text(g, title, X, y, ROOM - wide - 16, TabletScreen.PALE);
        on.text(g, price, TabletScreen.RIGHT - wide - (this.any() ? 0 : 11), y, wide, this.any() ? TabletScreen.INK : TabletScreen.GREEN);
        if (!this.any()) {
            on.item(g, Items.EMERALD, TabletScreen.RIGHT - 10, y - 1, 0.625F);
        }
        on.button(g, X, y + 11, X + 13, y + 24, "-", this.price() > this.low, false, () -> this.wants(this.price() - 1));
        on.slider(g, X + 16, y + 11, TabletScreen.RIGHT - 16, (double)(this.price() - this.low) / Math.max(1, this.high - this.low),
            at -> this.wants(this.low + (int)Math.round((this.high - this.low) * at)));
        on.button(g, TabletScreen.RIGHT - 13, y + 11, TabletScreen.RIGHT, y + 24, "+", !this.any(), false, () -> this.wants(this.price() + 1));
        double chance = BookOrder.chance(count, min, max, this.level) * BookOrder.share(this.level, max, this.price(), dear);
        on.text(g, String.format(Locale.ROOT, Language.tr("Выпадает примерно раз из %s"), Math.round(1.0 / chance)), X, y + 29, ROOM, TabletScreen.INK);
        on.lines(g, Language.tr("Нужен житель без работы рядом с кафедрой. Другие рабочие места поблизости лучше убрать."), X, y + 41, ROOM, ((TabletScreen.state.getStringOr("wrong", "").isEmpty() ? 171 : 165) - y - 41) / 10, TabletScreen.PALE);
    }

    private int price() {
        return this.most == 0 ? this.high : Math.clamp(this.most, this.low, this.high);
    }

    private boolean any() {
        return this.price() >= this.high;
    }

    private void wants(int price) {
        this.most = price >= this.high ? 0 : Math.max(this.low, price);
    }

    private void mark(GuiGraphics g, TabletScreen on, int y, boolean good, String text) {
        on.box(g, X, y + 1, X + 7, y + 8, good ? TabletScreen.GREEN : 0xFFF3EAD0, good ? TabletScreen.GREEN : TabletScreen.RED);
        on.text(g, Language.tr(text), X + 11, y, ROOM - 11, good ? TabletScreen.INK : TabletScreen.RED);
    }

    private void work(GuiGraphics g, TabletScreen on, List<Holder<Enchantment>> all, CompoundTag order) {
        int x1 = TabletScreen.LEFT;
        int x2 = TabletScreen.RIGHT;
        boolean yours = order.getBooleanOr("yours", false);
        boolean found = order.contains("found");
        boolean paused = order.getBooleanOr("paused", false);
        int limit = order.getIntOr("most", 0);
        on.item(g, Items.ENCHANTED_BOOK, x1, TabletScreen.TOP + 1, 1.0F);
        on.text(g, full(all, order), x1 + 21, TabletScreen.TOP, 232, TabletScreen.BLUE);
        on.text(g, limit > 0 ? String.format(Locale.ROOT, Language.tr("Цена до %s изумрудов включительно"), limit) : Language.tr("Цена любая"), x1 + 21, TabletScreen.TOP + 11, 232, TabletScreen.PALE);

        on.box(g, x1, 57, x2, 74, found ? 0xFFDCE8C6 : paused ? 0xFFF2D5C4 : 0xFFEADFBD, found ? TabletScreen.GREEN : paused ? TabletScreen.RED : TabletScreen.OFF);
        String tries = String.format(Locale.ROOT, Language.tr("Попыток: %s"), order.getIntOr("tries", 0));
        int wide = Math.min(90, on.wide(tries));
        on.text(g, Language.tr(order.getStringOr("status", "")), x1 + 6, 62, x2 - x1 - wide - 20, found ? TabletScreen.GREEN : paused ? TabletScreen.RED : TabletScreen.INK);
        on.text(g, tries, x2 - 6 - wide, 62, wide, TabletScreen.PALE);
        int y = 81;
        if (found) {
            BookOrder.Offer offer = BookOrder.Offer.load(order.getCompoundOrEmpty("found"));
            this.offer(g, on, all, offer.save(), y, limit, order);
            y = on.lines(g, Language.tr("Купи у жителя что-нибудь сразу: после первой сделки он уже не сменит товар."), x1, y + 18, x2 - x1, 3, TabletScreen.INK) + 6;
        } else if (paused) {
            y = on.lines(g, Language.tr(order.getStringOr("trouble", "")), x1, y, x2 - x1, 3, TabletScreen.RED) + 6;
        }
        ListTag seen = order.getListOrEmpty("seen");
        if (!seen.isEmpty()) {
            on.text(g, Language.tr("Уже предлагали"), x1, y, x2 - x1, TabletScreen.PALE);
            Paint.fill(g, x1, y + 10, x2, y + 11, TabletScreen.LINE);
            for (int i = 0; i < seen.size() && y + 14 + (i + 1) * 13 <= 191; i++) {
                this.offer(g, on, all, seen.getCompoundOrEmpty(i), y + 14 + i * 13, limit, order);
            }
        }
        if (found || paused) {
            on.button(g, x1, 195, 164, TabletScreen.BOTTOM, Language.tr(found ? "Искать дальше" : "Продолжить"), yours, false, () -> Platform.get().sendToServer(new TabletOrder(order(found ? TabletServer.NEXT : TabletServer.RESUME))));
        }
        on.button(g, found || paused ? 172 : 106, 195, found || paused ? x2 : 230, TabletScreen.BOTTOM, Language.tr(found ? "Готово" : "Больше не искать"), yours, false, () -> Platform.get().sendToServer(new TabletOrder(order(TabletServer.CANCEL))));
    }

    /** One line: the book and its price, and whether only the price was wrong. */
    private void offer(GuiGraphics g, TabletScreen on, List<Holder<Enchantment>> all, CompoundTag one, int y, int limit, CompoundTag order) {
        int price = one.getIntOr("price", 0);
        boolean dear = limit > 0 && price > limit && one.getStringOr("spell", "").equals(order.getStringOr("spell", "")) && one.getIntOr("level", 1) >= order.getIntOr("level", 1);
        String much = dear ? Language.tr("дорого") + "  " + price : String.valueOf(price);
        int wide = Math.min(90, on.wide(much));
        on.text(g, full(all, one), TabletScreen.LEFT + 4, y, 240 - wide - 14, TabletScreen.INK);
        on.text(g, much, TabletScreen.RIGHT - 14 - wide, y, wide, dear ? TabletScreen.RED : TabletScreen.INK);
        on.item(g, Items.EMERALD, TabletScreen.RIGHT - 12, y - 1, 0.625F);
    }

    private static String full(List<Holder<Enchantment>> all, CompoundTag one) {
        String id = one.getStringOr("spell", "");
        // The colour is that of the ink, a curse is not red here.
        return all.stream().filter(book -> book.getRegisteredName().equals(id)).findFirst().map(book -> Enchantment.getFullname(book, one.getIntOr("level", 1)).getString()).orElse(id);
    }

    private static CompoundTag order(String action) {
        CompoundTag order = new CompoundTag();
        order.putString("action", action);
        return order;
    }

    @Override
    public void scrolled(TabletScreen on, int down) {
        if (this.priceY >= 0 && on.over(X, this.priceY, TabletScreen.RIGHT, this.priceY + 25)) {
            this.wants(this.price() - down);
        } else {
            this.offset += down;
        }
    }
}
