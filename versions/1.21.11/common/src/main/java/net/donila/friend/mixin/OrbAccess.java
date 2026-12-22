package net.donila.friend.mixin;

import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ExperienceOrb.class)
public interface OrbAccess {
    @Invoker("setValue")
    void mcfriend$experience(int var1);
}
