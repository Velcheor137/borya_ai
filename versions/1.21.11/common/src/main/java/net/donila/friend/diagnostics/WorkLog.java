package net.donila.friend.diagnostics;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** What he did in the last ten minutes: where he stood, what he took up and what stood in his way. In memory only, without a word of the talk. */
public final class WorkLog {
    static final long KEEPS = 12000L;
    static final int MOST = 600;
    private final Deque<Line> lines = new ArrayDeque<>();

    private record Line(long when, String text, int times) {
    }

    public void add(long now, String text) {
        Line last = this.lines.peekLast();
        if (last != null && last.text().equals(text)) {
            this.lines.removeLast();
            this.lines.addLast(new Line(now, text, last.times() + 1));
        } else {
            this.lines.addLast(new Line(now, text, 1));
        }
        while (!this.lines.isEmpty() && (this.lines.size() > MOST || now - this.lines.peekFirst().when() > KEEPS || now < this.lines.peekFirst().when())) {
            this.lines.removeFirst();
        }
    }

    /** «−3:05 взялся за «рубит дрова»» */
    public List<String> words(long now) {
        return this.lines.stream().filter(line -> now - line.when() <= KEEPS).map(line -> {
            long seconds = Math.max(0L, (now - line.when()) / 20L);
            return String.format(java.util.Locale.ROOT, "-%d:%02d  %s%s", seconds / 60, seconds % 60, line.text(), line.times() > 1 ? " (×" + line.times() + ")" : "");
        }).toList();
    }
}
