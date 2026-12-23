package net.donila.friend.task;

import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.life.Chore;
import net.minecraft.world.phys.Vec3;

/** Goes and does the little things his habits have thought of. */
public final class DoesChore implements Task {
    static final int RANK = 11;
    private static final int LONGEST = 600;
    private final Walk walk = new Walk();
    private Chore now;
    private boolean ended;

    @Override
    public String name() {
        return this.now == null ? "мелкое дело" : this.now.name();
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public String doing() {
        return "";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        Chore next = who.life().chores.peek();
        while (next != null && (who.level().getGameTime() > next.until() || !next.still().getAsBoolean())) {
            who.life().chores.poll();
            next = who.life().chores.peek();
        }
        return next != null && !who.isSleeping() && !who.perished() && !who.inFaint();
    }

    @Override
    public void begin(BoryaEntity who) {
        this.now = who.life().chores.peek();
        this.ended = this.now == null;
        this.walk.begin(who, LONGEST);
    }

    @Override
    public void tick(BoryaEntity who) {
        if (this.ended || !this.now.still().getAsBoolean()) {
            this.ended = true;
            who.life().chores.remove(this.now);
            return;
        }
        Walk.Result result = this.walk.tick(who, this.now.where(), this.now.near());
        if (result == Walk.Result.GO) {
            return;
        }
        who.life().chores.remove(this.now);
        this.ended = true;
        if (result == Walk.Result.THERE) {
            Gaze.eye3(who, Vec3.atCenterOf(this.now.where()));
            this.now.act().run();
        } else {
            McFriend.LOGGER.info("Боря: «{}» — до {} не дойти", this.now.name(), this.now.where().toShortString());
        }
    }

    @Override
    public void end(BoryaEntity who) {
        this.walk.stop(who);
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended;
    }
}
