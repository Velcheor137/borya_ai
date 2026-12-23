package net.donila.friend.errand;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** The last things that did not work out and why, so that «почему?» has a true answer. In memory only. */
public final class Refusals {
    static final int MOST = 5;
    private static final long FRESH = 12000L;
    private final Deque<One> all = new ArrayDeque<>();

    public record One(String what, String why, long when) {
    }

    public void add(String what, String why, long now) {
        if (why.isEmpty()) {
            return;
        }
        this.all.removeIf(one -> one.what().equals(what));
        this.all.addFirst(new One(what, why, now));
        while (this.all.size() > MOST) {
            this.all.removeLast();
        }
    }

    /** The newest first; what happened long ago is of no use. */
    public List<One> fresh(long now) {
        List<One> some = new ArrayList<>();
        for (One one : this.all) {
            if (now >= one.when() && now - one.when() <= FRESH) {
                some.add(one);
            }
        }
        return some;
    }

    /** «рубить_дерево: идёт дождь (2 мин назад)». */
    public String words(long now) {
        List<String> lines = new ArrayList<>();
        for (One one : this.fresh(now)) {
            long minutes = (now - one.when()) / 1200L;
            lines.add(one.what() + ": " + one.why() + (minutes < 1L ? " (только что)" : " (" + minutes + " мин назад)"));
        }
        return String.join("; ", lines);
    }
}
