package net.donila.friend.client.okno;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.donila.friend.client.LookScreen;
import net.donila.friend.client.Paint;
import net.donila.friend.client.PlacePicker;
import net.donila.friend.client.skills.SkillsScreen;
import net.donila.friend.errand.Moment;
import net.donila.friend.okno.Assistant;
import net.donila.friend.okno.OrderPacket;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.donila.friend.talk.Language;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

/** Tabs on the left edge of Borya's window and everything behind them. Coordinates are those of the window, 370 by 244. */
@ClientOnly
final class BoryaWindowTabs {
    private static final int GOLD = 0xFFC9A24A;
    private static final int GOLD_DARK = 0xFF6B5326;
    private static final int GOLD_LIGHT = 0xFFFFE9A8;
    private static final int BLACK = 0xFF1B1409;
    private static final int BLACK_WARM = 0xFF2B1E0E;
    private static final int TITLE = 0xFFFFD966;
    private static final int TEXT = 0xFFE6D7B8;
    private static final int DIM = 0xFF9C8A66;
    private static final int OFF = 0xFF6F6148;
    private static final int RED = 0xFFE08A6A;
    private static final int LINE = 10;
    private static final int LEFT = 17;
    private static final int TOP = 30;
    private static final int RIGHT = 353;
    private static final int BOTTOM = 206;
    private static final int CELL = 18;
    private static final int ROW = 11;
    private static final int MEMORY_ROWS = 7;
    private static final int[] NUMBERS = {0, 1, 4, 8, 16, 32, 48, 64, 128};
    private static final String[] WOODS = {"", "дуб", "берёза", "ель", "тёмный дуб", "акация", "джунгли", "вишня", "мангр", "бледный дуб"};
    private static final String[] THINGS = {"всё", "саженцы", "брёвна", "еда", "семена", "руда", "инструменты"};
    private static final String[] MINES = {"все", "верх", "уголь", "железо", "золото", "редстоун", "лазурит", "алмазы"};
    private static final String[] NONE = {};

    /** Kept between openings: the player comes back to where they were. */
    static CompoundTag state = new CompoundTag();
    private static Tab tab = Tab.NOW;
    private static Job job = Job.WOOD;
    private static int kind;
    private static int number;
    private static int place;
    private static boolean extra;

    private final BoryaWindowScreen screen;
    private final Font font;
    private final List<Press> presses = new ArrayList<>();
    private int memoryOffset;
    private double mx;
    private double my;
    private Component hint;
    private ItemStack hintThing = ItemStack.EMPTY;

    enum Tab {
        NOW("Сейчас", Items.CLOCK),
        ORDERS("Поручить", Items.IRON_AXE),
        BAG("Вещи", Items.CHEST),
        MEMORY("Память", Items.BOOK),
        HISTORY("История реплик", Items.WRITABLE_BOOK),
        SKILLS("Навыки", Items.EXPERIENCE_BOTTLE),
        LOOK("Гардероб", Items.LEATHER_CHESTPLATE);

        private final String title;
        private final Item icon;

        Tab(String title, Item icon) {
            this.title = title;
            this.icon = icon;
        }
    }

    /** {@code kinds} is what goes into the choice of the order; {@code extra} is a question answered with yes or no. */
    private enum Job {
        WOOD("рубить_дерево", "Нарубить дров", "Рубит, что ближе, или только там, где покажешь. Брёвна принесёт тебе.", Items.IRON_AXE, "Порода", WOODS, true, true, "И саженцы собрать", "саженцы"),
        GATHER("подобрать_вещи", "Подобрать вещи", "Соберёт, что валяется, и принесёт. Под опадающей листвой подождёт саженцы.", Items.HOPPER, "Что", THINGS, true, true, "Оставить у себя", "себе"),
        PLANT("посадить_саженцы", "Посадить саженцы", "Посадит из своего мешка под открытым небом, не тесно.", Items.OAK_SAPLING, "", NONE, true, true, "", ""),
        CHEST("отнести_в_сундук", "Сложить в сундук", "Отнесёт из мешка в ближайший сундук. Свои инструменты не отдаст.", Items.CHEST, "Что", THINGS, true, true, "", ""),
        NEXT("что_дальше", "Спросить, что дальше", "Скажет, какая у вас следующая цель в игре и чего до неё не хватает.", Items.FILLED_MAP, "", NONE, false, false, "", ""),
        OTHER_WORLD("пойти_в_другой_мир", "Позвать в Ад или Край", "Пойдёт за тобой через портал и вернётся вместе с тобой. Дом и ферма подождут.", Items.OBSIDIAN, "", NONE, false, false, "", ""),
        SELL("продать_жителям", "Продать урожай", "Продаст лишний урожай жителям рядом и отдаст тебе изумруды. Если никого нет, возьмёт с собой до деревни.", Items.EMERALD, "", NONE, false, false, "", ""),
        MINE("идти_в_шахту", "Сходить в шахту", "Спустится сам и вернётся с рудой.", Items.IRON_PICKAXE, "За чем", MINES, true, false, "", ""),
        FOOD("искать_еду", "Найти еду", "Поищет, что можно съесть вам обоим.", Items.COOKED_BEEF, "", NONE, false, false, "", ""),
        GARDEN("работать_на_грядках", "Заняться грядками", "Соберёт спелое и посеет заново.", Items.WHEAT, "", NONE, false, false, "", ""),
        ANIMALS("кормить_зверей", "Покормить зверей", "Покормит, чтобы стадо росло.", Items.CARROT, "", NONE, false, false, "", ""),
        HOME("идти_домой", "Отправить домой", "Пойдёт домой один и будет там.", Items.OAK_DOOR, "", NONE, false, false, "", ""),
        GUIDE("проводить_игрока_домой", "Проводить меня домой", "Пойдёт впереди и покажет дорогу.", Items.COMPASS, "", NONE, false, false, "", ""),
        OUR_HOME("тут_наш_дом", "Тут наш дом", "Запомнит место, где ты стоишь. Верстак и стены не нужны.", Items.RED_BED, "", NONE, false, false, "", ""),
        FORGET_HOME("забыть_дом", "Забыть дом", "Забудет, где дом. Новый покажешь потом.", Items.BARRIER, "", NONE, false, false, "", "");

        private final String action;
        private final String title;
        private final String about;
        private final Item icon;
        private final String kindTitle;
        private final String[] kinds;
        private final boolean counts;
        private final boolean placed;
        private final String extraTitle;
        private final String extraWord;

        Job(String action, String title, String about, Item icon, String kindTitle, String[] kinds, boolean counts, boolean placed, String extraTitle, String extraWord) {
            this.action = action;
            this.title = title;
            this.about = about;
            this.icon = icon;
            this.kindTitle = kindTitle;
            this.kinds = kinds;
            this.counts = counts;
            this.placed = placed;
            this.extraTitle = extraTitle;
            this.extraWord = extraWord;
        }
    }

    private record Press(int x1, int y1, int x2, int y2, Consumer<Boolean> act) {
        private boolean at(double x, double y) {
            return x >= this.x1 && x < this.x2 && y >= this.y1 && y < this.y2;
        }
    }

    BoryaWindowTabs(BoryaWindowScreen screen, Font font) {
        this.screen = screen;
        this.font = font;
    }

    Tab tab() {
        return tab;
    }

    void begin(double mouseX, double mouseY) {
        this.mx = mouseX;
        this.my = mouseY;
        this.hint = null;
        this.hintThing = ItemStack.EMPTY;
        this.presses.clear();
    }

    /** Behind the frame, so that the chosen tab seems to grow out of it. */
    void edge(GuiGraphics g) {
        for (Tab one : Tab.values()) {
            boolean chosen = one == tab;
            int y = 18 + one.ordinal() * 29;
            boolean over = this.over(-26, y, 0, y + 26);
            int x = chosen ? -27 : over ? -25 : -22;
            Paint.fill(g, x, y, 4, y + 26, chosen || over ? GOLD : GOLD_DARK);
            Paint.fill(g, x + 1, y + 1, 4, y + 25, chosen ? BLACK_WARM : BLACK);
            Paint.fill(g, x + 1, y + 1, 4, y + 2, chosen ? GOLD_LIGHT : GOLD_DARK);
            g.renderItem(new ItemStack(one.icon), x + 4, y + 5);
            if (over) {
                this.hint = Component.literal(Language.tr(one.title));
            }
            this.presses.add(new Press(-27, y, 0, y + 26, one_ -> this.choose(one)));
        }
        // Not a tab: one click writes the file.
        boolean over = this.over(-22, 223, 0, 243);
        Paint.fill(g, -20, 223, 4, 243, over ? GOLD : GOLD_DARK);
        Paint.fill(g, -19, 224, 4, 242, BLACK);
        this.thing(g, new ItemStack(Items.PAPER), -16, 226, 0.85F);
        if (over) {
            this.hint = Component.literal(Language.tr("Сохранить отчёт: что он делал последние 10 минут"));
        }
        this.presses.add(new Press(-22, 223, 0, 243, right -> send(order(Assistant.REPORT))));
    }

    private void choose(Tab one) {
        Minecraft game = Minecraft.getInstance();
        if (one == Tab.SKILLS || one == Tab.LOOK) {
            game.player.closeContainer();
            game.setScreen(one == Tab.SKILLS ? new SkillsScreen() : new LookScreen(null));
            return;
        }
        tab = one;
        this.memoryOffset = 0;
        this.screen.rewind();
    }

    void draw(GuiGraphics g) {
        switch (tab) {
            case ORDERS -> this.orders(g);
            case BAG -> this.bag(g);
            case MEMORY -> this.memory(g);
            default -> {
            }
        }
        this.quick(g);
    }

    /** The four orders needed most of all, on every tab. */
    private void quick(GuiGraphics g) {
        boolean follows = state.getBooleanOr("follows", false);
        this.button(g, 16, 212, 98, 230, "Ко мне", true, right -> send(order("подойти")));
        this.button(g, 101, 212, 183, 230, follows ? "Не ходи за мной" : "За мной", true, right -> send(order(follows ? "не_ходить_за_игроком" : "идти_за_игроком")));
        this.button(g, 186, 212, 268, 230, "Жди тут", true, right -> send(order("ждать_здесь")));
        this.button(g, 271, 212, 354, 230, "Стоп", true, right -> send(order(Assistant.STOP)));
    }

    private void orders(GuiGraphics g) {
        this.box(g, LEFT, TOP, 152, BOTTOM);
        for (Job one : Job.values()) {
            int y = TOP + 3 + one.ordinal() * ROW;
            boolean over = this.over(LEFT + 1, y, 151, y + ROW);
            boolean may = why(one).isEmpty();
            if (one == job) {
                Paint.fill(g, LEFT + 1, y, 151, y + ROW, 0xFF3A2C18);
                Paint.fill(g, LEFT + 1, y, LEFT + 3, y + ROW, GOLD);
            } else if (over) {
                Paint.fill(g, LEFT + 1, y, 151, y + ROW, 0x30FFD966);
            }
            this.thing(g, new ItemStack(one.icon), LEFT + 6, y, 0.7F);
            this.text(g, one.title, LEFT + 23, y + 2, 108, one == job ? TITLE : may ? TEXT : OFF);
            this.presses.add(new Press(LEFT + 1, y, 151, y + ROW, right -> {
                if (job != one) {
                    job = one;
                    kind = 0;
                    number = 0;
                    place = 0;
                    extra = false;
                }
            }));
        }

        this.box(g, 157, TOP, RIGHT, BOTTOM);
        this.thing(g, new ItemStack(job.icon), 164, 36, 1.5F);
        this.text(g, job.title, 194, 36, 152, TITLE);
        this.lines(g, job.about, 194, 48, 154, 3, DIM);

        int y = 86;
        if (job.kinds.length > 0) {
            String chosen = job.kinds[kind];
            this.choice(g, y, job.kindTitle, chosen.isEmpty() ? "любая" : chosen, by -> kind = Math.floorMod(kind + by, job.kinds.length));
            y += 21;
        }
        if (job.counts) {
            this.choice(g, y, "Сколько", NUMBERS[number] == 0 ? "сколько выйдет" : String.valueOf(NUMBERS[number]), by -> number = Math.floorMod(number + by, NUMBERS.length));
            y += 21;
        }
        if (job.placed) {
            this.choice(g, y, "Где", place == 0 ? "сам решит" : place == 1 ? "около меня" : "покажу в мире", by -> place = Math.floorMod(place + by, 3));
            y += 21;
        }
        if (!job.extraTitle.isEmpty()) {
            this.check(g, y, job.extraTitle);
        }
        if (job.ordinal() >= Job.HOME.ordinal() && !state.getStringOr("home", "").isEmpty()) {
            this.text(g, Language.tr("Наш дом") + ": " + state.getStringOr("home", ""), 164, y, 183, TEXT);
        }

        String why = why(job);
        if (why.isEmpty()) {
            this.button(g, 164, 184, 347, 202, job.placed && place == 2 ? "Показать место" : "Поручить", true, right -> this.send());
        } else {
            this.button(g, 164, 184, 347, 202, "Поручить", false, right -> {
            });
            if (this.over(164, 184, 347, 202)) {
                this.hint = Component.literal(Language.tr(why));
            }
            this.text(g, why, 164, 173, 183, RED);
        }
    }

    private static String why(Job one) {
        return why(one.action);
    }

    private static String why(String action) {
        ListTag orders = state.getListOrEmpty("orders");
        for (int i = 0; i < orders.size(); i++) {
            CompoundTag order = orders.getCompoundOrEmpty(i);
            if (order.getStringOr("id", "").equals(action)) {
                return order.getStringOr("why", "");
            }
        }
        return "";
    }

    private void send() {
        CompoundTag order = order(job.action);
        order.putInt("number", job.counts ? NUMBERS[number] : 0);
        order.putString("choice", job.kinds.length > 0 ? job.kinds[kind] : "");
        order.putString("text", extra ? job.extraWord : "");
        if (job.placed && place == 1) {
            order.putString("place", Moment.PLAYER);
        }
        if (job.placed && place == 2) {
            order.putString("place", Moment.LOOK);
            Minecraft.getInstance().player.closeContainer();
            PlacePicker.begin(order, job == Job.WOOD || job == Job.GATHER ? 12 : 0);
            return;
        }
        send(order);
        tab = Tab.NOW;
    }

    private static CompoundTag order(String action) {
        CompoundTag order = new CompoundTag();
        order.putString("action", action);
        return order;
    }

    private static void send(CompoundTag order) {
        Platform.get().sendToServer(new OrderPacket(order));
    }

    private void bag(GuiGraphics g) {
        this.box(g, LEFT, TOP, 182, 116);
        this.box(g, 188, TOP, RIGHT, 134);
        this.text(g, "У Бори", LEFT + 4, TOP + 4, 150, TITLE);
        this.text(g, "У тебя", 192, TOP + 4, 150, TITLE);
        ItemStack[] his = new ItemStack[Assistant.BAG];
        ListTag list = state.getListOrEmpty("bag");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompoundOrEmpty(i);
            int slot = one.getIntOr("slot", -1);
            if (slot >= 0 && slot < his.length && one.contains("item")) {
                his[slot] = Mc.parse(Minecraft.getInstance().level.registryAccess(), one.get("item")).orElse(ItemStack.EMPTY).copyWithCount(one.getIntOr("count", 1));
            }
        }
        int slots = state.getIntOr("slots", 0);
        for (int slot = 0; slot < his.length; slot++) {
            int cell = slot;
            this.cell(g, LEFT + 2 + slot % 9 * CELL, TOP + 17 + slot / 9 * CELL, his[slot] == null ? ItemStack.EMPTY : his[slot], slot < slots,
                right -> this.click(Assistant.GIVE_SLOT, cell, right));
        }
        Inventory mine = Minecraft.getInstance().player.getInventory();
        for (int i = 0; i < 36; i++) {
            int slot = i < 27 ? i + 9 : i - 27;
            this.cell(g, 190 + i % 9 * CELL, TOP + 17 + i / 9 * CELL + (i < 27 ? 0 : 4), mine.getItem(slot), true, right -> this.click(Assistant.TAKE_SLOT, slot, right));
        }

        this.button(g, LEFT, 120, 98, 137, "Отдай всё лишнее", true, right -> send(order("отдать_вещи")));
        this.button(g, 101, 120, 182, 137, "Сложи в сундук", why(Job.CHEST).isEmpty(), right -> send(order("отнести_в_сундук")));
        this.button(g, 190, 120, RIGHT, 137, "Разбери сундуки дома", why("разобрать_сундуки").isEmpty(), right -> send(order("разобрать_сундуки")));
        this.box(g, LEFT, 142, RIGHT, 172);
        this.lines(g, "Нажми на вещь Бори, и он её принесёт. Нажми на свою, и он её заберёт: спасибо скажет, а броню и инструмент примерит. Правой кнопкой — по одной.", LEFT + 5, 145, 326, 3, DIM);
        this.finds(g);
    }

    /** What he keeps in his own chests; the whole list is under the pointer. */
    private void finds(GuiGraphics g) {
        this.box(g, LEFT, 175, RIGHT, BOTTOM);
        ListTag finds = state.getListOrEmpty("finds");
        this.text(g, "Его сокровища", LEFT + 5, 179, 326, TITLE);
        List<String> all = new ArrayList<>();
        for (int i = 0; i < finds.size(); i++) {
            all.add(finds.getStringOr(i, ""));
        }
        if (all.isEmpty()) {
            this.lines(g, "Подари ему сундук: посмотри на сундук и скажи «Боря, это твой сундук».", LEFT + 5, 190, 326, 1, DIM);
            return;
        }
        this.text(g, String.join("; ", all.subList(0, Math.min(3, all.size()))) + (all.size() > 3 ? "…" : ""), LEFT + 5, 191, 326, TEXT);
        if (this.over(LEFT, 175, RIGHT, BOTTOM)) {
            this.hint = Component.literal(String.join("\n", all.subList(0, Math.min(14, all.size()))));
        }
    }

    private void click(String action, int slot, boolean right) {
        CompoundTag order = order(action);
        order.putInt("slot", slot);
        order.putInt("number", right ? 1 : 0);
        send(order);
    }

    private void cell(GuiGraphics g, int x, int y, ItemStack what, boolean open, Consumer<Boolean> act) {
        boolean over = open && this.over(x, y, x + CELL, y + CELL);
        Paint.fill(g, x, y, x + CELL, y + CELL, over ? GOLD : 0xFF4A3A20);
        Paint.fill(g, x + 1, y + 1, x + CELL - 1, y + CELL - 1, open ? 0xFF2A2013 : 0xFF120D06);
        if (!open && what.isEmpty()) {
            Paint.fill(g, x + 7, y + 8, x + 11, y + 10, 0xFF3A2C18);
            return;
        }
        if (!what.isEmpty()) {
            g.renderItem(what, x + 1, y + 1);
            g.renderItemDecorations(this.font, what, x + 1, y + 1);
            this.presses.add(new Press(x, y, x + CELL, y + CELL, act));
            if (this.over(x, y, x + CELL, y + CELL)) {
                this.hintThing = what;
            }
        }
    }

    private void memory(GuiGraphics g) {
        this.box(g, LEFT, TOP, RIGHT, BOTTOM);
        ListTag all = state.getListOrEmpty("memories");
        if (all.isEmpty()) {
            this.lines(g, "Пока ничего такого не запомнил. Скажи в чате: «Боря, запомни, я люблю дуб».", LEFT + 8, TOP + 10, 318, 4, DIM);
            return;
        }
        this.memoryOffset = Math.clamp(this.memoryOffset, 0, Math.max(0, all.size() - MEMORY_ROWS));
        for (int row = 0; row < MEMORY_ROWS && row + this.memoryOffset < all.size(); row++) {
            CompoundTag one = all.getCompoundOrEmpty(row + this.memoryOffset);
            int y = TOP + 3 + row * 24;
            Paint.fill(g, LEFT + 3, y, RIGHT - 4, y + 22, row % 2 == 0 ? 0x28FFD966 : 0x14FFD966);
            this.lines(g, one.getStringOr("text", ""), LEFT + 8, y + 2, 296, 2, TEXT);
            int id = one.getIntOr("id", 0);
            if (id == 0) {
                // What he lives with now: an agreement, a bet, his friend. It ends by itself.
                continue;
            }
            boolean over = this.over(RIGHT - 24, y + 3, RIGHT - 8, y + 19);
            Paint.fill(g, RIGHT - 24, y + 3, RIGHT - 8, y + 19, over ? RED : GOLD_DARK);
            Paint.fill(g, RIGHT - 23, y + 4, RIGHT - 9, y + 18, BLACK);
            Paint.drawCenteredString(g, this.font, "×", RIGHT - 16, y + 7, over ? RED : TEXT);
            if (over) {
                this.hint = Component.literal(Language.tr("Забыть это"));
            }
            this.presses.add(new Press(RIGHT - 24, y + 3, RIGHT - 8, y + 19, right -> {
                CompoundTag order = order("забыть");
                order.putInt("number", id);
                send(order);
            }));
        }
        if (all.size() > MEMORY_ROWS) {
            int high = BOTTOM - TOP - 4;
            int bar = Math.max(12, high * MEMORY_ROWS / all.size());
            int from = TOP + 2 + (high - bar) * this.memoryOffset / (all.size() - MEMORY_ROWS);
            Paint.fill(g, RIGHT - 3, from, RIGHT - 1, from + bar, GOLD);
        }
    }

    private void choice(GuiGraphics g, int y, String title, String value, Consumer<Integer> step) {
        this.text(g, title, 164, y + 5, 48, DIM);
        this.arrow(g, 214, y, "‹", right -> step.accept(-1));
        this.arrow(g, 331, y, "›", right -> step.accept(1));
        Paint.fill(g, 231, y, 330, y + 17, 0xFF4A3A20);
        Paint.fill(g, 232, y + 1, 329, y + 16, 0xFF2A2013);
        this.centred(g, value, 280, y + 5, 92, TEXT);
        this.presses.add(new Press(231, y, 330, y + 17, right -> step.accept(right ? -1 : 1)));
    }

    private void arrow(GuiGraphics g, int x, int y, String sign, Consumer<Boolean> act) {
        boolean over = this.over(x, y, x + 16, y + 17);
        Paint.fill(g, x, y, x + 16, y + 17, over ? GOLD : GOLD_DARK);
        Paint.fill(g, x + 1, y + 1, x + 15, y + 16, over ? BLACK_WARM : BLACK);
        Paint.drawCenteredString(g, this.font, sign, x + 8, y + 4, over ? TITLE : TEXT);
        this.presses.add(new Press(x, y, x + 16, y + 17, act));
    }

    private void check(GuiGraphics g, int y, String title) {
        boolean over = this.over(164, y, 347, y + 17);
        Paint.fill(g, 164, y + 2, 177, y + 15, over ? GOLD : GOLD_DARK);
        Paint.fill(g, 165, y + 3, 176, y + 14, 0xFF2A2013);
        if (extra) {
            Paint.fill(g, 167, y + 5, 174, y + 12, TITLE);
        }
        this.text(g, title, 183, y + 5, 164, over ? TITLE : TEXT);
        this.presses.add(new Press(164, y, 347, y + 17, right -> extra = !extra));
    }

    private void button(GuiGraphics g, int x1, int y1, int x2, int y2, String title, boolean may, Consumer<Boolean> act) {
        boolean over = may && this.over(x1, y1, x2, y2);
        Paint.fill(g, x1, y1, x2, y2, may ? over ? GOLD_LIGHT : GOLD : 0xFF4A3A20);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, over ? 0xFF4A3412 : BLACK_WARM);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y1 + 2, may ? 0x50FFE9A8 : 0x18FFE9A8);
        Paint.fill(g, x1 + 1, y2 - 2, x2 - 1, y2 - 1, 0x60000000);
        this.centred(g, title, (x1 + x2) / 2, (y1 + y2) / 2 - 4, x2 - x1 - 8, may ? over ? 0xFFFFFFFF : TITLE : OFF);
        if (may) {
            this.presses.add(new Press(x1, y1, x2, y2, act));
        }
    }

    private void box(GuiGraphics g, int x1, int y1, int x2, int y2) {
        Paint.fill(g, x1, y1, x2, y2, 0xFF5A4622);
        Paint.fill(g, x1, y1, x2 - 1, y2 - 1, 0xFF0B0803);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xE01B1409);
    }

    private void thing(GuiGraphics g, ItemStack what, int x, int y, float scale) {
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        g.renderItem(what, 0, 0);
        pose.popMatrix();
    }

    /** One line, squeezed when the translation is longer than the place for it. */
    private void text(GuiGraphics g, String russian, int x, int y, int room, int color) {
        String text = Language.tr(russian);
        float scale = Math.min(1.0F, (float)room / Math.max(1, this.font.width(text)));
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y + (1.0F - scale) * 4.0F);
        pose.scale(scale, scale);
        Paint.drawString(g, this.font, text, 0, 0, color, true);
        pose.popMatrix();
    }

    private void centred(GuiGraphics g, String russian, int middle, int y, int room, int color) {
        int width = Math.min(room, this.font.width(Language.tr(russian)));
        this.text(g, russian, middle - width / 2, y, room, color);
    }

    private void lines(GuiGraphics g, String russian, int x, int y, int room, int most, int color) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(Language.tr(russian)), room);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            Paint.drawString(g, this.font, lines.get(i), x, y + i * LINE, color, true);
        }
    }

    private boolean over(int x1, int y1, int x2, int y2) {
        return this.mx >= x1 && this.mx < x2 && this.my >= y1 && this.my < y2;
    }

    void tooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (!this.hintThing.isEmpty()) {
            g.setTooltipForNextFrame(this.font, this.hintThing, mouseX, mouseY);
        } else if (this.hint != null) {
            g.setTooltipForNextFrame(this.font, this.hint, mouseX, mouseY);
        } else if (tab == Tab.NOW && this.over(203, 62, 353, 104) && !state.getStringOr("why", "").isEmpty()) {
            g.setTooltipForNextFrame(this.font, Component.literal(Language.tr(state.getStringOr("why", ""))), mouseX, mouseY);
        }
    }

    boolean click(double x, double y, int button) {
        if (button != 0 && button != 1) {
            return false;
        }
        for (Press press : List.copyOf(this.presses)) {
            if (press.at(x, y)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                press.act().accept(button == 1);
                return true;
            }
        }
        return false;
    }

    boolean scroll(double amount) {
        if (tab == Tab.MEMORY) {
            this.memoryOffset -= (int)Math.signum(amount);
            return true;
        }
        if (tab == Tab.ORDERS && this.over(157, TOP, RIGHT, BOTTOM)) {
            for (Press press : List.copyOf(this.presses)) {
                // Only the values are 99 wide: the wheel turns the one under the pointer.
                if (press.x1() == 231 && press.at(this.mx, this.my)) {
                    press.act().accept(amount < 0.0);
                    return true;
                }
            }
        }
        return false;
    }
}
