package net.donila.friend.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.item.ModItems;
import net.donila.friend.life.BookOrder;
import net.donila.friend.platform.Platform;
import net.donila.friend.tablet.TabletOrder;
import net.donila.friend.tablet.TabletServer;
import net.donila.friend.tablet.TabletState;
import net.donila.friend.talk.Language;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;

/** The sheet of the tablet: which book the librarian is to sell, and how Borya gets on with it. */
@ClientOnly
public final class TabletScreen extends Screen {
    private static final int W = 300;
    private static final int H = 224;
    private static final int ROWS = 10;
    private static final int NEAR = 8;
    private static final int INK = 0xFF4A3B28;
    private static final int PALE = 0xFF8C7B5E;
    private static final int BLUE = 0xFF2F5597;
    private static final int RED = 0xFFB03A2E;
    private static final int GREEN = 0xFF3E7D32;
    private static final int OFF = 0xFFB9AB8B;
    private static CompoundTag state = new CompoundTag();
    /** The lectern the player has clicked with the tablet. */
    private static BlockPos lectern;
    private static String chosen = "";
    private static int level = 1;

    private final List<Press> presses = new ArrayList<>();
    private int offset;
    private double mx;
    private double my;

    private record Press(int x1, int y1, int x2, int y2, Runnable act) {
    }

    private TabletScreen() {
        super(Component.translatable("item.mcfriend.tablet"));
    }

    static void register() {
        Platform.get().events().useBlock((player, world, hand, hit) -> {
            if (!world.isClientSide() || !player.getItemInHand(hand).is(ModItems.TABLET) || !world.getBlockState(hit.getBlockPos()).is(Blocks.LECTERN)) {
                return InteractionResult.PASS;
            }
            lectern = hit.getBlockPos().immutable();
            Minecraft.getInstance().setScreen(new TabletScreen());
            return InteractionResult.FAIL;
        });
        Platform.get().events().useItem((player, world, hand) -> {
            if (!world.isClientSide() || !player.getItemInHand(hand).is(ModItems.TABLET)) {
                return InteractionResult.PASS;
            }
            finds(player);
            Minecraft.getInstance().setScreen(new TabletScreen());
            return InteractionResult.SUCCESS;
        });
        Platform.get().network().onClient(TabletState.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.data() != null) {
                String wrong = packet.data().contains("wrong") ? packet.data().getStringOr("wrong", "") : state.getStringOr("wrong", "");
                state = packet.data();
                state.putString("wrong", state.contains("order") ? "" : wrong);
            }
        }));
        Platform.get().client().playDisconnect((handler, client) -> {
            state = new CompoundTag();
            lectern = null;
        });
    }

    /** The lectern he was shown, or the nearest one. */
    private static void finds(Player player) {
        BlockPos at = player.blockPosition();
        if (lectern == null || !lectern.closerThan(at, 32.0) || !player.level().getBlockState(lectern).is(Blocks.LECTERN)) {
            lectern = BlockPos.betweenClosedStream(at.offset(-NEAR, -4, -NEAR), at.offset(NEAR, 4, NEAR)).filter(p -> player.level().getBlockState(p).is(Blocks.LECTERN))
                .map(BlockPos::immutable).min(Comparator.comparingDouble(at::distSqr)).orElse(null);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return Math.max(8, (this.height - H) / 2);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        this.presses.clear();
        this.mx = mouseX - this.left();
        this.my = mouseY - this.top();
        g.pose().pushMatrix();
        g.pose().translate(this.left(), this.top());
        Paint.fill(g, 0, 0, W, H, 0xFF3F2813);
        Paint.fill(g, 1, 1, W - 1, H - 1, 0xFF8A5E30);
        Paint.fill(g, 2, 2, W - 1, H - 1, 0xFF734C25);
        Paint.fill(g, 8, 10, W - 8, H - 7, 0xFFCFC19A);
        Paint.fill(g, 8, 10, W - 9, H - 8, 0xFFF3EAD0);
        Paint.fill(g, W / 2 - 32, -5, W / 2 + 32, 12, 0xFF5B5F66);
        Paint.fill(g, W / 2 - 31, -4, W / 2 + 31, 11, 0xFFA9AEB6);
        Paint.fill(g, W / 2 - 31, -4, W / 2 + 31, -2, 0xFFD9DDE3);
        Paint.fill(g, W / 2 - 10, 1, W / 2 + 10, 6, 0xFF7D828A);
        this.text(g, Language.tr("Книга у библиотекаря"), 16, 17, 266, BLUE);
        Paint.fill(g, 16, 28, W - 16, 29, 0xFFB9AB8B);

        this.books(g);
        Paint.fill(g, 140, 34, 141, 182, 0xFFD8CBA6);
        CompoundTag order = state.getCompoundOrEmpty("order");
        if (state.contains("order")) {
            this.work(g, order);
        } else {
            this.choice(g);
        }
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, delta);
    }

    private List<Holder<Enchantment>> all() {
        return TabletServer.spells(this.minecraft.level.registryAccess()).stream().sorted(Comparator.comparing(one -> one.value().description().getString())).toList();
    }

    private void books(GuiGraphics g) {
        List<Holder<Enchantment>> all = this.all();
        boolean works = state.contains("order");
        String marked = works ? state.getCompoundOrEmpty("order").getStringOr("spell", "") : chosen;
        this.offset = Math.clamp(this.offset, 0, Math.max(0, all.size() - ROWS));
        for (int row = 0; row < ROWS && row + this.offset < all.size(); row++) {
            Holder<Enchantment> one = all.get(row + this.offset);
            String id = one.getRegisteredName();
            int y = 34 + row * 15;
            boolean is = id.equals(marked);
            if (is || !works && this.over(14, y, 132, y + 14)) {
                Paint.fill(g, 14, y, 132, y + 14, is ? 0xFFE2D3A2 : 0xFFEBDFBC);
            }
            Paint.fill(g, 17, y + 3, 25, y + 11, INK);
            Paint.fill(g, 18, y + 4, 24, y + 10, 0xFFF3EAD0);
            if (is) {
                Paint.fill(g, 19, y + 5, 23, y + 9, GREEN);
            }
            this.text(g, one.value().description().getString(), 30, y + 3, 100, works && !is ? OFF : INK);
            if (!works) {
                this.presses.add(new Press(14, y, 132, y + 14, () -> {
                    chosen = id;
                    level = one.value().getMaxLevel();
                }));
            }
        }
        if (all.size() > ROWS) {
            int long1 = 150 * ROWS / all.size();
            int from = 34 + (150 - long1) * this.offset / (all.size() - ROWS);
            Paint.fill(g, 135, 34, 137, 184, 0xFFE2D6B4);
            Paint.fill(g, 135, from, 137, from + long1, PALE);
        }
    }

    private void choice(GuiGraphics g) {
        List<Holder<Enchantment>> all = this.all();
        Holder<Enchantment> book = all.stream().filter(one -> one.getRegisteredName().equals(chosen)).findFirst().orElse(null);
        String why = "";
        if (book == null) {
            this.lines(g, Language.tr("Выбери книгу слева. Боря встанет у кафедры и будет её ломать и ставить, пока житель не предложит такую."), 148, 36, 136, 8, INK);
            why = "Выбери книгу";
        } else {
            Enchantment spell = book.value();
            level = Math.clamp(level, spell.getMinLevel(), spell.getMaxLevel());
            this.text(g, Enchantment.getFullname(book, level).getString(), 148, 36, 136, BLUE);
            int count = spell.getMaxLevel() - spell.getMinLevel() + 1;
            for (int i = 0; i < count && count > 1; i++) {
                int n = spell.getMinLevel() + i;
                this.button(g, 148 + i * 24, 48, 169 + i * 24, 62, Component.translatable("enchantment.level." + n).getString(), true, n == level, () -> level = n);
            }
            double chance = BookOrder.chance(all.size(), spell.getMinLevel(), spell.getMaxLevel(), level);
            int[] price = BookOrder.price(level, book.is(EnchantmentTags.DOUBLE_TRADE_PRICE));
            this.text(g, String.format(Locale.ROOT, Language.tr("Выпадает примерно раз из %s"), Math.round(1.0 / chance)), 148, 68, 136, INK);
            this.text(g, String.format(Locale.ROOT, Language.tr("Цена: от %s до %s изумрудов"), price[0], price[1]), 148, 80, 136, INK);
            this.lines(g, Language.tr("Нужен житель без работы рядом с кафедрой. Другие рабочие места поблизости лучше убрать."), 148, 96, 136, 5, PALE);
        }
        if (lectern == null) {
            why = "Нажми планшетом на кафедру";
        } else if (!state.getBooleanOr("borya", false)) {
            why = "Бори рядом нет";
        }
        String wrong = state.getStringOr("wrong", "");
        this.lines(g, Language.tr(wrong.isEmpty() ? why.isEmpty() ? "Кафедра выбрана" : why : wrong), 148, 150, 136, 3, wrong.isEmpty() ? why.isEmpty() ? GREEN : PALE : RED);
        this.button(g, 148, 190, 284, 208, Language.tr("Пусть Боря ищет"), why.isEmpty(), false, () -> {
            CompoundTag order = order(TabletServer.START);
            order.putLong("lectern", lectern.asLong());
            order.putString("spell", chosen);
            order.putInt("level", level);
            Platform.get().sendToServer(new TabletOrder(order));
        });
    }

    private void work(GuiGraphics g, CompoundTag order) {
        boolean yours = order.getBooleanOr("yours", false);
        boolean found = order.contains("found");
        boolean paused = order.getBooleanOr("paused", false);
        this.text(g, this.name(order), 148, 36, 136, BLUE);
        this.text(g, String.format(Locale.ROOT, Language.tr("Попыток: %s"), order.getIntOr("tries", 0)), 148, 49, 136, INK);
        this.lines(g, Language.tr(order.getStringOr("status", "")), 148, 62, 136, 2, found ? GREEN : INK);
        if (found) {
            BookOrder.Offer offer = BookOrder.Offer.load(order.getCompoundOrEmpty("found"));
            this.text(g, String.format(Locale.ROOT, Language.tr("Цена: %s"), offer.price()), 148, 84, 136, INK);
            this.lines(g, Language.tr("Купи у жителя что-нибудь сразу: после первой сделки он уже не сменит товар."), 148, 98, 136, 5, PALE);
        } else if (paused) {
            this.lines(g, Language.tr(order.getStringOr("trouble", "")), 148, 84, 136, 5, RED);
        } else {
            ListTag seen = order.getListOrEmpty("seen");
            this.text(g, Language.tr(seen.isEmpty() ? "" : "Уже предлагали"), 148, 88, 136, PALE);
            for (int i = 0; i < seen.size(); i++) {
                CompoundTag one = seen.getCompoundOrEmpty(i);
                this.text(g, this.name(one) + " — " + one.getIntOr("price", 0), 148, 100 + i * 11, 136, INK);
            }
        }
        if (found || paused) {
            this.button(g, 14, 190, 140, 208, Language.tr(found ? "Искать дальше" : "Продолжить"), yours, false, () -> Platform.get().sendToServer(new TabletOrder(order(found ? TabletServer.NEXT : TabletServer.RESUME))));
        }
        this.button(g, 148, 190, 284, 208, Language.tr(found ? "Готово" : "Больше не искать"), yours, false, () -> Platform.get().sendToServer(new TabletOrder(order(TabletServer.CANCEL))));
    }

    private String name(CompoundTag one) {
        String id = one.getStringOr("spell", "");
        return this.all().stream().filter(book -> book.getRegisteredName().equals(id)).findFirst().map(book -> Enchantment.getFullname(book, one.getIntOr("level", 1)).getString()).orElse(id);
    }

    private static CompoundTag order(String action) {
        CompoundTag order = new CompoundTag();
        order.putString("action", action);
        return order;
    }

    private void button(GuiGraphics g, int x1, int y1, int x2, int y2, String title, boolean may, boolean chosen, Runnable act) {
        boolean over = may && this.over(x1, y1, x2, y2);
        Paint.fill(g, x1, y1, x2, y2, may ? INK : OFF);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, chosen ? 0xFFD7C38A : over ? 0xFFFFF8E2 : 0xFFEADFBD);
        int room = x2 - x1 - 6;
        this.text(g, title, (x1 + x2 - Math.min(room, this.font.width(title))) / 2, (y1 + y2) / 2 - 4, room, may ? INK : OFF);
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
        Paint.drawString(g, this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void lines(GuiGraphics g, String text, int x, int y, int room, int most, int color) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), room);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            Paint.drawString(g, this.font, lines.get(i), x, y + i * 10, color, false);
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
