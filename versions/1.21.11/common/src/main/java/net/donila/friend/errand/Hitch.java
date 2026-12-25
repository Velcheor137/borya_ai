package net.donila.friend.errand;

/** What stands in his way right now, in words for the model. It lives for a couple of minutes and is not saved. */
public final class Hitch {
    static final long FORGET = 2400L;
    static final long TELL = 1200L;

    public enum Reason {
        NO_ROAD,
        DANGER,
        RAIN
    }

    private Reason reason;
    private String whereTo = "";
    private long since;
    private long seen;
    private boolean told;
    private long toldAt = Long.MIN_VALUE / 2;

    /** @param whereTo «к игроку», «на показанное место» */
    public void met(Reason reason, String whereTo, long now) {
        if (this.reason(now) != reason || !this.whereTo.equals(whereTo)) {
            this.reason = reason;
            this.whereTo = whereTo;
            this.since = now;
            this.told = false;
        }
        this.seen = now;
    }

    public void gone() {
        this.reason = null;
    }

    public Reason reason(long now) {
        if (this.reason != null && now - this.seen > FORGET) {
            this.reason = null;
        }
        return this.reason;
    }

    /** Once about each trouble and not oftener than once a minute; {@code true} means the caller tells it now. */
    public boolean timeToTell(long now) {
        if (this.reason(now) == null || this.told || now - this.toldAt < TELL) {
            return false;
        }
        this.told = true;
        this.toldAt = now;
        return true;
    }

    /** @param higher how many blocks the player is above him, negative when below */
    public String words(long now, int higher, int bricks) {
        if (this.reason(now) == null) {
            return "";
        }
        if (this.reason == Reason.DANGER) {
            return "рядом лава или огонь, Боря отходит от жара и ближе " + this.whereTo + " не подойдёт";
        }
        if (this.reason == Reason.RAIN) {
            return "идёт дождь, Боря под крышей и " + this.whereTo + " пойдёт, когда он кончится";
        }
        long seconds = (now - this.since) / 20L;
        return "нет дороги " + this.whereTo + (seconds >= 5L ? " уже " + seconds + " с" : "")
            + (Math.abs(higher) >= 2 ? ", игрок " + (higher > 0 ? "выше" : "ниже") + " на " + Math.abs(higher) : "")
            + (bricks > 0 ? ", блоки для моста и столба есть, но так тоже не пройти" : ", а блоков, чтобы построить мост или столб, у Бори нет");
    }

    /** The same in a ready line, for when there is no model to ask. */
    public String ready(int bricks) {
        return this.reason == Reason.RAIN ? "Там дождь! Я тут, под крышей. Кончится — догоню."
            : this.reason == Reason.DANGER ? "Ближе не подойду. Там горячо."
            : bricks > 0 ? "Не могу дойти. Дороги нет." : "Не могу дойти, и блоков на мостик нет. Кинь булыжника, штук десять, и я приду. Дашь?";
    }
}
