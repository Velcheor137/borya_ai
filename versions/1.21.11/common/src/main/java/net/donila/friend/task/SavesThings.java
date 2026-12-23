package net.donila.friend.task;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;

/** Runs for the things of the dead player: armour and tools first, never into lava and not to those who have killed them. */
public final class SavesThings implements Task {
    static final int RANK = 12;
    private static final double FAR = 100.0;
    private static final double ANGRY = 8.0;
    private static final int LONGEST = 1200;
    private static final int LATER = 200;
    private final Walk walk = new Walk();
    private ItemEntity aim;
    private boolean ended;
    private long notBefore;

    @Override
    public String name() {
        return "спасает твои вещи";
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
    public String why(BoryaEntity who) {
        return "игрок погиб, а вещи скоро пропадут";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        if (who.life().rescue.items.isEmpty() || !(who.level() instanceof ServerLevel world) || who.isSleeping() || who.perished() || who.inFaint() || world.getGameTime() < this.notBefore) {
            return false;
        }
        this.aim = this.next(who, world);
        return this.aim != null;
    }

    private ItemEntity next(BoryaEntity who, ServerLevel world) {
        List<ItemEntity> lying = who.life().rescue.items.stream().map(world::getEntity).filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast)
            .filter(one -> one.isAlive() && one.distanceTo(who) <= FAR).filter(Objects::nonNull).toList();
        List<ItemEntity> safe = lying.stream().filter(one -> safe(world, one)).toList();
        who.life().rescueWaits = safe.isEmpty() && !lying.isEmpty();
        return safe.stream().min(Comparator.comparingInt((ItemEntity one) -> one.getItem().isDamageableItem() ? 0 : 1).thenComparingDouble(who::distanceToSqr)).orElse(null);
    }

    private static boolean safe(ServerLevel world, ItemEntity one) {
        for (BlockPos p : BlockPos.betweenClosed(one.blockPosition().offset(-1, -1, -1), one.blockPosition().offset(1, 1, 1))) {
            if (world.getFluidState(p).is(FluidTags.LAVA)) {
                return false;
            }
        }
        return !one.isOnFire() && world.getEntitiesOfClass(Mob.class, one.getBoundingBox().inflate(ANGRY), mob -> mob.isAlive() && Threat.threat(mob)).isEmpty();
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        who.hurry(true);
        this.walk.begin(who, LONGEST);
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world) || this.aim == null || !this.aim.isAlive() || !who.life().rescue.items.contains(this.aim.getUUID())) {
            this.ended = true;
            return;
        }
        Walk.Result result = this.walk.tick(who, this.aim.blockPosition(), 2.0);
        if (result == Walk.Result.THERE) {
            who.life().rescue.take(this.aim);
            world.playSound(null, who.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.4F, 1.4F);
            this.ended = true;
        } else if (result == Walk.Result.NO) {
            this.notBefore = world.getGameTime() + LATER;
            this.ended = true;
        } else if (world.getGameTime() % 20L == 0L && !safe(world, this.aim)) {
            this.ended = true;
        }
    }

    @Override
    public void end(BoryaEntity who) {
        this.walk.stop(who);
        who.hurry(false);
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended;
    }
}
