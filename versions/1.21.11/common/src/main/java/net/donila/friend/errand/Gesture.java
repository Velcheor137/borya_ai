package net.donila.friend.errand;

/** What Borya can show without words. */
public enum Gesture {
    NOD("кивнуть", 24),
    SHAKE("помотать_головой", 24),
    WAVE("помахать", 30),
    JUMP("попрыгать", 40),
    SPIN("покружиться", 40),
    MEOW("мяукнуть", 10),
    SIT("присесть", 80),
    STRETCH("потянуться", 40),
    DANCE("потанцевать", 100);

    public final String id;
    public final int ticks;

    Gesture(String id, int ticks) {
        this.id = id;
        this.ticks = ticks;
    }

    public static Gesture of(String id) {
        for (Gesture one : values()) {
            if (one.id.equals(id)) {
                return one;
            }
        }
        return null;
    }
}
