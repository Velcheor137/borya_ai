package net.donila.friend.mixin;

import net.minecraft.server.level.ServerLevel;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ThrownSplashPotion.class)
public abstract class SplashPotionReaction {
    @Redirect(method = "onHitAsPotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mcfriend$lasting(LivingEntity target, MobEffectInstance effect, Entity source) {
        boolean applied = target.addEffect(effect, source);
        if (applied && target instanceof BoryaEntity && ((ThrownSplashPotion) (Object) this).getOwner() instanceof Player) {
            ((BoryaEntity) target).reactToPotion(effect.getEffect().value());
        }
        return applied;
    }

    @Redirect(method = "onHitAsPotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffect;applyInstantenousEffect(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"))
    private void mcfriend$instant(MobEffect effect, ServerLevel world, Entity source, Entity owner, LivingEntity target, int amplifier, double strength) {
        effect.applyInstantenousEffect(world, source, owner, target, amplifier, strength);
        if (target instanceof BoryaEntity && owner instanceof Player) {
            ((BoryaEntity) target).reactToPotion(effect);
        }
    }
}
