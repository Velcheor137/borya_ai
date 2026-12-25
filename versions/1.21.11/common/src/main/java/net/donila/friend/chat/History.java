package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The current talk. Lines are only appended, and when there are too many the older half goes at once:
 * the provider caches the unchanged beginning of a request.
 */
public final class History {
    static final int PAIRS = 12;
    static final int TOKENS = 1200;
    private final List<Pair> pairs = new ArrayList<>();

    /**
     * @param who with whom it was said, {@code null} when it does not matter
     * @param event is what the game did about it, for example «Боря пошёл рубить, цель 32»
     * @param old from the time before the world was left: it is nobody else's business
     * @param mark only says that the lines around it are from the last time
     */
    record Pair(UUID who, String player, String borya, String event, boolean old, boolean mark) {
        Pair(UUID who, String player, String borya, String event) {
            this(who, player, borya, event, false, false);
        }

        int tokens() {
            return ChatText.tokens(this.player) + ChatText.tokens(this.borya) + ChatText.tokens(this.event);
        }
    }

    public void add(String player, String borya, String event) {
        this.add(null, player, borya, event);
    }

    /** @return the older half when it had to go, otherwise nothing */
    List<Pair> add(UUID who, String player, String borya, String event) {
        this.pairs.add(new Pair(who, player, borya, event));
        List<Pair> gone = new ArrayList<>();
        while (this.pairs.size() > 1 && (this.pairs.size() > PAIRS || this.pairs.stream().mapToInt(Pair::tokens).sum() > TOKENS)) {
            List<Pair> older = this.pairs.subList(0, (this.pairs.size() + 1) / 2);
            gone.addAll(older);
            older.clear();
        }
        return gone;
    }

    /** The end of the last talk, from before the world was left. */
    void restore(UUID who, List<Pair> last, String when) {
        if (!last.isEmpty()) {
            this.pairs.add(new Pair(who, "", "", "дальше конец прошлого разговора, он был " + when, true, true));
            last.forEach(pair -> this.pairs.add(new Pair(who, pair.player(), pair.borya(), pair.event(), true, false)));
            this.pairs.add(new Pair(who, "", "", "прошлый разговор кончился, игрок вернулся", true, true));
        }
    }

    List<Pair> of(UUID who) {
        return this.pairs.stream().filter(pair -> !pair.mark() && who.equals(pair.who())).toList();
    }

    void forget(UUID who) {
        this.pairs.removeIf(pair -> who.equals(pair.who()));
    }

    /** @return whether there was anything about it */
    boolean forget(UUID who, String words) {
        String clean = words == null ? "" : words.strip().toLowerCase(Locale.ROOT);
        return clean.length() > 2 && this.pairs.removeIf(pair -> who.equals(pair.who()) && (pair.player() + " " + pair.borya() + " " + pair.event()).toLowerCase(Locale.ROOT).contains(clean));
    }

    public void clear() {
        this.pairs.clear();
    }

    public boolean isEmpty() {
        return this.pairs.isEmpty();
    }

    public void into(List<ChatApi.Message> messages) {
        this.into(messages, null);
    }

    /** @param who for whom the answer will be */
    void into(List<ChatApi.Message> messages, UUID who) {
        for (Pair pair : this.pairs) {
            if (pair.old() && who != null && !who.equals(pair.who())) {
                continue;
            }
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
