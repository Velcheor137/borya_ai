package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.vertex.PoseStack;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.module.exposure.ExposurePose;
import net.donila.friend.entity.WalkerEntity;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

@ClientOnly
public class BoryaRenderer extends WalkerRenderer {
    public BoryaRenderer(Context context) {
        super(context, BoryaSkins.byId(BoryaSkins.DEFAULT_ID).texture(), new BoryaModel(BoryaModel.createBodyLayer().bakeRoot()));
        this.addLayer(new FaceLayer(this));
        this.addLayer(
            new HumanoidArmorLayer<>(
                this,
                ArmorModelSet.bake(ModelLayers.PLAYER_SLIM_ARMOR, context.getModelSet(), part -> new PlayerModel(part, true)),
                context.getEquipmentRenderer()
            )
        );
    }

    public Identifier getTextureLocation(AvatarRenderState state) {
        return BoryaSkins.get().texture();
    }

    protected ArmPose getArmPose(WalkerEntity who, HumanoidArm arm) {
        if (arm == HumanoidArm.RIGHT) {
            return who.isUsingItem() && who.getUseItem().is(Items.BOW) ? ArmPose.BOW_AND_ARROW : ArmPose.EMPTY;
        }

        return who.isUsingItem() && who.getUsedItemHand() == InteractionHand.OFF_HAND && who.getUseItem().is(Items.SHIELD) ? ArmPose.BLOCK : ArmPose.EMPTY;
    }

    public Vec3 getRenderOffset(AvatarRenderState state) {
        return state.isCrouching ? new Vec3(0.0, -0.125, 0.0) : super.getRenderOffset(state);
    }

    public void extractRenderState(WalkerEntity who, AvatarRenderState state, float share2Frame) {
        Vec3 camera = who instanceof BoryaEntity borya ? ExposurePose.toward(borya) : null;
        if (camera != null && who instanceof BoryaEntity borya) {
            float head = who.yHeadRot;
            float lastHead = who.yHeadRotO;
            float pitch = who.getXRot();
            float lastPitch = who.xRotO;
            try {
                ExposurePose.face(borya, camera);
                super.extractRenderState(who, state, share2Frame);
            } finally {
                who.yHeadRot = head;
                who.yHeadRotO = lastHead;
                who.setXRot(pitch);
                who.xRotO = lastPitch;
            }
        } else {
            super.extractRenderState(who, state, share2Frame);
        }
    }

    public void submit(AvatarRenderState state, PoseStack pose, SubmitNodeCollector draws, CameraRenderState camera) {
        super.submit(state, pose, draws, camera);
        if (BubbleHud.aboveHead()) {
            Bubbles.draw(((OwnState)state).who, pose, draws, camera);
        }
    }
}
