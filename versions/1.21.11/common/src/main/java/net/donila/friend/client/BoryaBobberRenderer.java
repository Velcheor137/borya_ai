package net.donila.friend.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.donila.friend.entity.BoryaBobber;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.platform.ClientOnly;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.client.renderer.entity.state.FishingHookRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Drawn by the game itself; only the end of the line is at the rod of Borya. */
@ClientOnly
public final class BoryaBobberRenderer extends EntityRenderer<BoryaBobber, FishingHookRenderState> {
    private final FishingHookRenderer game;

    public BoryaBobberRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.game = new FishingHookRenderer(context);
    }

    @Override
    public FishingHookRenderState createRenderState() {
        return new FishingHookRenderState();
    }

    @Override
    public void extractRenderState(BoryaBobber bobber, FishingHookRenderState state, float part) {
        super.extractRenderState(bobber, state, part);
        BoryaEntity who = bobber.whose();
        Vec3 at = bobber.getPosition(part).add(0.0, 0.25, 0.0);
        state.lineOriginOffset = who == null ? Vec3.ZERO : BoryaBobber.rod(who, who.getPosition(part)).subtract(at);
    }

    @Override
    public void submit(FishingHookRenderState state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        this.game.submit(state, pose, nodes, camera);
    }

    @Override
    protected boolean affectedByCulling(BoryaBobber bobber) {
        return false;
    }
}
