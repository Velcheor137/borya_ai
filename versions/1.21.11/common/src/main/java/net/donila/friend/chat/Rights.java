package net.donila.friend.chat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.wheel.Wheel;
import net.donila.friend.wheel.WheelShow;
import net.donila.friend.wood.Request;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Who may do what in a world opened to friends. The host may do everything. A guest shares Borya with the others: he neither
 * takes him away from somebody else's work nor decides what cannot be taken back. A dedicated server has no host, so nobody is
 * a guest there.
 */
public final class Rights {
    static final String HOST_DECIDES = "Это решает хозяин мира";
    static final String FOR_ANOTHER = "Боря занят для другого игрока";
    static final String WITH_ANOTHER = "Боря идёт за другим игроком";
    /** The host of the world tests: their server has none. */
    public static UUID testHost;

    private static final Set<Deed> HOST_ONLY = EnumSet.of(Deed.SKILL, Deed.SETTING, Deed.OUR_HOME, Deed.FORGET_HOME, Deed.BED);
    private static final Set<String> HOST_ONLY_BUTTONS = Set.of("наш_дом", "дом_да", "дом_времянка", "кровать");
    /** These take him away from the player he walks with. */
    private static final Set<Deed> PARTS = EnumSet.of(Deed.HOME, Deed.WAIT, Deed.STAY, Deed.GO_THERE);
    /** Words and trifles: they disturb nobody. */
    private static final Set<Deed> FREE = EnumSet.of(
        Deed.TALK, Deed.LEARN, Deed.NEXT, Deed.LOOK, Deed.LOOKS, Deed.BYE, Deed.SHOW, Deed.GESTURE, Deed.GAME, Deed.REMIND, Deed.REMEMBER, Deed.FORGET,
        Deed.SHOW_MEMORY, Deed.FORGET_TALK, Deed.ANSWER, Deed.CONFIRM, Deed.PLACE, Deed.DREAM, Deed.DREAM_DONE, Deed.BAN_WOOD, Deed.SAMPLE
    );
    private static final List<String> WORK_BUTTONS = List.of(
        "иди", "домой", "вести_домой", "хватит_вести", "дерево", "еды", "в_шахту", "шахта_сам", "тренировка", "тренировка_хватит", "шахта_хватит", "шахта_отмена", "дрова_хватит", "дрова_не_надо", "грядки", "звери"
    );

    private Rights() {
    }

    public static boolean host(ServerPlayer player) {
        return testHost != null ? player.getUUID().equals(testHost) : player.level().getServer().isSingleplayerOwner(player.nameAndId());
    }

    public static boolean guest(ServerPlayer player) {
        return (testHost != null || player.level().getServer().isSingleplayer()) && !host(player);
    }

    /** Nobody else is in the world: then every line may be meant for Borya. */
    static boolean alone(MinecraftServer server) {
        return server.getPlayerCount() <= 1;
    }

    static boolean free(Deed deed) {
        return FREE.contains(deed);
    }

    /** Whose request he is busy with, or {@code null}. */
    static UUID worksFor(BoryaEntity borya) {
        if (borya.errand() != null) {
            return borya.errand().whose;
        }
        if (borya.life().craft != null && !borya.life().craft.waits()) {
            return borya.life().craft.whose;
        }
        if (borya.life().dig != null) {
            return borya.life().dig.whose;
        }
        if (borya.life().sorts != null) {
            return borya.life().sorts;
        }
        if (borya.life().hunt != null) {
            return borya.life().hunt.whose;
        }
        if (borya.life().book != null && borya.life().book.works()) {
            return borya.life().book.whose;
        }
        if (borya.life().trade != null && !borya.life().trade.waits) {
            return borya.life().trade.whose;
        }
        Request wood = borya.firewood();
        if (wood != null && wood.go2() && !wood.oneself) {
            return wood.whose;
        }
        if (borya.ownMine().inTrip() && borya.ownMine().trip() != null) {
            return borya.ownMine().trip().whose;
        }
        if (borya.foundFood() != null) {
            return borya.foundFood();
        }
        if (borya.clearing() != null && !borya.clearing().paused) {
            return borya.clearing().whose;
        }
        if (borya.life().plan != null && !borya.life().plan.paused) {
            return borya.life().plan.whose;
        }
        return borya.guidingHome() ? borya.guidedHomePlayer() : BoryaChat.promised();
    }

    /** The player in the game whose request this guest would break off, or {@code null}. */
    public static ServerPlayer disturbs(ServerPlayer player, BoryaEntity borya) {
        UUID whose = guest(player) ? worksFor(borya) : null;
        return whose == null || whose.equals(player.getUUID()) ? null : player.level().getServer().getPlayerList().getPlayer(whose);
    }

    /** @return why this player may not ask for the deed, or an empty string */
    static String denied(ServerPlayer player, BoryaEntity borya, Deed deed) {
        if (!guest(player)) {
            return "";
        }
        if (HOST_ONLY.contains(deed)) {
            return HOST_DECIDES;
        }
        if (PARTS.contains(deed) && withAnother(player, borya)) {
            return WITH_ANOTHER;
        }
        return !FREE.contains(deed) && disturbs(player, borya) != null ? FOR_ANOTHER : "";
    }

    private static boolean withAnother(ServerPlayer player, BoryaEntity borya) {
        return borya.switched(Wheel.FOLLOWS) && !borya.calledBy(player);
    }

    /** The same for the buttons of the wheel: they turn grey and say why. */
    public static List<WheelShow.Answer> buttons(ServerPlayer player, BoryaEntity borya, List<WheelShow.Answer> all) {
        if (!guest(player)) {
            return all;
        }
        boolean busy = disturbs(player, borya) != null;
        boolean leaves = withAnother(player, borya);
        return all.stream().map(one -> {
            String id = one.id().replaceFirst(":.*", "");
            String why = HOST_ONLY_BUTTONS.contains(id) ? HOST_DECIDES : busy && WORK_BUTTONS.contains(id) ? FOR_ANOTHER : leaves && id.equals("домой") ? WITH_ANOTHER : "";
            return why.isEmpty() || !one.may() ? one : new WheelShow.Answer(one.id(), one.text(), false, why, one.folder());
        }).toList();
    }
}
