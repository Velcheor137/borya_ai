package net.donila.friend.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The bobber of Borya: that of the game works for players only. It has no life of its own, his task moves it; never saved. */
public final class BoryaBobber extends Entity {
    private static final EntityDataAccessor<Integer> WHOSE = SynchedEntityData.defineId(BoryaBobber.class, EntityDataSerializers.INT);

    public BoryaBobber(EntityType<? extends BoryaBobber> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void whose(BoryaEntity who) {
        this.entityData.set(WHOSE, who.getId());
    }

    /** @return {@code null} when Borya is out of sight */
    public BoryaEntity whose() {
        return this.level().getEntity(this.entityData.get(WHOSE)) instanceof BoryaEntity borya ? borya : null;
    }

    /** The end of the rod: from here the line goes. */
    public static Vec3 rod(BoryaEntity who, Vec3 feet) {
        double turn = Math.toRadians(who.yBodyRot);
        double ahead = 0.9;
        double side = who.isLeftHanded() ? 0.35 : -0.35;
        return feet.add(-Math.sin(turn) * ahead + Math.cos(turn) * side, 1.55, Math.cos(turn) * ahead + Math.sin(turn) * side);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && (this.whose() == null || !this.whose().isAlive())) {
            this.discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WHOSE, 0);
    }

    @Override
    public boolean hurtServer(ServerLevel world, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
