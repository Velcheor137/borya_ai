package net.donila.friend.debug;

import net.donila.friend.McFriend;
import net.minecraft.server.MinecraftServer;

public final class TickMeter {
    private static final double BUDGET_MS = 50.0;
    private static final double LOUD_MS = 25.0;
    private static final double CEILING_MS = 25.0;
    private static double afterMs = 5.0;
    private static final double EASE = 0.1;
    private static long searchEnded;
    private static long began;
    private static double searchMs;
    private static int searches;

    private TickMeter() {
    }

    public static void searched(double ms) {
        searchMs += ms;
        searches++;
        searchEnded = System.nanoTime();
    }

    public static double spent() {
        return (System.nanoTime() - began) / 1000000.0;
    }

    public static double spare() {
        return 25.0 - spent() - afterMs;
    }

    public static void begin(MinecraftServer server) {
        began = System.nanoTime();
    }

    public static void end(MinecraftServer server) {
        long now = System.nanoTime();
        double ms = (now - began) / 1000000.0;
        if (searches > 0 && searchEnded > began) {
            double after = (now - searchEnded) / 1000000.0;
            afterMs = afterMs + (after - afterMs) * 0.1;
        }

        double theirs = ms - searchMs;
        if (ms >= 50.0 || theirs >= 25.0) {
            McFriend.LOGGER
                .warn(
                    "ТИК РАСТЯНУЛСЯ: {} мс (норма {}) | поиск пути {} мс за {} раз | виноват {}",
                    new Object[]{
                        String.format("%.1f", ms),
                        String.format("%.0f", 50.0),
                        String.format("%.1f", searchMs),
                        searches,
                        theirs >= 25.0 ? "НЕ МЫ — игра" : "мы, и это перебор"
                    }
                );
        }

        searchMs = 0.0;
        searches = 0;
    }
}
