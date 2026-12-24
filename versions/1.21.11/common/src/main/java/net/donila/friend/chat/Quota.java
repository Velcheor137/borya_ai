package net.donila.friend.chat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** How many lines of each friend the model has answered in the last hour: the host pays for them. In memory only. */
final class Quota {
    static final long HOUR = 3_600_000L;
    private final Map<UUID, Deque<Long>> lines = new HashMap<>();

    /**
     * @param most lines in an hour, a negative number is without a limit
     * @return minutes until the next line may be answered; zero when this one may, and then it is counted
     */
    int take(UUID who, int most, long now) {
        if (most < 0) {
            return 0;
        }
        Deque<Long> his = this.lines.computeIfAbsent(who, one -> new ArrayDeque<>());
        while (!his.isEmpty() && now - his.peekFirst() >= HOUR) {
            his.removeFirst();
        }
        if (his.size() < most) {
            his.addLast(now);
            return 0;
        }
        return his.isEmpty() ? 60 : (int)Math.ceilDiv(HOUR - (now - his.peekFirst()), 60_000L);
    }

    void clear() {
        this.lines.clear();
    }
}
