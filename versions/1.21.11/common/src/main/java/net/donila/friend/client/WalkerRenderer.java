package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.donila.friend.entity.WalkerEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

@ClientOnly
public class WalkerRenderer extends HumanoidMobRenderer<WalkerEntity, AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/player/slim/alex.png");
    private final Identifier skin;

    public WalkerRenderer(Context context) {
        this(context, TEXTURE);
    }

    protected WalkerRenderer(Context context, Identifier skin) {
        this(context, skin, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true));
    }

    protected WalkerRenderer(Context context, Identifier skin, PlayerModel model) {
        super(context, model, 0.5F);
        this.skin = skin;
    }

    public AvatarRenderState createRenderState() {
        return new OwnState();
    }

    public void extractRenderState(WalkerEntity walker, AvatarRenderState state, float partial) {
        super.extractRenderState(walker, state, partial);
        ((OwnState)state).who = walker;
        ((OwnState)state).partial = partial;
    }

    public Identifier getTextureLocation(AvatarRenderState state) {
        return this.skin;
    }

    protected void setupRotations(AvatarRenderState state, PoseStack stack, float bodyRot, float scale) {
        super.setupRotations(state, stack, bodyRot, scale);
        if (state.swimAmount > 0.0F) {
            float lie = state.isInWater ? -90.0F - state.xRot : -90.0F;
            stack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(state.swimAmount, 0.0F, lie)));
            if (state.isVisuallySwimming) {
                stack.translate(0.0F, -1.0F, 0.3F);
            }
        }
    }
}
