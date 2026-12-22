package net.donila.friend.client;

import net.donila.friend.okno.WorkState;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.settings.SettingsFile;
import net.donila.friend.talk.Language;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;

/** A small plate with the order in progress: «Рубит дерево 9 / 32». */
@ClientOnly
public final class WorkHud {
    private static final String KEY = "borya.work";
    private static final int X = 6;
    private static final int Y = 6;
    private static WorkState state = WorkState.NONE;
    private static Boolean shown;

    private WorkHud() {
    }

    public static void accept(WorkState work) {
        state = work;
    }

    public static void forget() {
        state = WorkState.NONE;
    }

    static boolean on() {
        if (shown == null) {
            shown = !"off".equals(SettingsFile.client().get(KEY, "on"));
        }
        return shown;
    }

    static void toggle() {
        shown = !on();
        SettingsFile.client().set(KEY, shown ? "on" : "off");
    }

    static void render(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        if (state.work().isEmpty() || !on() || client.options.hideGui || client.getDebugOverlay().showDebugScreen() || client.screen != null && !(client.screen instanceof ChatScreen)) {
            return;
        }
        String count = state.goal() > 0 ? state.have() + " / " + state.goal() : state.have() > 0 ? String.valueOf(state.have()) : "";
        String work = Language.tr(state.work());
        int wide = 26 + client.font.width(work) + (count.isEmpty() ? 0 : 8 + client.font.width(count)) + 7;
        int high = state.goal() > 0 ? 26 : 21;
        plate(g, X, Y, X + wide, Y + high);
        g.renderItem(state.icon(), X + 4, Y + 3);
        Paint.drawString(g, client.font, work, X + 24, Y + 7, 0xFFE6D7B8, true);
        if (!count.isEmpty()) {
            Paint.drawString(g, client.font, count, X + wide - 7 - client.font.width(count), Y + 7, 0xFFFFD966, true);
        }
        if (state.goal() > 0) {
            int from = X + 24;
            int to = X + wide - 7;
            int full = from + (to - from) * Math.min(state.have(), state.goal()) / state.goal();
            Paint.fill(g, from, Y + 19, to, Y + 22, 0xFF3A2C18);
            Paint.fill(g, from, Y + 19, full, Y + 22, 0xFFC9A24A);
            Paint.fill(g, from, Y + 19, full, Y + 20, 0xFFFFE9A8);
        }
    }

    /** Black with a golden edge and brighter corners, like the frame of his window. */
    static void plate(GuiGraphics g, int x1, int y1, int x2, int y2) {
        Paint.fill(g, x1, y1, x2, y2, 0xFF6B5326);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xE01B1409);
        for (int[] corner : new int[][] {{x1, y1}, {x2 - 3, y1}, {x1, y2 - 3}, {x2 - 3, y2 - 3}}) {
            Paint.fill(g, corner[0], corner[1], corner[0] + 3, corner[1] + 3, 0xFFC9A24A);
        }
    }
}
