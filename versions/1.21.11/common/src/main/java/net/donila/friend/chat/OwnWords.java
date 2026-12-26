package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What he has said lately without being asked, to each player apart: whoever answers it means exactly that. In memory only. */
final class OwnWords {
    /** After two minutes an answer is about something else. */
    static final int FRESH = 2400;
    /** For half a minute a line without his name is an answer to him. */
    static final int ANSWER = 600;
    static final int MOST = 3;
    private final Map<UUID, List<Line>> all = new HashMap<>();

    /** @param known the talk already has it */
    record Line(String text, int tick, boolean known) {
    }

    void said(UUID who, String text, int tick, boolean known) {
        List<Line> lines = this.all.computeIfAbsent(who, one -> new ArrayList<>());
        lines.add(new Line(text, tick, known));
        if (lines.size() > MOST) {
            lines.remove(0);
        }
    }

    boolean waits(UUID who, int tick) {
        return this.all.getOrDefault(who, List.of()).stream().anyMatch(line -> tick - line.tick() <= ANSWER);
    }

    /** The fresh ones; they are gone from here after that. */
    List<Line> take(UUID who, int tick) {
        List<Line> lines = this.all.remove(who);
        return lines == null ? List.of() : lines.stream().filter(line -> tick - line.tick() <= FRESH).toList();
    }

    void clear(UUID who) {
        this.all.remove(who);
    }

    void clear() {
        this.all.clear();
    }
}
