package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.donila.friend.platform.Mc;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** What is left of the talk with each player between the visits. Kept in Borya's save data, so every world has its own. */
public final class Talks {
    static final int TAIL = 6;
    static final int LINE = 200;
    static final int SUMMARY = 500;
    private static final String KEY = "Разговоры";
    private static final long HOUR = 3_600_000L;
    private final Map<UUID, Talk> all = new HashMap<>();

    static final class Talk {
        /** The older part in a few sentences. */
        String summary = "";
        /** The last lines as they were said. */
        List<History.Pair> tail = List.of();
        /** The rest of a request with several parts. */
        String left = "";
        /** When they were together last, in real time: the world stands still without the player. */
        long seen;
    }

    Talk of(UUID player) {
        return this.all.computeIfAbsent(player, one -> new Talk());
    }

    void keeps(UUID player, List<History.Pair> said) {
        this.of(player).tail = said.subList(Math.max(0, said.size() - TAIL), said.size()).stream()
            .map(pair -> new History.Pair(player, ChatText.shorten(pair.player(), LINE), ChatText.shorten(pair.borya(), LINE), ChatText.shorten(pair.event(), LINE))).toList();
    }

    /** A new object, so that a summary still on its way does not bring the forgotten back. */
    void forget(UUID player) {
        Talk fresh = new Talk();
        fresh.seen = this.of(player).seen;
        this.all.put(player, fresh);
    }

    /** Only what has these words in it. @return whether there was anything */
    boolean forget(UUID player, String words) {
        String clean = words == null ? "" : words.strip().toLowerCase(Locale.ROOT);
        Talk was = this.of(player);
        if (clean.length() < 3 || !was.summary.toLowerCase(Locale.ROOT).contains(clean)) {
            return false;
        }
        Talk now = new Talk();
        now.seen = was.seen;
        now.left = was.left;
        now.tail = was.tail;
        now.summary = Arrays.stream(was.summary.split("(?<=[.!?…])\\s+")).filter(one -> !one.toLowerCase(Locale.ROOT).contains(clean)).collect(Collectors.joining(" "));
        this.all.put(player, now);
        return true;
    }

    /** The lines that go out of the talk, for the one who makes the summary. */
    static String lines(List<History.Pair> gone) {
        List<String> lines = new ArrayList<>();
        for (History.Pair pair : gone) {
            if (!pair.player().isEmpty()) {
                lines.add("Игрок: " + pair.player());
            }
            if (!pair.borya().isEmpty()) {
                lines.add("Боря: " + pair.borya());
            }
            if (!pair.event().isEmpty()) {
                lines.add("В игре: " + pair.event());
            }
        }
        return String.join("\n", lines);
    }

    /** Without a model: what the player has said, the latest is kept. */
    static String plain(String summary, List<History.Pair> gone) {
        String said = gone.stream().map(History.Pair::player).filter(line -> line.length() > 12).map(line -> "«" + ChatText.shorten(line, 80) + "».").collect(Collectors.joining(" "));
        String all = (summary + (summary.isEmpty() || said.isEmpty() ? "" : " ") + said).strip();
        if (all.length() <= SUMMARY) {
            return all;
        }
        String end = all.substring(all.length() - SUMMARY);
        int whole = end.indexOf(". ");
        return whole < 0 ? end : end.substring(whole + 2);
    }

    /** «3 дня назад» in real time, in words that need no declension. */
    static String ago(long millis) {
        long hours = millis / HOUR;
        return hours < 1L ? "меньше часа назад" : hours < 24L ? "часов назад: " + hours : "дней назад: " + hours / 24L;
    }

    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        this.all.forEach((player, talk) -> {
            CompoundTag one = new CompoundTag();
            Mc.putUUID(one, "who", player);
            one.putString("summary", talk.summary);
            one.putString("left", talk.left);
            one.putLong("seen", talk.seen);
            ListTag tail = new ListTag();
            for (History.Pair pair : talk.tail) {
                CompoundTag said = new CompoundTag();
                said.putString("player", pair.player());
                said.putString("borya", pair.borya());
                said.putString("event", pair.event());
                tail.add(said);
            }
            one.put("tail", tail);
            list.add(one);
        });
        tag.put(KEY, list);
    }

    /** An old save without them reads as no talks at all. */
    public void load(CompoundTag tag) {
        this.all.clear();
        tag.getListOrEmpty(KEY).compoundStream().filter(one -> Mc.hasUUID(one, "who")).forEach(one -> {
            UUID player = Mc.getUUID(one, "who");
            Talk talk = new Talk();
            talk.summary = one.getStringOr("summary", "");
            talk.left = one.getStringOr("left", "");
            talk.seen = one.getLongOr("seen", 0L);
            talk.tail = one.getListOrEmpty("tail").compoundStream()
                .map(said -> new History.Pair(player, said.getStringOr("player", ""), said.getStringOr("borya", ""), said.getStringOr("event", ""))).toList();
            this.all.put(player, talk);
        });
    }
}
