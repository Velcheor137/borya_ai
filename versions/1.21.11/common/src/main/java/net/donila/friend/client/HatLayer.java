package net.donila.friend.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import net.donila.friend.platform.ClientOnly;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** The hat from {@link BoryaLook}. It sits above the eyes and gives way to a real helmet. */
@ClientOnly
final class HatLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final Map<BoryaLook.Hat, ModelPart> models = new EnumMap<>(BoryaLook.Hat.class);

    HatLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector draws, int light, AvatarRenderState state, float yaw, float pitch) {
        BoryaLook.Hat hat = BoryaLook.hat();
        if (hat == BoryaLook.Hat.NONE || state.isInvisible || !state.headEquipment.isEmpty()) {
            return;
        }
        pose.pushPose();
        this.getParentModel().head.translateAndRotate(pose);
        draws.submitModelPart(
            this.models.computeIfAbsent(hat, HatLayer::model), pose, RenderTypes.entityCutoutNoCull(BoryaLook.hatTexture()), light,
            LivingEntityRenderer.getOverlayCoords(state, 0.0F), null
        );
        pose.popPose();
    }

    static ModelPart model(BoryaLook.Hat hat) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        switch (hat) {
            case NONE -> {
            }
            case BEANIE -> {
                box(root, "crown", 0, 0, -4, -8.6F, -4, 8, 2, 8, 0.65F, 0, 0, 0);
                box(root, "cuff", 0, 12, -4, -7.7F, -4, 8, 1, 8, 0.9F, 0, 0, 0);
                box(root, "pompom", 0, 22, -1.5F, -12, -1.5F, 3, 3, 3, 0, 0, 0, 0);
            }
            case CAP -> {
                box(root, "crown", 0, 0, -4, -8.8F, -4, 8, 2, 8, 0.65F, 0, 0, 0);
                box(root, "visor", 0, 12, -4, -6.9F, -9, 8, 1, 5, 0, 0, 0, 0);
            }
            case STRAW -> {
                box(root, "brim", 0, 0, -7, -7, -7, 14, 1, 14, 0, 0, 0, 0);
                box(root, "crown", 0, 16, -4, -10, -4, 8, 3, 8, 0.6F, 0, 0, 0);
            }
            case SANTA -> {
                box(root, "band", 0, 0, -4, -7.7F, -4, 8, 1, 8, 0.9F, 0, 0, 0);
                box(root, "cone", 0, 10, -4, -10.5F, -4, 8, 3, 8, 0.4F, 0, 0, 0);
                PartDefinition bent = box(root, "bent", 0, 22, -3, -3, -3, 6, 3, 6, 0.2F, -10.5F, 0, 0.35F);
                PartDefinition tip = box(bent, "tip", 24, 22, -2, -3, -2, 4, 3, 4, 0.1F, -2.6F, 0, 0.7F);
                box(tip, "pompom", 44, 22, -1.5F, -2.5F, -1.5F, 3, 3, 3, 0, -2.6F, 0, 0);
            }
            case WIZARD -> {
                box(root, "brim", 0, 0, -7, -7, -7, 14, 1, 14, 0, 0, 0, 0);
                box(root, "cone", 0, 16, -4, -10.5F, -4, 8, 4, 8, 0.5F, 0, 0, 0);
                PartDefinition middle = box(root, "middle", 0, 29, -3, -4, -3, 6, 4, 6, 0.1F, -10.8F, -0.15F, 0);
                PartDefinition upper = box(middle, "upper", 24, 29, -2, -4, -2, 4, 4, 4, 0, -3.8F, -0.3F, 0);
                box(upper, "tip", 40, 29, -1, -3, -1, 2, 3, 2, 0, -3.8F, -0.4F, 0);
            }
            case CROWN -> box(root, "ring", 0, 0, -4, -10, -4, 8, 3, 8, 0.75F, 0, 0, 0);
        }
        return LayerDefinition.create(mesh, BoryaLook.SIZE, BoryaLook.SIZE).bakeRoot();
    }

    /** One box of a hat; {@code lift} and the turns place it on the box below. */
    private static PartDefinition box(
        PartDefinition on, String name, int u, int v, float x, float y, float z, int w, int h, int d, float grow, float lift, float back, float aside
    ) {
        return on.addOrReplaceChild(
            name,
            CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow)),
            PartPose.offsetAndRotation(0.0F, lift, 0.0F, back, 0.0F, aside)
        );
    }
}
