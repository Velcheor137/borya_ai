package net.donila.friend.client.mixin;

import java.util.Map;
import net.donila.friend.client.OwnState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game draws every {@code AvatarRenderState} as a player with the skin of Steve; ours belong to our own renderers. */
@Mixin(EntityRenderDispatcher.class)
public abstract class OwnStateRenderer {
    @Shadow
    private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;

    @Inject(
        method = "getRenderer(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)Lnet/minecraft/client/renderer/entity/EntityRenderer;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void mcfriend$own(EntityRenderState state, CallbackInfoReturnable<EntityRenderer<?, ?>> found) {
        if (state instanceof OwnState) {
            found.setReturnValue(this.renderers.get(state.entityType));
        }
    }
}
