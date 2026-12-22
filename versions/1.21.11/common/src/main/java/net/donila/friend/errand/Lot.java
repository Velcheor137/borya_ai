package net.donila.friend.errand;

import java.util.List;
import java.util.Locale;
import java.util.function.IntUnaryOperator;

/** A coin, a dice and rock-paper-scissors. */
public final class Lot {
    private static final int DICE = 6;
    private static final List<String> HANDS = List.of("камень", "ножницы", "бумага");

    private Lot() {
    }

    /**
     * @param chance gives a number from zero up to its argument, not including it
     * @return what Borya says, or an empty string when there is no such game
     */
    public static String play(String game, int sides, IntUnaryOperator chance) {
        String word = game.toLowerCase(Locale.ROOT);
        if (word.startsWith("монет")) {
            return chance.applyAsInt(2) == 0 ? "Орёл!" : "Решка!";
        }
        if (word.startsWith("куби")) {
            return "Выпало " + (chance.applyAsInt(sides > 1 ? sides : DICE) + 1) + ".";
        }
        int player = HANDS.indexOf(word);
        if (player < 0) {
            return "";
        }
        int borya = chance.applyAsInt(HANDS.size());
        String shown = "У меня " + HANDS.get(borya) + ". ";
        // Each hand beats the next one in the list.
        return shown + (borya == player ? "Ничья." : (borya + 1) % HANDS.size() == player ? "Я выиграл!" : "Ты выиграл. Ещё раз?");
    }
}
