package net.donila.friend.chat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/** Looks around part by part, so that a heavy one does not hold the whole tick. */
final class LookAround {
    private final Deque<Part> parts = new ArrayDeque<>();
    private final List<String> lines = new ArrayList<>();
    private String slowest = "";
    private long longest;

    private record Part(String name, Supplier<String> look) {
    }

    /** @param look gives a ready line, an empty one when there is nothing to say, or null to be called again */
    void part(String name, Supplier<String> look) {
        this.parts.add(new Part(name, look));
    }

    /** Works for about {@code budget} nanoseconds, at least one call each time. True when everything is looked at. */
    boolean step(long budget) {
        long began = System.nanoTime();
        long from = began;
        while (!this.parts.isEmpty()) {
            Part now = this.parts.peek();
            String line = now.look().get();
            if (line != null) {
                this.parts.remove();
                if (!line.isEmpty()) {
                    this.lines.add(line);
                }
            }

            long to = System.nanoTime();
            if (to - from > this.longest) {
                this.longest = to - from;
                this.slowest = now.name();
            }
            if (to - began >= budget) {
                break;
            }
            from = to;
        }
        return this.parts.isEmpty();
    }

    String words() {
        return String.join("\n", this.lines);
    }

    /** The part that held the tick longest, for the log. */
    String slowest() {
        return this.slowest;
    }

    long longestMicros() {
        return this.longest / 1000L;
    }
}
