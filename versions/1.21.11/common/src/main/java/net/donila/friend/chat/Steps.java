package net.donila.friend.chat;

import java.util.UUID;

/** What is left of a request with several parts: «сходи за железом, а потом сделай меч». In memory only. */
record Steps(UUID player, String left, int done, int until) {
    static final int MOST = 4;
    static final int TICKS = 36000;
    static final int LONGEST = 200;

    /** @return {@code null} when nothing is left, or when the model goes round in circles */
    static Steps next(Steps before, UUID player, String then, int tick) {
        int done = before == null ? 1 : before.done() + 1;
        String left = ChatText.shorten(then, LONGEST);
        return left.isEmpty() || done > MOST ? null : new Steps(player, left, done, before == null ? tick + TICKS : before.until());
    }

    String line() {
        return "Раньше игрок просил сделать несколько дел по очереди. Прошлое дело закончено. Осталось: " + this.left
            + ". Начни следующее дело сейчас, а в then впиши, что останется после него. Если прошлое дело не вышло и без него дальше нельзя, скажи об этом, action — просто_сказать.";
    }
}
