package net.donila.friend.chat;

import java.util.Locale;

/** Small word helpers shared by the talk, the memories and the orders. */
public final class ChatText {
    /** Wood names the player uses, and the beginning of the matching log id. */
    private static final String[][] WOODS = {
        {"тёмный дуб", "темный дуб", "тёмного дуба", "темного дуба", "dark_oak"},
        {"бледный дуб", "бледного дуба", "pale_oak"},
        {"дуб", "oak"},
        {"берёз", "берез", "birch"},
        {"ель", "ели", "ёлк", "елк", "елов", "spruce"},
        {"джунгл", "тропическ", "jungle"},
        {"акац", "acacia"},
        {"мангр", "mangrove"},
        {"вишн", "сакур", "cherry"}
    };

    private ChatText() {
    }

    /** Russian text costs about one token per three characters; an estimate is enough to keep a limit. */
    public static int tokens(String text) {
        return (text.length() + 2) / 3;
    }

    /** «на северо-восток, блоков 140, ниже на 40»: which way to go for the given shift. */
    public static String way(double dx, double dy, double dz) {
        String[] sides = {"на север", "на северо-восток", "на восток", "на юго-восток", "на юг", "на юго-запад", "на запад", "на северо-запад"};
        long far = Math.round(Math.hypot(dx, dz));
        long high = Math.round(Math.abs(dy));
        String side = far < 3L ? "прямо тут" : sides[Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0), 8)] + ", блоков " + far;
        return side + (high < 3L ? "" : (dy > 0.0 ? ", выше на " : ", ниже на ") + high);
    }

    public static String shorten(String text, int most) {
        String clean = text == null ? "" : text.replaceAll("\\s+", " ").strip();
        return clean.length() <= most ? clean : clean.substring(0, most - 1).strip() + "…";
    }

    /** Id of the wood such as {@code oak}, or an empty string when no known wood is named. */
    public static String wood(String words) {
        String clean = words == null ? "" : words.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]+", " ").strip();
        if (clean.isEmpty()) {
            return "";
        }
        for (String[] kind : WOODS) {
            String id = kind[kind.length - 1];
            if (clean.equals(id.replace('_', ' '))) {
                return id;
            }
            for (int i = 0; i < kind.length - 1; i++) {
                // From the beginning of a word: «если» is not «ели».
                if ((" " + clean).contains(" " + kind[i])) {
                    return id;
                }
            }
        }
        return "";
    }

    public static String woodWord(String id) {
        return switch (id) {
            case "oak" -> "дуб";
            case "dark_oak" -> "тёмный дуб";
            case "pale_oak" -> "бледный дуб";
            case "birch" -> "берёза";
            case "spruce" -> "ель";
            case "jungle" -> "тропическое дерево";
            case "acacia" -> "акация";
            case "mangrove" -> "мангровое дерево";
            case "cherry" -> "вишня";
            default -> "любое дерево";
        };
    }
}
