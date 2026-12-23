package net.donila.friend.chat;

import java.util.List;
import net.donila.friend.mind.Settings;
import net.donila.friend.talk.PlayerLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * A line in the chat about how a work has ended, never about its progress. The golden bar and the title in front
 * tell it from the words of Borya, which begin with his name.
 */
public final class Notice {
    private static final int GOLD = 0xC9A24A;
    private static final int TITLE = 0xFFD966;
    private static final int TEXT = 0xE6D7B8;
    private static final int DIM = 0x8C7A55;

    public enum Kind {
        MINE("⛏", "Шахта"),
        WOOD("♣", "Дрова"),
        GATHER("✦", "Сбор"),
        CHEST("■", "Сундук"),
        PLANT("❀", "Посадка"),
        CLEAR("▦", "Участок"),
        ASK("♦", "Просьба"),
        SKILL("★", "Навыки");

        private final String sign;
        private final String title;

        Kind(String sign, String title) {
            this.sign = sign;
            this.title = title;
        }
    }

    private Notice() {
    }

    /** The parts are joined with dots: «▌⛏ Шахта  Железная руда ×8 · за 14 мин · несёт в сундук». */
    public static void send(ServerPlayer player, Kind kind, List<Component> parts) {
        if (player == null || !Settings.get().notices) {
            return;
        }
        MutableComponent text = Component.empty();
        for (Component part : parts) {
            if (!text.getSiblings().isEmpty()) {
                text.append(Component.literal(" · ").withColor(DIM));
            }
            text.append(part);
        }
        player.sendSystemMessage(line(player, kind, text));
    }

    /** A ready phrase in the language of the player. */
    public static Component part(ServerPlayer player, String russian) {
        return Component.literal(PlayerLanguage.tr(player, russian));
    }

    /** The look alone, for the lines that ask the player for something and cannot be turned off. */
    public static Component line(ServerPlayer player, Kind kind, Component text) {
        return Component.empty()
            .append(Component.literal("▌").withColor(GOLD))
            .append(Component.literal(kind.sign + " " + PlayerLanguage.tr(player, kind.title) + "  ").withColor(TITLE))
            .append(Component.empty().append(text).withColor(TEXT));
    }
}
