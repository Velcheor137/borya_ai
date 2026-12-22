package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * The current talk, in memory only. Lines are only appended, and when there are too many the older half goes at once:
 * the provider caches the unchanged beginning of a request.
 */
public final class History {
    static final int PAIRS = 12;
    static final int TOKENS = 1200;
    private final List<Pair> pairs = new ArrayList<>();

    /** {@code event} is what the game did about it, for example «Боря пошёл рубить, цель 32». */
    private record Pair(String player, String borya, String event) {
        int tokens() {
            return ChatText.tokens(this.player) + ChatText.tokens(this.borya) + ChatText.tokens(this.event);
        }
    }

    public void add(String player, String borya, String event) {
        this.pairs.add(new Pair(player, borya, event));
        while (this.pairs.size() > 1 && (this.pairs.size() > PAIRS || this.pairs.stream().mapToInt(Pair::tokens).sum() > TOKENS)) {
            this.pairs.subList(0, (this.pairs.size() + 1) / 2).clear();
        }
    }

    public void clear() {
        this.pairs.clear();
    }

    public boolean isEmpty() {
        return this.pairs.isEmpty();
    }

    public void into(List<ChatApi.Message> messages) {
        for (Pair pair : this.pairs) {
            // He may also speak first, when an errand is over.
            if (!pair.player().isEmpty()) {
                messages.add(new ChatApi.Message("user", pair.player()));
            }
            if (!pair.borya().isEmpty()) {
                messages.add(new ChatApi.Message("assistant", pair.borya()));
            }
            if (!pair.event().isEmpty()) {
                messages.add(new ChatApi.Message("system", "Что произошло в игре: " + pair.event()));
            }
        }
    }
}
