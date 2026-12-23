package net.donila.friend.diagnostics;

/** Counts how long he wants to walk and does not get anywhere. */
public final class StuckGuard {
    static final int LONG = 600;
    static final double NEAR = 1.5;
    private double x;
    private double y;
    private double z;
    private int ticks;

    /**
     * @param walks he has a goal to walk to in this tick
     * @return {@code true} once in every half a minute on one spot
     */
    public boolean stuck(double nowX, double nowY, double nowZ, boolean walks) {
        double dx = nowX - this.x;
        double dy = nowY - this.y;
        double dz = nowZ - this.z;
        if (dx * dx + dy * dy + dz * dz > NEAR * NEAR) {
            this.x = nowX;
            this.y = nowY;
            this.z = nowZ;
            this.ticks = 0;
            return false;
        }
        if (walks && ++this.ticks >= LONG) {
            this.ticks = 0;
            return true;
        }
        return false;
    }
}
