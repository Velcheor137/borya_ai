package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** One question of his to each player that waits for «да» or «нет». Until then nothing is spent, broken or forgotten. In memory only. */
final class Confirm {
    static final String YES = "да";
    static final String NO = "нет";
    static final int TICKS = 1200;
    private static final Set<String> AGREES = Set.of("да", "ага", "угу", "давай", "конечно", "можно", "делай", "хорошо", "ок", "окей", "согласен", "согласна", "разрешаю", "yes",
        "спорим", "спорю", "поспорим", "рукам", "идет", "пошли", "пойдем", "идем", "погнали", "поехали", "го",
        "y", "yeah", "yep", "sure", "ok", "okay", "oui", "ja", "sim", "はい", "うん", "是", "好", "好的");
    private static final Set<String> REFUSES = Set.of("нет", "не", "неа", "нельзя", "отмена", "передумал", "передумала", "no", "n", "nope", "non", "nein", "não", "nao", "いいえ", "不", "不要");
    private static final Set<String> FILLER = Set.of("ну", "надо", "да", "а", "пожалуйста", "ладно", "боря", "борь", "спасибо", "по", "тогда", "borya", "please", "thanks");
    private static final Map<UUID, Ask> asked = new HashMap<>();

    record Ask(UUID player, String question, Supplier<Deeds.Outcome> yes, Supplier<Deeds.Outcome> no, int until) {
    }

    private Confirm() {
    }

    static void ask(Ask one) {
        asked.put(one.player(), one);
    }

    static void clear() {
        asked.clear();
    }

    static void clear(UUID player) {
        asked.remove(player);
    }

    static Ask now(UUID player, int tick) {
        Ask one = asked.get(player);
        if (one != null && (tick > one.until() || tick < one.until() - TICKS)) {
            asked.remove(player);
            return null;
        }
        return one;
    }

    /** A plain «да» or «нет» needs no model; {@code null} when the line says something else as well. */
    static Boolean answer(String line) {
        List<String> words = new ArrayList<>(List.of(line.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}]+", " ").strip().split(" ")));
        if (words.size() > 4) {
            return null;
        }
        boolean yes = words.stream().anyMatch(AGREES::contains);
        boolean no = words.stream().anyMatch(REFUSES::contains);
        if (yes && !no && words.stream().allMatch(word -> AGREES.contains(word) || FILLER.contains(word))) {
            return true;
        }
        return no && words.stream().allMatch(word -> REFUSES.contains(word) || FILLER.contains(word)) ? Boolean.FALSE : null;
    }
}
