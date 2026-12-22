package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import net.donila.friend.McFriend;
import net.donila.friend.face.Peeper;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

@ClientOnly
public class PeeperRenderer extends HumanoidMobRenderer<Peeper, AvatarRenderState, PlayerModel> {
    private static final Identifier SKIN = McFriend.id("textures/entity/borya2.png");

    public PeeperRenderer(Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.5F);
        this.addLayer(new FaceLayer(this));
    }

    public AvatarRenderState createRenderState() {
        return new OwnState();
    }

    public void extractRenderState(Peeper peeper, AvatarRenderState state, float partial) {
        super.extractRenderState(peeper, state, partial);
        ((OwnState)state).who = peeper;
        ((OwnState)state).partial = partial;
    }

    public Identifier getTextureLocation(AvatarRenderState state) {
        return SKIN;
    }
}
