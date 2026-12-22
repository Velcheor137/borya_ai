package net.donila.friend.client;

import net.donila.friend.platform.Client;


import net.donila.friend.platform.ClientOnly;

import net.donila.friend.McFriend;

@ClientOnly
public final class FrameMeter {
    private static final double LOUD_MS = 40.0;
    private static final double AWFUL_MS = 100.0;
    private static final long WINDOW_NS = 60000000000L;
    private static long previous;
    private static long windowBegan;
    private static int stalls;
    private static double worst;

    private FrameMeter() {
    }

    public static void frame(Client.WorldRender context) {
        long now = System.nanoTime();
        if (previous != 0L && now - previous <= 1000000000L) {
            double ms = (now - previous) / 1000000.0;
            previous = now;
            if (ms >= 40.0) {
                stalls++;
                worst = Math.max(worst, ms);
                McFriend.LOGGER.debug("КАДР ЗАСТРЯЛ: {} мс{}", String.format("%.0f", ms), ms >= 100.0 ? " — это уже видно невооружённым глазом" : "");
            }

            if (now - windowBegan >= 60000000000L) {
                if (stalls > 0) {
                    McFriend.LOGGER.warn("ЗА МИНУТУ: застреваний {}, самое долгое {} мс", stalls, String.format("%.0f", worst));
                }

                windowBegan = now;
                stalls = 0;
                worst = 0.0;
            }
        } else {
            previous = now;
            windowBegan = now;
        }
    }
}
