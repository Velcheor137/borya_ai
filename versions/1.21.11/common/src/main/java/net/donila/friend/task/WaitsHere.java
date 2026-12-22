package net.donila.friend.task;

import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** «Жди здесь»: stays where he was told and does not begin work of his own. */
public final class WaitsHere implements Task {
    static final int RANK = 4;
    private static final double AWAY = 3.0;
    private final Parcel feet = new Parcel();
    private BlockPos where;
    private Player you;

    @Override
    public String name() {
        return "ждёт на месте";
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        return who.waits() && !who.isSleeping() && !who.inFaint();
    }

    @Override
    public void begin(BoryaEntity who) {
        who.stop();
        this.feet.reset();
        this.where = who.blockPosition();
    }

    @Override
    public void tick(BoryaEntity who) {
        if (who.position().distanceTo(this.where.getBottomCenter()) > AWAY) {
            this.feet.toward(who, this.where, this.where.getBottomCenter(), 1.0);
        }
        Player near = who.level().getNearestPlayer(who, 12.0);
        if (near != this.you) {
            Gaze.release2(who, this.you);
            this.you = near;
        }
        if (near != null) {
            Gaze.eye3(who, near);
        }
    }

    @Override
    public void end(BoryaEntity who) {
        who.stop();
        Gaze.release2(who, this.you);
        this.you = null;
    }

    @Override
    public boolean done(BoryaEntity who) {
        return !who.waits() || who.isSleeping();
    }
}
