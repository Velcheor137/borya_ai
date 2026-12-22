package net.donila.friend.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

@ClientOnly
public final class Heads {
    private static final float ROD = 1.501F;

    private Heads() {
    }

    public static Vec3 where(Entity who2, float share2) {
        if (!(who2 instanceof LivingEntity alive && !alive.isBaby())) {
            return null;
        } else if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(who2) instanceof LivingEntityRenderer<?, ?, ?> aliveDraws)) {
            return null;
        } else {
            return where(aliveDraws, alive, share2);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Vec3 where(LivingEntityRenderer aliveDraws, LivingEntity alive, float share2) {
        EntityModel model = (EntityModel)aliveDraws.getModel();
        LivingEntityRenderState state = (LivingEntityRenderState)aliveDraws.createRenderState(alive, share2);
        model.setupAnim(state);
        PoseStack stack = new PoseStack();
        stack.translate(
            Mth.lerp(share2, alive.xo, alive.getX()),
            Mth.lerp(share2, alive.yo, alive.getY()),
            Mth.lerp(share2, alive.zo, alive.getZ())
        );
        stack.mulPose(Axis.YP.rotationDegrees(180.0F - state.bodyRot));
        stack.scale(-1.0F, -1.0F, 1.0F);
        stack.scale(state.scale, state.scale, state.scale);
        stack.translate(0.0F, -1.501F, 0.0F);
        Heads.Best best2 = new Heads.Best();
        if (model instanceof HeadedModel withHead) {
            goAround(withHead.getHead(), stack, best2, false);
        } else {
            goAround(model.root(), stack, best2, true);
        }

        return best2.volume < 0.0F ? null : new Vec3(best2.middle.x(), best2.middle.y(), best2.middle.z());
    }

    private static void goAround(ModelPart detail, PoseStack stack, Heads.Best best2, boolean onlyHead) {
        detail.visit(stack, (pose, path, number, cube) -> {
            if (!onlyHead || path.contains("head")) {
                float volume = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
                if (!(volume <= best2.volume)) {
                    best2.volume = volume;
                    best2.middle.set((cube.minX + cube.maxX) / 32.0F, (cube.minY + cube.maxY) / 32.0F, (cube.minZ + cube.maxZ) / 32.0F);
                    pose.pose().transformPosition(best2.middle);
                }
            }
        });
    }

    @ClientOnly
    private static final class Best {
        float volume = -1.0F;
        final Vector3f middle = new Vector3f();
    }
}
