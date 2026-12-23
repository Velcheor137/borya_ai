package net.donila.friend.module.emotecraft;

/** Short gestures sent as entity events to tracking clients. */
public enum BoryaGesture {
    WAVE(90, 24),
    DANCE(91, 40),
    CHEER(92, 22),
    STRETCH(93, 30),
    NOD(94, 20),
    SHAKE(95, 20),
    POINT(96, 50);

    private final byte event;
    private final int duration;

    BoryaGesture(int event, int duration) {
        this.event = (byte) event;
        this.duration = duration;
    }

    public byte event() {
        return this.event;
    }

    public int duration() {
        return this.duration;
    }

    public static BoryaGesture fromEvent(byte event) {
        switch (event) {
            case 90: return WAVE;
            case 91: return DANCE;
            case 92: return CHEER;
            case 93: return STRETCH;
            case 94: return NOD;
            case 95: return SHAKE;
            case 96: return POINT;
            default: return null;
        }
    }
}
