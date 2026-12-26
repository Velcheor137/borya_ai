package net.donila.friend.mixin;

import java.util.List;
import net.donila.friend.life.Repair;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before a monster's blast takes the blocks away; dynamite is the player's own doing. */
@Mixin(ServerExplosion.class)
public abstract class ExplosionRemembered {
    @Inject(method = "interactWithBlocks", at = @At("HEAD"))
    private void mcfriend$remember(List<BlockPos> cells, CallbackInfo info) {
        ServerExplosion blast = (ServerExplosion)(Object)this;
        Entity source = blast.getDirectSourceEntity();
        if (source instanceof Creeper || source instanceof LargeFireball || source instanceof WitherSkull || source instanceof WitherBoss) {
            Repair.blown(blast.level(), cells);
        }
    }
}
