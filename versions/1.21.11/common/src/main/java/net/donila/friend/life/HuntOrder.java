package net.donila.friend.life;

import java.util.UUID;

/** Animals the player has asked about: to find them, or to hunt. Not saved: after a restart they are somewhere else. */
public final class HuntOrder {
    public final UUID whose;
    /** The kind in the player's words, empty for any. */
    public final String kind;
    /** How many to hunt, zero when they are only to be found. */
    public final int number;
    public int killed;
    public boolean back;

    public HuntOrder(UUID whose, String kind, int number) {
        this.whose = whose;
        this.kind = kind;
        this.number = number;
    }
}
