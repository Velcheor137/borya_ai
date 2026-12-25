package net.donila.friend.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.donila.friend.craft.Recipes;
import net.donila.friend.item.ModItems;
import net.donila.friend.life.Farm;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.donila.friend.talk.Language;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.FarmOrders;
import net.donila.friend.tape.TapeOrder;
import net.donila.friend.tape.TapeServer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The window of the tape: the parts of the figure on the left, their sizes or the work of Borya on the right. */
@ClientOnly
public final class TapeScreen extends Screen {
    private static final int W = 312;
    private static final int H = 230;
    private static final int ROWS = 8;
    private static final int GOLD = 0xFFC9A24A;
    private static final int GOLD_DARK = 0xFF6B5326;
    private static final int TITLE = 0xFFFFD966;
    private static final int TEXT = 0xFFE6D7B8;
    private static final int DIM = 0xFF9C8A66;
    private static final int OFF = 0xFF6F6148;
    private static final int RED = 0xFFE08A6A;
    private static final int GREEN = 0xFFA8D67A;
    private static final Direction[] SIDES = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final String[] SIDE_NAMES = {"Вверх", "Вниз", "Север", "Юг", "Запад", "Восток"};
    private static final ItemStack[] TOOLS = {new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_AXE)};

    private final List<Press> presses = new ArrayList<>();
    private int offset;
    private boolean sure;
    /** The right side shows the blocks to choose from. */
    private boolean picks;
    private double mx;
    private double my;
    private Component hint;

    private record Press(int x1, int y1, int x2, int y2, Runnable act) {
    }

    public TapeScreen() {
        super(Component.translatable("item.mcfriend.tape_measure"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return Math.max(2, (this.height - H) / 2);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        this.presses.clear();
        this.hint = null;
        this.mx = mouseX - this.left();
        this.my = mouseY - this.top();
        g.pose().pushMatrix();
        g.pose().translate(this.left(), this.top());

        Paint.fill(g, 0, 0, W, H, GOLD);
        Paint.fill(g, 1, 1, W - 1, H - 1, 0xFF1B1409);
        for (int[] corner : new int[][] {{0, 0}, {W - 4, 0}, {0, H - 4}, {W - 4, H - 4}}) {
            Paint.fill(g, corner[0], corner[1], corner[0] + 4, corner[1] + 4, 0xFFFFE9A8);
        }
        TapeMarks.ruler(g, this.font, 2, 2, W - 2, true);
        g.pose().pushMatrix();
        g.pose().translate(9.0F, 18.0F);
        g.pose().scale(1.5F, 1.5F);
        g.renderItem(new ItemStack(ModItems.TAPE), 0, 0);
        g.pose().popMatrix();
        this.text(g, this.title.getString(), 40, 21, 120, TITLE);
        this.text(g, Language.tr(TapeMarks.farm ? "Своя ферма Бори: место для неё и что он там делает" : "Выдели место, и Боря его выкопает или застроит"), 40, 32, 262, DIM);
        this.tab(g, 180, 239, "Участок", false);
        this.tab(g, 243, W - 9, "Ферма", true);

        CompoundTag state = TapeMarks.state;
        if (TapeMarks.farm) {
            this.farm(g, state);
        } else {
            this.area(g, state);
        }
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, delta);
        if (this.hint != null) {
            g.setTooltipForNextFrame(this.font, this.hint, mouseX, mouseY);
        }
    }

    private void tab(GuiGraphics g, int x1, int x2, String title, boolean farm) {
        this.choice(g, x1, 17, x2, 30, title, TapeMarks.farm == farm, () -> {
            TapeMarks.farm = farm;
            this.sure = false;
        });
    }

    private void area(GuiGraphics g, CompoundTag state) {
        List<Area.Part> work = TapeMarks.work();
        this.list(g, work.isEmpty() ? TapeMarks.parts : work, work.isEmpty());
        this.box(g, 142, 46, W - 9, 178);
        if (work.isEmpty()) {
            this.modes(g);
            this.sizes(g, state);
        } else {
            this.work(g, state);
        }
    }

    private void farm(GuiGraphics g, CompoundTag state) {
        if (!state.contains("farm")) {
            this.list(g, TapeMarks.parts, true);
            this.box(g, 142, 46, W - 9, 178);
            this.place(g, state);
            return;
        }
        CompoundTag farm = state.getCompoundOrEmpty("farm");
        this.box(g, 9, 46, 137, 178);
        this.box(g, 142, 46, W - 9, 178);

        this.text(g, Language.tr("Что растёт"), 14, 50, 118, TITLE);
        ListTag crops = farm.getListOrEmpty("crops");
        if (crops.isEmpty()) {
            this.lines(g, Language.tr("Пока ничего не посажено"), 14, 66, 118, 3, DIM);
        }
        for (int i = 0; i < Math.min(5, crops.size()); i++) {
            CompoundTag crop = crops.getCompoundOrEmpty(i);
            int y = 63 + i * 20;
            ItemStack seed = new ItemStack(Recipes.item(crop.getStringOr("item", "")));
            g.renderItem(seed, 13, y);
            this.text(g, seed.getHoverName().getString(), 33, y, 100, TEXT);
            this.text(g, String.format(Locale.ROOT, Language.tr("Созрело: %s из %s"), crop.getIntOr("ripe", 0), crop.getIntOr("all", 0)), 33, y + 9, 100, DIM);
        }
        this.text(g, String.format(Locale.ROOT, Language.tr("Засеяно грядок: %s"), farm.getIntOr("sown", 0)), 14, 166, 118, DIM);

        boolean paused = farm.getBooleanOr("paused", false);
        int sections = farm.getIntOr("sections", 1);
        this.text(g, sections > 1 ? String.format(Locale.ROOT, Language.tr("Участков на ферме: %s из %s"), sections, Farm.MOST)
            : farm.contains("wide") ? String.format(Locale.ROOT, Language.tr("Ферма %s на %s"), farm.getIntOr("wide", 0), farm.getIntOr("deep", 0))
            : String.format(Locale.ROOT, Language.tr("Размер фермы: %s из %s"), farm.getIntOr("stage", 1), Farm.STAGES), 148, 50, 150, TITLE);
        this.text(g, Language.tr(farm.getStringOr("status", "")), 148, 63, 150, farm.getBooleanOr("busy", false) ? GREEN : paused ? DIM : TEXT);
        String lacks = farm.getStringOr("lacks", "");
        if (!lacks.isEmpty()) {
            String all = Arrays.stream(lacks.split(Farm.AND)).map(Language::tr).collect(Collectors.joining(Farm.AND));
            this.lines(g, Language.tr("Не хватает") + ": " + all, 148, 77, 150, 4, RED);
        }
        ListTag did = farm.getListOrEmpty("did");
        if (!did.isEmpty()) {
            this.text(g, Language.tr("Последние дела"), 148, 124, 150, TITLE);
        }
        for (int i = 0; i < did.size(); i++) {
            CompoundTag one = did.getCompoundOrEmpty(i);
            int times = one.getIntOr("times", 1);
            this.text(g, Language.tr(one.getStringOr("what", "")) + (times > 1 ? " ×" + times : ""), 148, 136 + i * 11, 150, i == 0 ? TEXT : DIM);
        }

        int compost = farm.getIntOr("compost", -1);
        this.cell(g, 9, 182, new ItemStack(Items.COMPOSTER), false);
        this.text(g, compost < 0 ? Language.tr("Лишние семена пойдут в компостницу, на костную муку") : String.format(Locale.ROOT, Language.tr("Компостница заполнена: %s из 8"), compost), 34, 188, 268, compost < 0 ? DIM : TEXT);

        boolean yours = farm.getBooleanOr("yours", false);
        this.button(g, 9, 206, 93, 223, Language.tr(paused ? "Продолжить" : "Пауза"), yours, () -> send(paused ? FarmOrders.RESUME : FarmOrders.PAUSE));
        String why = why(state);
        this.button(g, 97, 206, 199, 223, Language.tr(why.isEmpty() ? "Расширить ферму" : "Выделить ещё"), true, () -> {
            if (why.isEmpty()) {
                this.gives();
            } else {
                TapeMarks.parts.clear();
                TapeMarks.begin();
                this.minecraft.setScreen(null);
            }
        });
        this.button(g, 203, 206, W - 9, 223, Language.tr(this.sure ? "Точно бросить?" : "Бросить ферму"), yours, () -> {
            if (this.sure) {
                send(FarmOrders.GONE);
            }
            this.sure = !this.sure;
        });
        if (!yours && (this.over(9, 206, 93, 223) || this.over(203, 206, W - 9, 223))) {
            this.hint = Component.literal(Language.tr("Это решает хозяин мира"));
        }
    }

    /** He has no farm yet: the player measures a place for it. */
    private void place(GuiGraphics g, CompoundTag state) {
        this.lines(g, Language.tr("Выдели ровную землю, хотя бы 7 на 7. Боря сам найдёт воду, разольёт её посередине, вскопает грядки и поставит забор. На участке 11 на 11 ферма вырастет до конца."), 148, 52, 150, 12, TEXT);
        String why = why(state);
        if (!why.isEmpty()) {
            this.text(g, Language.tr(why), 14, 188, 288, TITLE);
        }
        this.button(g, 9, 206, 104, 223, Language.tr("Выделить"), true, () -> {
            TapeMarks.begin();
            this.minecraft.setScreen(null);
        });
        this.button(g, 108, 206, 176, 223, Language.tr("Очистить"), !TapeMarks.parts.isEmpty(), TapeMarks.parts::clear);
        this.button(g, 180, 206, W - 9, 223, Language.tr("Отдать под ферму"), why.isEmpty(), this::gives);
    }

    /** Why the marked place cannot be given to the farm, in Russian, or an empty string. */
    private static String why(CompoundTag state) {
        String why = Area.wrong(TapeMarks.parts);
        if (!why.isEmpty()) {
            return why;
        }
        Area.Part part = TapeMarks.parts.get(Math.min(TapeMarks.active, TapeMarks.parts.size() - 1));
        // Beside the farm he takes a narrow strip too.
        return !state.contains("farm") && Math.min(part.size(Direction.Axis.X), part.size(Direction.Axis.Z)) < FarmOrders.SMALLEST ? "Нужно место хотя бы 7 на 7"
            : !state.getBooleanOr("borya", false) ? "Бори рядом нет" : !state.getBooleanOr("able", false) ? "Нужны навыки огорода" : "";
    }

    private void gives() {
        CompoundTag order = order(FarmOrders.START);
        order.putIntArray("parts", new Area(List.of(TapeMarks.parts.get(Math.min(TapeMarks.active, TapeMarks.parts.size() - 1)))).save());
        Platform.get().sendToServer(new TapeOrder(order));
    }

    private void list(GuiGraphics g, List<Area.Part> parts, boolean edits) {
        this.box(g, 9, 46, 137, 178);
        this.text(g, Language.tr(edits ? "Части участка" : "Участок в работе"), 14, 50, 118, TITLE);
        this.offset = Math.clamp(this.offset, 0, Math.max(0, parts.size() - ROWS));
        if (parts.isEmpty()) {
            this.lines(g, Language.tr("Пока пусто. Нажми «Выделить», потом два угла прямоугольника. Из нескольких частей выйдет любая фигура."), 14, 66, 118, 9, DIM);
        }
        for (int row = 0; row < ROWS && row + this.offset < parts.size(); row++) {
            int index = row + this.offset;
            int y = 62 + row * 14;
            boolean chosen = edits && index == TapeMarks.active;
            boolean over = edits && this.over(10, y, 122, y + 13);
            Paint.fill(g, 11, y, 135, y + 13, chosen ? 0xFF4A3412 : over ? 0x40FFD966 : 0x18FFD966);
            if (chosen) {
                Paint.fill(g, 11, y, 13, y + 13, GOLD);
            }
            this.text(g, index + 1 + ".  " + TapeMarks.size(parts.get(index)), 17, y + 3, 100, chosen ? TITLE : TEXT);
            if (edits) {
                boolean cross = this.over(122, y, 135, y + 13);
                Paint.drawCenteredString(g, this.font, "×", 128, y + 3, cross ? RED : DIM);
                this.presses.add(new Press(122, y, 135, y + 13, () -> TapeMarks.remove(index)));
                this.presses.add(new Press(10, y, 122, y + 13, () -> TapeMarks.active = index));
            }
        }
    }

    /** To dig or to fill, and the cell for the block. */
    private void modes(GuiGraphics g) {
        this.mode(g, 9, 54, "Выкопать", false, false, false);
        this.mode(g, 56, 101, "Застроить", true, false, false);
        this.mode(g, 103, 148, "Заменить", true, true, false);
        this.mode(g, 256, W - 9, "Образец", false, false, true);
        if (!TapeMarks.fills) {
            this.text(g, Language.tr(TapeMarks.samples ? "Запомнит и построит такой же" : "Добычу отнесёт в сундук"), 154, 188, 98, DIM);
            return;
        }
        this.cell(g, 156, 182, TapeMarks.block, true);
        this.text(g, TapeMarks.block.isEmpty() ? Language.tr("Положи сюда блок") : TapeMarks.block.getHoverName().getString(), 180, 187, 72, TapeMarks.block.isEmpty() ? TITLE : TEXT);
        this.presses.add(new Press(156, 182, 253, 202, () -> this.picks = !this.picks));
        if (this.over(156, 182, 176, 202)) {
            this.hint = Component.literal(Language.tr("Образец: из этого блока Боря будет строить. Сам блок останется у тебя"));
        }
    }

    private void mode(GuiGraphics g, int x1, int x2, String title, boolean fills, boolean swaps, boolean samples) {
        this.choice(g, x1, 182, x2, 202, title, TapeMarks.fills == fills && TapeMarks.swaps == swaps && TapeMarks.samples == samples, () -> {
            TapeMarks.fills = fills;
            TapeMarks.swaps = swaps;
            TapeMarks.samples = samples;
            this.picks = fills && TapeMarks.block.isEmpty();
        });
    }

    /** One of several buttons of which one is pressed in. */
    private void choice(GuiGraphics g, int x1, int y1, int x2, int y2, String title, boolean chosen, Runnable act) {
        Paint.fill(g, x1, y1, x2, y2, chosen ? 0xFFFFE9A8 : GOLD_DARK);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, chosen ? 0xFF4A3412 : this.over(x1, y1, x2, y2) ? 0xFF35260F : 0xFF1F170A);
        String name = Language.tr(title);
        int room = x2 - x1 - 8;
        this.text(g, name, (x1 + x2 - Math.min(room, this.font.width(name))) / 2, (y1 + y2) / 2 - 4, room, chosen ? TITLE : DIM);
        this.presses.add(new Press(x1, y1, x2, y2, act));
    }

    private void cell(GuiGraphics g, int x, int y, ItemStack stack, boolean active) {
        boolean over = active && this.over(x, y, x + 20, y + 20);
        Paint.fill(g, x, y, x + 20, y + 20, over ? 0xFFFFE9A8 : GOLD);
        Paint.fill(g, x + 1, y + 1, x + 19, y + 19, 0xFF0B0803);
        Paint.fill(g, x + 2, y + 2, x + 19, y + 19, 0xFF2A2013);
        if (!stack.isEmpty()) {
            g.renderItem(stack, x + 2, y + 2);
        }
    }

    /** Blocks from the player's own things that are good for building. */
    private void blocks(GuiGraphics g) {
        Map<Item, Integer> all = new LinkedHashMap<>();
        for (int slot = 0; slot < this.minecraft.player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = this.minecraft.player.getInventory().getItem(slot);
            if (Clearing.fits(stack)) {
                all.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        this.text(g, Language.tr("Из чего строить"), 148, 50, 150, TITLE);
        if (all.isEmpty()) {
            this.lines(g, Language.tr("В инвентаре нет подходящих блоков. Нужны целые кубы: камень, доски, земля. Песок и гравий осыпаются."), 148, 66, 150, 9, TEXT);
            return;
        }
        int n = 0;
        for (Map.Entry<Item, Integer> one : all.entrySet()) {
            int x = 149 + n % 7 * 21;
            int y = 63 + n / 7 * 21;
            if (n++ >= 35) {
                break;
            }
            ItemStack stack = new ItemStack(one.getKey(), one.getValue());
            this.cell(g, x, y, stack, true);
            g.renderItemDecorations(this.font, stack, x + 2, y + 2);
            this.presses.add(new Press(x, y, x + 20, y + 20, () -> {
                TapeMarks.block = stack.copyWithCount(1);
                this.picks = false;
            }));
            if (this.over(x, y, x + 20, y + 20)) {
                this.hint = stack.getHoverName();
            }
        }
    }

    private void sizes(GuiGraphics g, CompoundTag state) {
        String why = Area.wrong(TapeMarks.parts);
        if (why.isEmpty() && TapeMarks.fills && TapeMarks.block.isEmpty()) {
            why = "Положи блок в ячейку";
        }
        if (TapeMarks.fills && this.picks) {
            this.blocks(g);
        } else if (TapeMarks.active < TapeMarks.parts.size()) {
            Area.Part part = TapeMarks.parts.get(TapeMarks.active);
            this.text(g, TapeMarks.size(part), 148, 50, 90, TITLE);
            this.text(g, Language.tr("блоков") + ": " + part.volume(), 232, 50, 66, DIM);
            for (int i = 0; i < SIDES.length; i++) {
                Direction side = SIDES[i];
                int y = 64 + i * 15;
                this.text(g, Language.tr(SIDE_NAMES[i]), 148, y + 3, 70, TEXT);
                this.button(g, 222, y, 256, y + 13, "−", true, () -> TapeMarks.grow(side, -1));
                this.button(g, 262, y, 296, y + 13, "+", true, () -> TapeMarks.grow(side, 1));
            }
            this.tools(g, state, 157);
        } else {
            this.lines(g, Language.tr(TapeMarks.samples
                ? "Выдели готовый домик целиком. Боря запомнит каждый блок, а потом посмотри на новое место и скажи: «Боря, построй такой же»."
                : TapeMarks.swaps ? "Боря поменяет все блоки участка на выбранный, по одному, чтобы не осталось дыр. Сундуки и печи не тронет."
                : TapeMarks.fills
                ? "Боря строит снизу вверх из одного блока. Блоки берёт из своей сумки и из сундука не дальше 5 блоков от участка, кончатся — попросит. Что уже стоит, останется."
                : "Боря копает сверху вниз. Инструмент берёт из дома или из сундука рядом. Сундуки и печи не тронет, у воды и лавы не копает."), 148, 52, 150, 9, TEXT);
        }

        if (why.isEmpty() && !state.getBooleanOr("borya", false)) {
            why = "Бори рядом нет";
        }
        this.button(g, 9, 206, 104, 223, Language.tr("Выделить"), true, () -> {
            TapeMarks.begin();
            this.minecraft.setScreen(null);
        });
        this.button(g, 108, 206, 176, 223, Language.tr("Очистить"), !TapeMarks.parts.isEmpty(), TapeMarks.parts::clear);
        this.button(g, 180, 206, W - 9, 223, Language.tr(TapeMarks.samples ? "Запомнить образец" : "Поручить Боре"), why.isEmpty(), () -> {
            CompoundTag order = order(TapeMarks.samples ? TapeServer.SAMPLE : TapeMarks.swaps ? TapeServer.SWAP : TapeServer.START);
            order.putIntArray("parts", new Area(TapeMarks.parts).save());
            if (TapeMarks.fills) {
                order.putString("fill", BuiltInRegistries.ITEM.getKey(TapeMarks.block.getItem()).toString());
            }
            Platform.get().sendToServer(new TapeOrder(order));
        });
        if (!why.isEmpty() && this.over(180, 206, W - 9, 223)) {
            this.hint = Component.literal(Language.tr(why));
        }
    }

    private void work(GuiGraphics g, CompoundTag state) {
        int total = Math.max(1, state.getIntOr("total", 1));
        int dug = Math.min(total, state.getIntOr("dug", 0));
        boolean yours = state.getBooleanOr("yours", false);
        boolean paused = state.getBooleanOr("paused", false);
        String status = state.getStringOr("status", "");
        ItemStack fill = state.contains("fill") ? Mc.parse(this.minecraft.level.registryAccess(), state.get("fill")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        boolean builds = !fill.isEmpty();
        this.text(g, Language.tr(status), 148, 51, 150, status.equals("Копает") || status.equals("Строит") ? GREEN : paused ? DIM : TITLE);

        // The tape comes out of its case as the work goes on.
        Paint.fill(g, 148, 65, 298, 79, GOLD_DARK);
        Paint.fill(g, 149, 66, 297, 78, 0xFF0E0A05);
        int to = 149 + 148 * dug / total;
        if (to > 152) {
            g.enableScissor(149, 66, to, 78);
            TapeMarks.ruler(g, this.font, 149, 65, 299, true);
            g.disableScissor();
            Paint.fill(g, to - 2, 65, to, 81, 0xFFD8D8D8);
        }
        this.text(g, String.format(Locale.ROOT, Language.tr("%s из %s"), dug, total), 148, 84, 100, TEXT);
        String percent = 100L * dug / total + "%";
        Paint.drawString(g, this.font, percent, 298 - this.font.width(percent), 84, TITLE, true);

        int y = 98;
        int minutes = state.getIntOr("minutes", 0);
        if (minutes > 0) {
            this.text(g, String.format(Locale.ROOT, Language.tr("Осталось около %s мин"), minutes), 148, y, 150, DIM);
            y += 11;
        }
        if (state.getIntOr("kept", 0) > 0) {
            this.text(g, String.format(Locale.ROOT, Language.tr("Не тронет: %s"), state.getIntOr("kept", 0)), 148, y, 150, DIM);
            if (this.over(148, y, 298, y + 10)) {
                this.hint = Component.literal(Language.tr("Блоки с вещами внутри и те, что рядом с водой или лавой"));
            }
            y += 11;
        }
        if (state.getIntOr("left", 0) > 0) {
            this.text(g, String.format(Locale.ROOT, Language.tr("Не смог достать: %s"), state.getIntOr("left", 0)), 148, y, 150, RED);
            y += 11;
        }
        if (builds) {
            int have = state.getIntOr("have", 0);
            this.text(g, String.format(Locale.ROOT, Language.tr("Нужно ещё блоков: %s"), Math.max(0, total - dug)), 148, y, 150, DIM);
            this.text(g, String.format(Locale.ROOT, Language.tr("У Бори: %s"), have), 172, 161, 126, have > 0 ? TEXT : RED);
            this.cell(g, 148, 155, fill, false);
            if (this.over(148, 155, 168, 175)) {
                this.hint = fill.getHoverName();
            }
        } else {
            this.tools(g, state, 157);
        }
        if (state.getIntOr("queue", 0) > 0) {
            this.text(g, String.format(Locale.ROOT, Language.tr("В очереди ещё участков: %s"), state.getIntOr("queue", 0)), 148, y + (builds ? 11 : 0), 150, DIM);
        }
        boolean chest = state.getBooleanOr("chest", false);
        this.cell(g, 9, 182, new ItemStack(Items.CHEST), false);
        this.text(g, Language.tr(builds ? chest ? "Блоки есть в сундуке рядом" : "Блоки можно положить в сундук рядом, до 5 блоков"
            : chest ? "Добычу носит в сундук рядом" : state.getBooleanOr("home", false) ? "Добычу отнесёт домой, сундук при нужде сделает сам" : "Поставь сундук рядом, до 5 блоков: туда пойдёт добыча"), 34, 188, 268, chest ? TEXT : DIM);

        this.button(g, 9, 206, 155, 223, Language.tr(paused ? "Продолжить" : "Пауза"), yours, () -> send(paused ? TapeServer.RESUME : TapeServer.PAUSE));
        this.button(g, 159, 206, W - 9, 223, Language.tr(this.sure ? "Точно бросить?" : "Бросить участок"), yours, () -> {
            if (this.sure) {
                send(TapeServer.CANCEL);
            }
            this.sure = !this.sure;
        });
        if (!yours && this.over(9, 206, W - 9, 223)) {
            this.hint = Component.literal(Language.tr("Этот участок поручил другой игрок"));
        }
    }

    private void tools(GuiGraphics g, CompoundTag state, int y) {
        ListTag tools = state.getListOrEmpty("tools");
        this.text(g, Language.tr("Инструменты Бори"), 148, y + 5, 84, DIM);
        for (int i = 0; i < TOOLS.length; i++) {
            int x = 238 + i * 21;
            CompoundTag one = tools.getCompoundOrEmpty(i);
            ItemStack tool = one.contains("item") ? Mc.parse(this.minecraft.level.registryAccess(), one.get("item")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
            Paint.fill(g, x, y, x + 18, y + 18, tool.isEmpty() ? 0xFF7A4030 : GOLD_DARK);
            Paint.fill(g, x + 1, y + 1, x + 17, y + 17, 0xFF2A2013);
            g.renderItem(tool.isEmpty() ? TOOLS[i] : tool, x + 1, y + 1);
            if (tool.isEmpty()) {
                Paint.fill(g, x + 1, y + 1, x + 17, y + 17, 0xC0201408);
            } else {
                g.renderItemDecorations(this.font, tool, x + 1, y + 1);
            }
            if (this.over(x, y, x + 18, y + 18)) {
                this.hint = tool.isEmpty() ? Component.literal(Language.tr("Такого инструмента у него нет")) : tool.getHoverName();
            }
        }
    }

    private static CompoundTag order(String action) {
        CompoundTag order = new CompoundTag();
        order.putString("action", action);
        return order;
    }

    private static void send(String action) {
        Platform.get().sendToServer(new TapeOrder(order(action)));
    }

    private void box(GuiGraphics g, int x1, int y1, int x2, int y2) {
        Paint.fill(g, x1, y1, x2, y2, 0xFF5A4622);
        Paint.fill(g, x1, y1, x2 - 1, y2 - 1, 0xFF0B0803);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xFF231A0C);
    }

    private void button(GuiGraphics g, int x1, int y1, int x2, int y2, String title, boolean may, Runnable act) {
        boolean over = may && this.over(x1, y1, x2, y2);
        Paint.fill(g, x1, y1, x2, y2, may ? over ? 0xFFFFE9A8 : GOLD : 0xFF4A3A20);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, over ? 0xFF4A3412 : 0xFF2B1E0E);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y1 + 2, may ? 0x50FFE9A8 : 0x18FFE9A8);
        int room = x2 - x1 - 8;
        this.text(g, title, (x1 + x2 - Math.min(room, this.font.width(title))) / 2, (y1 + y2) / 2 - 4, room, may ? over ? 0xFFFFFFFF : TITLE : OFF);
        if (may) {
            this.presses.add(new Press(x1, y1, x2, y2, act));
        }
    }

    /** One line, squeezed when the translation is longer than the place for it. */
    private void text(GuiGraphics g, String text, int x, int y, int room, int color) {
        float scale = Math.min(1.0F, (float)room / Math.max(1, this.font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1.0F - scale) * 4.0F);
        g.pose().scale(scale, scale);
        Paint.drawString(g, this.font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }

    private void lines(GuiGraphics g, String text, int x, int y, int room, int most, int color) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), room);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            Paint.drawString(g, this.font, lines.get(i), x, y + i * 10, color, true);
        }
    }

    private boolean over(int x1, int y1, int x2, int y2) {
        return this.mx >= x1 && this.mx < x2 && this.my >= y1 && this.my < y2;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        double x = event.x() - this.left();
        double y = event.y() - this.top();
        for (Press press : List.copyOf(this.presses)) {
            if (event.button() == 0 && x >= press.x1 && x < press.x2 && y >= press.y1 && y < press.y2) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                press.act.run();
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double amount) {
        this.offset -= (int)Math.signum(amount);
        return true;
    }
}
