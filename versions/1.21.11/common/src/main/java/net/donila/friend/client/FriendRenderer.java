package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import net.donila.friend.entity.FriendEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

@ClientOnly
public class FriendRenderer extends HumanoidMobRenderer<FriendEntity, AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public FriendRenderer(Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    public Identifier getTextureLocation(AvatarRenderState state) {
        return TEXTURE;
    }
}
