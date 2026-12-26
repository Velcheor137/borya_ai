package net.donila.friend.task;

import java.util.Comparator;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** Sent out to train at night, he walks around the home and goes up to the monsters he can manage. The fight itself is {@link Fight}. */
public final class TrainsAlone implements Task {
    public static final String GOES = "Один? Ну ладно… Пойду, пусть монстры боятся.";
    private static final double NEAR_HOME = 64.0;
    private static final double AROUND = 24.0;
    private static final double SEEN = 32.0;
    /** A monster much lower or higher is in a cave or on a hill he does not see. */
    private static final double LEVEL = 6.0;
    private static final int LOOKS = 40;
    private Vec3 around;
    private int trip = -1;
    private int looksIn;
    private String makes = "";

    @Override
    public String name() {
        return "тренируется один";
    }

    @Override
    public int rank() {
        return 2;
    }

    @Override
    public String doing() {
        return this.makes;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        return who.mine().self().alone(who) && !who.isSleeping() && !who.inFaint() && !who.perished();
    }

    @Override
    public void begin(BoryaEntity who) {
        HomeMemory.Home home = who.home().home();
        Vec3 door = home == null ? null : new Vec3(home.x(), home.lower(), home.z());
        this.around = door != null && door.distanceTo(who.position()) <= NEAR_HOME ? door : who.position();
        this.trip = -1;
        this.looksIn = 0;
    }

    @Override
    public void tick(BoryaEntity who) {
        if (--this.looksIn > 0 || !(who.level() instanceof ServerLevel world)) {
            return;
        }
        this.looksIn = LOOKS;
        Mob prey = world.getEntitiesOfClass(Mob.class, who.getBoundingBox().inflate(SEEN, LEVEL, SEEN), m -> m instanceof Enemy && !(m instanceof NeutralMob) && m.isAlive()
                && m.position().distanceTo(this.around) <= AROUND + SEEN && world.canSeeSky(m.blockPosition()) && who.life().pact.allows(who, m) && Confidence.canManage(who, m))
            .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(who))).orElse(null);
        BlockPos where = null;
        if (prey != null) {
            this.makes = "идёт к врагу";
            where = prey.blockPosition();
        } else if (this.trip < 0 || who.trip() != this.trip) {
            this.makes = "ищет монстров";
            where = Spots.wander(world, Spots.of(world), who, this.around, 8.0, AROUND, AROUND, 16, 6);
        }
        if (where != null) {
            this.trip = who.sendTo(where) ? who.trip() : -1;
        }
    }

    @Override
    public boolean done(BoryaEntity who) {
        return !this.claims(who);
    }

    @Override
    public void end(BoryaEntity who) {
        if (this.trip >= 0 && who.trip() == this.trip) {
            who.stop();
        }
        this.trip = -1;
    }
}
