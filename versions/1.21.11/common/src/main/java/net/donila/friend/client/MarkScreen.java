package net.donila.friend.client;

import net.minecraft.client.input.KeyEvent;
import net.donila.friend.platform.ClientOnly;

import java.util.List;
import net.donila.friend.McFriend;
import net.donila.friend.debug.Mark;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

@ClientOnly
public final class MarkScreen extends Screen {
    private static final int WIDTH = 360;
    private static final int HEIGHT = 80;
    private final int number;
    private MultiLineEditBox floor;
    private String gathered = "";

    private MarkScreen(int number) {
        super(Component.translatable("mcfriend.mark.title"));
        this.number = number;
    }

    public static void opens2(Minecraft game) {
        int number = Mark.next();
        McFriend.LOGGER.info("ОТМЕТКА {} | ==== нажал клавишу, {} ====", number, game.getFps() + " fps");
        IntegratedServer server = game.getSingleplayerServer();
        if (server != null) {
            server.execute(() -> Mark.snapshot(server, number));
        }

        game.setScreen(new MarkScreen(number));
    }

    protected void init() {
        if (this.floor != null) {
            this.gathered = this.floor.getValue();
        }

        int width = Math.min(360, this.width - 40);
        int left = (this.width - width) / 2;
        int withTop = this.height / 2 - 40;
        this.floor = MultiLineEditBox.builder().setX(left).setY(withTop).build(this.font, width, 80, this.title);
        this.floor.setCharacterLimit(2000);
        this.floor.setValue(this.gathered);
        this.addRenderableWidget(this.floor);
        this.setInitialFocus(this.floor);
        this.addRenderableWidget(
            Button.builder(Component.translatable("mcfriend.mark.save"), button -> this.onClose())
                .bounds(this.width / 2 - 60, withTop + 80 + 8, 120, 20)
                .build()
        );
    }

    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if ((keyCode == 257 || keyCode == 335) && !event.hasShiftDown()) {
            this.onClose();
            return true;
        } else {
            return super.keyPressed(event);
        }
    }

    public void onClose() {
        Mark.text(this.number, this.floor.getValue());
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.displayClientMessage(Component.translatable("mcfriend.mark.saved", new Object[]{this.number}), false);
        }

        super.onClose();
    }

    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int withTop = this.floor.getY();
        List<FormattedCharSequence> lines2 = this.font.split(Component.translatable("mcfriend.mark.hint"), Math.min(360, this.width - 40));
        int where = withTop - 8 - lines2.size() * (9 + 1);
        Paint.drawCenteredString(context, this.font, this.title, this.width / 2, where - 9 - 6, 16777215);

        for (FormattedCharSequence lines : lines2) {
            Paint.drawCenteredString(context, this.font, lines, this.width / 2, where, 12632256);
            where += 9 + 1;
        }
    }
}
