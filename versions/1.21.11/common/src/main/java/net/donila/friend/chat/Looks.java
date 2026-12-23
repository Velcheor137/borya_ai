package net.donila.friend.chat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** «Надень красную кепку», «будь рыжим»: what the words change in his wardrobe. The keys are those of the wardrobe on the client. */
public final class Looks {
    public static final String CLOTHES = "clothes";
    public static final String HAT = "hat";
    public static final String SKIN = "skin";
    public static final String CLOTHES_COLOR = "clothes.color";
    public static final String HAT_COLOR = "hat.color";
    /** The key first, then the beginnings of the words that name it. */
    public static final List<List<String>> CLOTHES_WORDS = List.of(
        List.of("tshirt", "футболк", "майк"), List.of("hoodie", "худи", "толстовк"), List.of("sweater", "свитер", "кофт"), List.of("overalls", "комбинезон"),
        List.of("jacket", "пиджак", "куртк"), List.of("scarf", "шарф"), List.of("raincoat", "дождевик", "плащ")
    );
    public static final List<List<String>> HAT_WORDS = List.of(
        List.of("beanie", "помпон", "вязан"), List.of("cap", "кепк", "бейсболк"), List.of("straw", "соломен"), List.of("santa", "новогод", "дед", "сант"),
        List.of("wizard", "волшеб", "колпак", "маг"), List.of("crown", "корон")
    );
    public static final List<List<String>> SKIN_WORDS = List.of(
        List.of("ginger", "рыж"), List.of("silver", "серебр"), List.of("calico", "трехцвет", "калико", "пятнист"), List.of("siamese", "сиам"),
        List.of("tuxedo", "смокинг", "черно бел"), List.of("black", "черн")
    );
    public static final List<List<String>> COLOR_WORDS = List.of(
        List.of("light_blue", "голуб"), List.of("light_gray", "светло сер"), List.of("white", "бел"), List.of("orange", "оранж"), List.of("magenta", "пурпур", "малин"),
        List.of("yellow", "желт"), List.of("lime", "салат", "лайм"), List.of("pink", "роз"), List.of("gray", "сер"), List.of("cyan", "бирюз"),
        List.of("purple", "фиолет"), List.of("blue", "син"), List.of("brown", "коричн"), List.of("green", "зелен"), List.of("red", "красн"), List.of("black", "черн")
    );

    private Looks() {
    }

    /** Empty when nothing of the wardrobe is named. */
    public static Map<String, String> of(String words, boolean off) {
        String clean = " " + (words == null ? "" : words.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}]+", " ").strip());
        Map<String, String> look = new LinkedHashMap<>();
        String hat = key(HAT_WORDS, clean);
        String clothes = key(CLOTHES_WORDS, clean);
        boolean anyHat = !hat.isEmpty() || clean.contains(" шапк") || clean.contains(" головн");
        boolean anyClothes = !clothes.isEmpty() || clean.contains(" одежд");
        if (off) {
            if (anyHat) {
                look.put(HAT, "none");
            }
            if (anyClothes) {
                look.put(CLOTHES, "none");
            }
            return look;
        }
        String color = key(COLOR_WORDS, clean);
        if (!hat.isEmpty()) {
            look.put(HAT, hat);
        }
        if (!clothes.isEmpty()) {
            look.put(CLOTHES, clothes);
        }
        if (!color.isEmpty() && anyHat) {
            look.put(HAT_COLOR, color);
        } else if (!color.isEmpty() && anyClothes) {
            look.put(CLOTHES_COLOR, color);
        }
        if (look.isEmpty()) {
            String skin = key(SKIN_WORDS, clean);
            if (!skin.isEmpty()) {
                look.put(SKIN, skin);
            }
        }
        return look;
    }

    private static String key(List<List<String>> table, String clean) {
        for (List<String> one : table) {
            if (one.stream().skip(1).anyMatch(stem -> clean.contains(" " + stem))) {
                return one.get(0);
            }
        }
        return "";
    }
}
