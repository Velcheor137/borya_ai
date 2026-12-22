package net.donila.friend.client;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.ModEntities;
import net.donila.friend.platform.ClientOnly;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/** Borya's wardrobe: every change is saved and put on him at once. */
@ClientOnly
public final class LookScreen extends Screen {
    private static final int HEADER = 24;
    private static final int PAD = 12;
    private static final int ROW = 24;
    private static final int ARROW = 20;

    private final Screen parent;
    private final List<Line> lines = new ArrayList<>();
    private BoryaEntity doll;
    private int x;
    private int y;
    private int w;
    private int h;
    private int controls;

    private record Line(Component text, int y, boolean active) {
    }

    public LookScreen(Screen parent) {
        super(Component.translatable("mcfriend.look.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        lines.clear();
        w = Math.min(380, this.width - 16);
        h = HEADER + 8 + 5 * ROW + 6 + 20 + 8;
        x = (this.width - w) / 2;
        y = Math.max(4, (this.height - h) / 2);
        controls = (w - PAD * 3) * 3 / 5;
        if (doll == null && this.minecraft.level != null) {
            doll = new BoryaEntity(ModEntities.BORYA, this.minecraft.level);
        }

        boolean dressed = BoryaLook.clothes() != BoryaLook.Clothes.NONE;
        boolean covered = BoryaLook.hat() != BoryaLook.Hat.NONE;
        choice(0, Component.translatable("mcfriend.settings.skin", BoryaSkins.get().name()), true, BoryaLook::stepSkin);
        choice(1, Component.translatable("mcfriend.look.clothes", BoryaLook.name(BoryaLook.clothes())), true, BoryaLook::stepClothes);
        choice(2, Component.translatable("mcfriend.look.color", BoryaLook.name(BoryaLook.clothesColor())), dressed, BoryaLook::stepClothesColor);
        choice(3, Component.translatable("mcfriend.look.hat", BoryaLook.name(BoryaLook.hat())), true, BoryaLook::stepHat);
        choice(4, Component.translatable("mcfriend.look.color", BoryaLook.name(BoryaLook.hatColor())), covered, BoryaLook::stepHatColor);

        int bottom = y + h - 28;
        int half = (w - PAD * 2 - 8) / 2;
        addRenderableWidget(Button.builder(Component.translatable("mcfriend.look.folder"), button -> openFolder())
            .bounds(x + PAD, bottom, half, 20)
            .tooltip(Tooltip.create(Component.translatable("mcfriend.look.folder.hint")))
            .build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose()).bounds(x + PAD + half + 8, bottom, half, 20).build());
    }

    private void choice(int row, Component text, boolean active, IntConsumer step) {
        int top = y + HEADER + 8 + row * ROW;
        arrow("<", x + PAD, top, active, step, -1);
        arrow(">", x + PAD + controls - ARROW, top, active, step, 1);
        lines.add(new Line(text, top + 6, active));
    }

    private void arrow(String sign, int left, int top, boolean active, IntConsumer step, int by) {
        Button button = Button.builder(Component.literal(sign), pressed -> {
            step.accept(by);
            rebuildWidgets();
        }).bounds(left, top, ARROW, 20).build();
        button.active = active;
        addRenderableWidget(button);
    }

    private static void openFolder() {
        try {
            Files.createDirectories(BoryaSkins.folder());
            Util.getPlatform().openPath(BoryaSkins.folder());
        } catch (IOException e) {
            McFriend.LOGGER.warn("Could not open {}", BoryaSkins.folder(), e);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    public void tick() {
        if (doll != null) {
            doll.tickCount++;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        Paint.fill(graphics, x, y, x + w, y + h, 0xFFC9A24A);
        Paint.fill(graphics, x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1B1409);
        Paint.fill(graphics, x + 1, y + 1, x + w - 1, y + HEADER, 0xFF24180C);
        Paint.drawString(graphics, this.font, this.title, x + PAD, y + 8, 0xFFFFD966);
        super.render(graphics, mouseX, mouseY, delta);

        int middle = x + PAD + controls / 2;
        for (Line line : lines) {
            Component text = line.text();
            int room = controls - ARROW * 2 - 6;
            FormattedCharSequence shown = this.font.split(text, room).get(0);
            Paint.drawCenteredString(graphics, this.font, shown, middle, line.y(), line.active() ? 0xFFE6D7B8 : 0xFF7A6A4A);
        }

        int left = x + PAD * 2 + controls;
        int right = x + w - PAD;
        int top = y + HEADER + 8;
        int bottom = top + 5 * ROW - 4;
        Paint.fill(graphics, left, top, right, bottom, 0xFF3A2C18);
        if (doll != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left, top, right, bottom, 44, 0.12F, mouseX, mouseY, doll);
        } else {
            int line = top + 8;
            for (FormattedCharSequence part : this.font.split(Component.translatable("mcfriend.look.no_world"), right - left - 8)) {
                Paint.drawCenteredString(graphics, this.font, part, (left + right) / 2, line, 0xFFC8B48A);
                line += 11;
            }
        }
    }
}
