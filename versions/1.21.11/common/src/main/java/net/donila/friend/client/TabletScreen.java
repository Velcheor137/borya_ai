package net.donila.friend.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.item.ModItems;
import net.donila.friend.platform.Platform;
import net.donila.friend.tablet.TabletState;
import net.donila.friend.talk.Language;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The board of the tablet with its bookmarks; what is written on the sheet belongs to the page. */
@ClientOnly
public final class TabletScreen extends Screen {
    private static final int W = 312;
    private static final int H = 226;
    /** The part of the sheet a page may write on. */
    static final int LEFT = 40;
    static final int RIGHT = 296;
    static final int TOP = 33;
    static final int BOTTOM = 213;
    static final int INK = 0xFF4A3B28;
    static final int PALE = 0xFF8C7B5E;
    static final int BLUE = 0xFF2F5597;
    static final int RED = 0xFFB03A2E;
    static final int GREEN = 0xFF3E7D32;
    static final int OFF = 0xFFB9AB8B;
    static final int LINE = 0xFFD8CBA6;
    private static final int PAPER = 0xFFF3EAD0;
    private static final int NEAR = 8;
    static CompoundTag state = new CompoundTag();
    /** The lectern the player has clicked with the tablet. */
    static BlockPos lectern;
    /** Every page has its bookmark on the left, from the top down. */
    private static final List<Page> PAGES = List.of(new TabletBooks());
    private static Page page = PAGES.getFirst();

    private final List<Press> presses = new ArrayList<>();
    private EditBox search;
    private DoubleConsumer slides;
    private int slideFrom;
    private int slideTo;
    private double mx;
    private double my;

    interface Page {
        Item icon();

        String title();

        void draw(GuiGraphics g, TabletScreen on);

        void scrolled(TabletScreen on, int down);
    }

    /** @param slide where along the strip it was pressed, from 0 to 1 */
    private record Press(int x1, int y1, int x2, int y2, Runnable act, DoubleConsumer slide) {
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
    protected void init() {
        String typed = this.search == null ? "" : this.search.getValue();
        this.search = new EditBox(this.font, this.left() + LEFT + 4, this.top() + TOP + 3, 98, 10, Component.literal(Language.tr("Найти книгу")));
        this.search.setBordered(false);
        this.search.setTextShadow(false);
        this.search.setTextColor(INK);
        this.search.setHint(Component.literal(Language.tr("Найти книгу")).withColor(PALE));
        this.search.setValue(typed);
        this.addRenderableWidget(this.search);
    }

    /** The page wants the line for searching, in the upper left corner of the sheet. @return what is typed there */
    String searches(GuiGraphics g) {
        this.search.setVisible(true);
        this.box(g, LEFT, TOP, LEFT + 108, TOP + 14, 0xFFFFF8E2, OFF);
        return this.search.getValue();
    }

    Minecraft game() {
        return this.minecraft;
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
        this.search.setVisible(false);
        this.mx = mouseX - this.left();
        this.my = mouseY - this.top();
        g.pose().pushMatrix();
        g.pose().translate(this.left(), this.top());
        Paint.together(g, () -> {
            Paint.fill(g, 0, 0, W, H, 0xFF3F2813);
            Paint.fill(g, 1, 1, W - 1, H - 1, 0xFF8A5E30);
            Paint.fill(g, 2, 2, W - 1, H - 1, 0xFF734C25);
            for (int y = 9; y < H - 6; y += 13) {
                Paint.fill(g, 2 + y * 7 % 11, y, 22 + y * 5 % 9, y + 1, 0xFF67431F);
                Paint.fill(g, 2, H - 5, W - 2, H - 4, 0xFF67431F);
            }
        });
        for (int i = 0; i < PAGES.size(); i++) {
            this.bookmark(g, PAGES.get(i), 24 + i * 28);
        }
        Paint.fill(g, 33, 12, 306, H - 5, 0xFF57391A);
        Paint.fill(g, 32, 10, 304, H - 7, 0xFFCFC19A);
        Paint.fill(g, 32, 10, 303, H - 8, PAPER);
        this.bookmark(g, page, 24 + PAGES.indexOf(page) * 28);
        Paint.fill(g, 136, -5, 200, 12, 0xFF5B5F66);
        Paint.fill(g, 137, -4, 199, 11, 0xFFA9AEB6);
        Paint.fill(g, 137, -4, 199, -2, 0xFFD9DDE3);
        Paint.fill(g, 158, 1, 178, 6, 0xFF7D828A);
        this.text(g, Language.tr(page.title()), LEFT, 17, RIGHT - LEFT, BLUE);
        Paint.fill(g, LEFT, 28, RIGHT, 29, OFF);
        page.draw(g, this);
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, delta);
        for (int i = 0; i < PAGES.size(); i++) {
            if (this.over(5, 24 + i * 28, 32, 48 + i * 28)) {
                g.setTooltipForNextFrame(this.font, Component.literal(Language.tr(PAGES.get(i).title())), mouseX, mouseY);
            }
        }
    }

    /** The bookmark of the open page is of the same paper as the sheet and runs into it. */
    private void bookmark(GuiGraphics g, Page one, int y) {
        boolean open = one == page;
        Paint.fill(g, open ? 5 : 8, y, 33, y + 24, 0xFF57391A);
        Paint.fill(g, open ? 6 : 9, y + 1, 33, y + 23, open ? PAPER : 0xFFC9B88C);
        this.item(g, one.icon(), open ? 11 : 13, y + 4, 1.0F);
        if (!open) {
            this.presses.add(new Press(8, y, 32, y + 24, () -> page = one, null));
        }
    }

    void box(GuiGraphics g, int x1, int y1, int x2, int y2, int inside, int edge) {
        Paint.fill(g, x1, y1, x2, y2, edge);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, inside);
    }

    void press(int x1, int y1, int x2, int y2, Runnable act) {
        this.presses.add(new Press(x1, y1, x2, y2, act, null));
    }

    void button(GuiGraphics g, int x1, int y1, int x2, int y2, String title, boolean may, boolean chosen, Runnable act) {
        this.box(g, x1, y1, x2, y2, chosen ? 0xFFD7C38A : may && this.over(x1, y1, x2, y2) ? 0xFFFFF8E2 : 0xFFEADFBD, may ? INK : OFF);
        int room = x2 - x1 - 6;
        this.text(g, title, (x1 + x2 - Math.min(room, this.font.width(title)) + 1) / 2, (y1 + y2) / 2 - 4, room, may ? INK : OFF);
        if (may) {
            this.press(x1, y1, x2, y2, act);
        }
    }

    /** A strip with a knob. @param at from 0 to 1 */
    void slider(GuiGraphics g, int x1, int y, int x2, double at, DoubleConsumer slide) {
        int knob = x1 + 3 + (int)Math.round((x2 - x1 - 6) * at);
        this.box(g, x1, y + 4, x2, y + 9, 0xFFE2D6B4, OFF);
        Paint.fill(g, x1 + 1, y + 5, knob, y + 8, GREEN);
        this.box(g, knob - 3, y, knob + 3, y + 13, this.slides != null || this.over(x1, y, x2, y + 13) ? 0xFFFFF8E2 : 0xFFEADFBD, INK);
        this.presses.add(new Press(x1, y, x2, y + 13, null, slide));
    }

    void item(GuiGraphics g, Item item, int x, int y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.renderItem(new ItemStack(item), 0, 0);
        g.pose().popMatrix();
    }

    int wide(String text) {
        return this.font.width(text);
    }

    /** One line, squeezed when the translation is longer than the place for it. */
    void text(GuiGraphics g, String text, int x, int y, int room, int color) {
        float scale = Math.min(1.0F, (float)room / Math.max(1, this.font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1.0F - scale) * 4.0F);
        g.pose().scale(scale, scale);
        Paint.drawString(g, this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** @return where the next line goes */
    int lines(GuiGraphics g, String text, int x, int y, int room, int most, int color) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), room);
        int count = Math.min(most, lines.size());
        for (int i = 0; i < count; i++) {
            Paint.drawString(g, this.font, lines.get(i), x, y + i * 10, color, false);
        }
        return y + count * 10;
    }

    boolean over(int x1, int y1, int x2, int y2) {
        return this.mx >= x1 && this.mx < x2 && this.my >= y1 && this.my < y2;
    }

    private void slide(double x) {
        this.slides.accept(Mth.clamp((x - this.left() - this.slideFrom) / (this.slideTo - this.slideFrom), 0.0, 1.0));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        double x = event.x() - this.left();
        double y = event.y() - this.top();
        for (Press press : List.copyOf(this.presses)) {
            if (event.button() == 0 && x >= press.x1 && x < press.x2 && y >= press.y1 && y < press.y2) {
                this.setFocused(null);
                if (press.slide != null) {
                    this.slides = press.slide;
                    this.slideFrom = press.x1 + 3;
                    this.slideTo = press.x2 - 3;
                    this.slide(event.x());
                } else {
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    press.act.run();
                }
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (this.slides == null) {
            return super.mouseDragged(event, deltaX, deltaY);
        }
        this.slide(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.slides = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double amount) {
        page.scrolled(this, -(int)Math.signum(amount));
        return true;
    }
}
