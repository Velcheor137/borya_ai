package net.donila.friend.client.okno;

import com.mojang.blaze3d.platform.Window;
import net.donila.friend.client.McFriendClient;
import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.donila.friend.platform.Platform;
import net.donila.friend.client.WorkHud;
import net.donila.friend.okno.AssistantState;
import net.donila.friend.okno.BoryaWindow;
import net.donila.friend.okno.BoryaWindowWorld;
import net.donila.friend.okno.BoryaWindowOpen;
import net.donila.friend.okno.BoryaWindowState;
import net.donila.friend.okno.SpeechHistoryPacket;
import net.donila.friend.okno.WorkState;
import net.donila.friend.okno.BoryaWindowBeings;
import net.donila.friend.okno.BoryaWindowFigure;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

@ClientOnly
public final class BoryaWindowClient {
    static KeyMapping key;
    static boolean heldDownWas;

    private BoryaWindowClient() {
    }

    static boolean heldDown(Minecraft game) {
        Key button = Platform.get().client().boundKeyOf(key);
        Window window = game.getWindow();
        return button.getType() == Type.MOUSE
            ? GLFW.glfwGetMouseButton(window.handle(), button.getValue()) == 1
            : button.getValue() != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(window, button.getValue());
    }

    public static void register() {
        Platform.get().client().registerMenuScreen(BoryaWindow.TYPE, BoryaWindowScreen::new);
        key = Platform.get().client().registerKeyBinding(new KeyMapping("key.mcfriend.borya_window", Type.KEYSYM, 72, McFriendClient.KEYS));
        Platform.get().client().tickEnd(client -> {
            boolean was = heldDownWas;
            heldDownWas = heldDown(client);
            boolean clicked = false;

            while (key.consumeClick()) {
                clicked = true;
            }

            if (clicked && !was && client.screen == null && client.player != null) {
                Platform.get().sendToServer(new BoryaWindowOpen());
            }
        });
        Platform.get().network().onClient(SpeechHistoryPacket.TYPE, (packet, context) -> context.client().execute(() -> {
            if (context.client().screen instanceof BoryaWindowScreen window && packet.data() != null) {
                window.history = packet.data().getListOrEmpty("entries");
            }
        }));
        Platform.get().network().onClient(
            BoryaWindowState.TYPE, (state, context) -> context.client().execute(() -> BoryaWindowScreen.state = state)
        );
        Platform.get().network().onClient(AssistantState.TYPE, (state, context) -> context.client().execute(() -> BoryaWindowTabs.state = state.data()));
        Platform.get().network().onClient(WorkState.TYPE, (state, context) -> context.client().execute(() -> WorkHud.accept(state)));
        Platform.get().network().onClient(BoryaWindowFigure.TYPE, (figure, context) -> context.client().execute(() -> BoryaWindowScreen.figure(figure)));
        Platform.get().network().onClient(BoryaWindowWorld.TYPE, (world3, context) -> context.client().execute(() -> WorldCopy.accepted2(world3)));
        Platform.get().network().onClient(BoryaWindowBeings.TYPE, (who2, context) -> context.client().execute(() -> BeingsInWindow.accepted2(who2)));
    }
}
