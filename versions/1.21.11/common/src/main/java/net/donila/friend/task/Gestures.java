package net.donila.friend.task;

import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Gesture;
import net.donila.friend.module.emotecraft.BoryaGesture;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Nods, waves, jumps and dances when asked. */
public final class Gestures implements Task {
    static final int RANK = 11;
    private static final int BEAT = 5;
    private Gesture now;
    private int from;

    @Override
    public String name() {
        return "дурачится";
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        return who.askedGesture() != null && !who.isSleeping() && !who.inFaint();
    }

    @Override
    public void begin(BoryaEntity who) {
        this.now = who.askedGesture();
        this.from = who.tickCount;
        who.stop();
        BoryaGesture animated = switch (this.now) {
            case WAVE -> BoryaGesture.WAVE;
            case JUMP -> BoryaGesture.CHEER;
            case STRETCH -> BoryaGesture.STRETCH;
            default -> null;
        };
        if (animated != null) {
            who.startGesture(animated);
        }
        if (this.now == Gesture.MEOW) {
            who.level().playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.CAT_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.95F + who.getRandom().nextFloat() * 0.2F);
        }
    }

    @Override
    public void tick(BoryaEntity who) {
        int tick = who.tickCount - this.from;
        boolean beat = tick % BEAT == 0;
        boolean odd = tick / BEAT % 2 == 1;
        switch (this.now) {
            case NOD -> {
                if (beat) {
                    this.head(who, 0.0F, odd ? 0.8 : -1.6);
                }
            }
            case SHAKE -> {
                if (beat) {
                    this.head(who, odd ? 40.0F : -40.0F, 0.0);
                }
            }
            case JUMP -> jump(who);
            case SPIN -> spin(who);
            case SIT -> who.crouch2();
            case DANCE -> {
                who.startGesture(BoryaGesture.DANCE);
                if (tick / 20 % 3 == 2) {
                    spin(who);
                }
            }
            case WAVE, STRETCH, MEOW -> {
            }
        }
    }

    private void head(BoryaEntity who, float aside, double up) {
        float yaw = (who.yBodyRot + aside) * Mth.DEG_TO_RAD;
        who.eyes().lookHead(who.getEyePosition().add(new Vec3(-Mth.sin(yaw) * 3.0, up, Mth.cos(yaw) * 3.0)), BEAT + 2);
    }

    private static void jump(BoryaEntity who) {
        if (who.onGround()) {
            who.getJumpControl().jump();
        }
    }

    private static void spin(BoryaEntity who) {
        float yaw = who.getYRot() + 18.0F;
        who.setYRot(yaw);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
    }

    @Override
    public void end(BoryaEntity who) {
        who.askedGesture(null);
    }

    @Override
    public boolean done(BoryaEntity who) {
        return who.askedGesture() != this.now || who.tickCount - this.from >= this.now.ticks;
    }
}
