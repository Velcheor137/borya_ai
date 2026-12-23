package net.donila.friend.task;

import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The way to one place for a small task: goes, tries again when he has stopped, gives up in time. */
final class Walk {
    private static final int AGAIN = 40;
    private static final int TRIES = 5;
    private int trip = -1;
    private int tries;
    private long until;
    private long again;

    enum Result {
        GO,
        THERE,
        NO
    }

    void begin(BoryaEntity who, int longest) {
        this.trip = -1;
        this.tries = 0;
        this.again = 0L;
        this.until = who.level().getGameTime() + longest;
    }

    Result tick(BoryaEntity who, BlockPos where, double near) {
        long now = who.level().getGameTime();
        if (who.position().distanceTo(Vec3.atBottomCenterOf(where)) <= near) {
            this.stop(who);
            return Result.THERE;
        }
        if (now >= this.until) {
            this.stop(who);
            return Result.NO;
        }
        if ((this.trip < 0 || who.trip() != this.trip || who.goalsMove() == null) && now >= this.again) {
            if (this.tries++ >= TRIES) {
                this.stop(who);
                return Result.NO;
            }
            who.sendTo(where);
            this.trip = who.trip();
            this.again = now + AGAIN;
        }
        return Result.GO;
    }

    void stop(BoryaEntity who) {
        if (this.trip >= 0 && who.trip() == this.trip) {
            who.stop();
        }
        this.trip = -1;
    }
}
