package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** What Borya remembers for good. Kept in his own save data, so every world has its own list. */
public final class Memories {
    static final int LIMIT = 30;
    static final int LONGEST = 120;
    private final List<Memory> list = new ArrayList<>();
    private int next = 1;

    public enum Kind {
        LIKES("Предпочтение"),
        TOLD("Рассказ"),
        SHARED("Общая история"),
        BAN("Запрет");

        public final String word;

        Kind(String word) {
            this.word = word;
        }
    }

    /**
     * @param player whose memory it is, {@code null} for the shared story
     * @param wood id of the wood such as {@code oak}, empty when it does not matter
     * @param radius of a ban in blocks, zero means everywhere
     */
    public record Memory(int id, UUID player, Kind kind, String text, long when, String wood, String world, int x, int z, int radius) {
    }

    public enum Saved {
        YES,
        ALREADY,
        FULL
    }

    public Saved remember(UUID player, String text, String wood, long now) {
        Kind kind = wood.isEmpty() ? Kind.TOLD : Kind.LIKES;
        String clean = ChatText.shorten(text, LONGEST);
        if (this.list.stream().anyMatch(m -> player.equals(m.player()) && m.kind() == kind && m.text().equalsIgnoreCase(clean))) {
            return Saved.ALREADY;
        }
        if (this.full() && !this.dropOldStory()) {
            return Saved.FULL;
        }
        // Only the latest favourite wood counts.
        if (kind == Kind.LIKES) {
            this.list.removeIf(m -> m.kind() == Kind.LIKES && player.equals(m.player()));
        }
        this.list.add(new Memory(this.next++, player, kind, clean, now, wood, "", 0, 0, 0));
        return Saved.YES;
    }

    public void ban(UUID player, String text, String wood, String world, int x, int z, int radius, long now) {
        this.list.removeIf(m -> m.kind() == Kind.BAN && m.wood().equals(wood) && m.world().equals(world) && m.radius() == radius && m.x() == x && m.z() == z);
        this.list.add(new Memory(this.next++, player, Kind.BAN, ChatText.shorten(text, LONGEST), now, wood, world, x, z, radius));
    }

    /** Written by the game when something happens, never by the model. A repeated event moves to the end. */
    public void story(String text, long now) {
        this.list.removeIf(m -> m.kind() == Kind.SHARED && m.text().equals(text));
        if (!this.full() || this.dropOldStory()) {
            this.list.add(new Memory(this.next++, null, Kind.SHARED, ChatText.shorten(text, LONGEST), now, "", "", 0, 0, 0));
        }
    }

    public boolean banned(String wood, String world, int x, int z) {
        for (Memory m : this.list) {
            if (m.kind() == Kind.BAN && (m.wood().isEmpty() || m.wood().equals(wood))
                && (m.radius() == 0 || m.world().equals(world) && Math.hypot(m.x() - x, m.z() - z) <= m.radius())) {
                return true;
            }
        }
        return false;
    }

    public String favouriteWood(UUID player) {
        for (Memory m : this.list) {
            if (m.kind() == Kind.LIKES && m.player().equals(player)) {
                return m.wood();
            }
        }
        return "";
    }

    /** Forgets by number, or by words when exactly one entry matches. */
    public Memory forget(int id, String words) {
        return this.forget(id, words, m -> true);
    }

    /** @param mayForget what another player has told him is not for this one to erase */
    public Memory forget(int id, String words, Predicate<Memory> mayForget) {
        List<Memory> fits = new ArrayList<>();
        if (id > 0) {
            this.list.stream().filter(m -> m.id() == id).forEach(fits::add);
        } else {
            String wood = ChatText.wood(words);
            String clean = words == null ? "" : words.strip().toLowerCase(java.util.Locale.ROOT);
            for (Memory m : this.list) {
                if (!wood.isEmpty() && m.wood().equals(wood) || clean.length() > 2 && m.text().toLowerCase(java.util.Locale.ROOT).contains(clean)) {
                    fits.add(m);
                }
            }
        }
        fits.removeIf(mayForget.negate());
        if (fits.size() != 1) {
            return null;
        }
        this.list.remove(fits.get(0));
        return fits.get(0);
    }

    public List<Memory> all() {
        return List.copyOf(this.list);
    }

    public void load(List<Memory> saved) {
        this.list.clear();
        this.list.addAll(saved);
        this.next = saved.stream().mapToInt(Memory::id).max().orElse(0) + 1;
    }

    private boolean full() {
        return this.list.stream().filter(m -> m.kind() != Kind.BAN).count() >= LIMIT;
    }

    private boolean dropOldStory() {
        for (Memory m : this.list) {
            if (m.kind() == Kind.SHARED) {
                return this.list.remove(m);
            }
        }
        return false;
    }
}
