package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.LivingEntity;

/** Снимок для отрисовки: с 1.21.2 рендер получает его вместо самой сущности. */
@ClientOnly
public class OwnState extends AvatarRenderState {
    public LivingEntity who;
    public float partial;
}
