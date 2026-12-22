package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decides from the words alone who a chat line is for and whether it is a plain order to stop. */
public final class Addressee {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Set<String> NAMES = Set.of(
        "боря", "борь", "бори", "боре", "борю", "борей", "борька", "борьку", "боренька", "борис", "борян"
    );
    private static final Set<String> STOP = Set.of("стоп", "стой", "хватит", "остановись", "прекрати", "перестань");
    private static final Set<String> FILLER = Set.of("а", "ну", "всё", "все", "ладно", "пожалуйста", "уже");
    private static final Set<String> LOOK = Set.of("смотри", "посмотри", "глянь", "взгляни", "погляди", "гляди", "видишь", "зацени");

    private Addressee() {
    }

    public static boolean named(String line, String customName) {
        List<String> words = words(line);
        if (words.stream().anyMatch(NAMES::contains)) {
            return true;
        }
        List<String> custom = words(customName);
        return !custom.isEmpty() && java.util.Collections.indexOfSubList(words, custom) >= 0;
    }

    /** «Борь, хватит!» is an order to stop, «хватит рубить» is left to the model. */
    public static boolean stop(String line, String customName) {
        List<String> words = words(line);
        words.removeAll(NAMES);
        words.removeAll(words(customName));
        words.removeAll(FILLER);
        return !words.isEmpty() && STOP.containsAll(words);
    }

    public static boolean look(String line) {
        return words(line).stream().anyMatch(LOOK::contains);
    }

    private static List<String> words(String line) {
        List<String> words = new ArrayList<>();
        Matcher found = WORD.matcher(line == null ? "" : line.toLowerCase(Locale.ROOT));
        while (found.find()) {
            words.add(found.group());
        }
        return words;
    }
}
