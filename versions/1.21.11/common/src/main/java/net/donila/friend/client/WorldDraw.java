package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.donila.friend.McFriend;
import net.donila.friend.platform.Platform;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Пометки поверх мира: заливка, линии и подписи. Координаты уже относительно камеры, их сдвигает стопка матриц. */
@ClientOnly
final class WorldDraw {
    private static final RenderPipeline LINES_THROUGH = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
        .withLocation(McFriend.id("pipeline/lines_through"))
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .build();
    /** Линии, видимые сквозь блоки. */
    static final RenderType THROUGH = RenderType.create("mcfriend_lines_through", RenderSetup.builder(LINES_THROUGH).createRenderSetup());

    static {
        if (Platform.get().isModLoaded("iris")) {
            irisDraws(RenderPipelines.DEBUG_FILLED_BOX, "BASIC");
            irisDraws(LINES_THROUGH, "LINES");
        }
    }

    private WorldDraw() {
    }

    /** С шейдерами Iris рисует только то, чему назначена его программа, а этим двум он сам её не назначает. */
    private static void irisDraws(RenderPipeline what, String program) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Class<?> programs = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            api.getMethod("assignPipeline", RenderPipeline.class, programs)
                .invoke(api.getMethod("getInstance").invoke(null), what, programs.getField(program).get(null));
        } catch (ReflectiveOperationException | RuntimeException e) {
            McFriend.LOGGER.warn("Iris: не назначить программу для {}", what.getLocation(), e);
        }
    }

    static void fill(PoseStack stack, MultiBufferSource consumers, AABB box, float r, float g, float b, float a) {
        VertexConsumer buffer = consumers.getBuffer(RenderTypes.debugFilledBox());
        Pose pose = stack.last();
        float x0 = (float)box.minX;
        float y0 = (float)box.minY;
        float z0 = (float)box.minZ;
        float x1 = (float)box.maxX;
        float y1 = (float)box.maxY;
        float z1 = (float)box.maxZ;
        float[][] corners = {
            {x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1},
            {x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0},
            {x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0},
            {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1},
            {x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0},
            {x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}
        };

        for (float[] at : corners) {
            buffer.addVertex(pose, at[0], at[1], at[2]).setColor(r, g, b, a);
        }
    }

    static void line(
        VertexConsumer buffer, Pose pose, double x1, double y1, double z1, double x2, double y2, double z2, float[] rgb, float alpha, float width
    ) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(length < 1.0E-9)) {
            float nx = (float)(dx / length);
            float ny = (float)(dy / length);
            float nz = (float)(dz / length);
            buffer.addVertex(pose, (float)x1, (float)y1, (float)z1).setColor(rgb[0], rgb[1], rgb[2], alpha).setNormal(pose, nx, ny, nz).setLineWidth(width);
            buffer.addVertex(pose, (float)x2, (float)y2, (float)z2).setColor(rgb[0], rgb[1], rgb[2], alpha).setNormal(pose, nx, ny, nz).setLineWidth(width);
        }
    }

    static void edges(VertexConsumer buffer, Pose pose, AABB b, float[] rgb, float alpha, float width) {
        double[][] corners = new double[][]{{b.minX, b.minZ}, {b.maxX, b.minZ}, {b.maxX, b.maxZ}, {b.minX, b.maxZ}};

        for (int i = 0; i < 4; i++) {
            double[] a = corners[i];
            double[] c = corners[(i + 1) % 4];
            line(buffer, pose, a[0], b.minY, a[1], c[0], b.minY, c[1], rgb, alpha, width);
            line(buffer, pose, a[0], b.maxY, a[1], c[0], b.maxY, c[1], rgb, alpha, width);
            line(buffer, pose, a[0], b.minY, a[1], a[0], b.maxY, a[1], rgb, alpha, width);
        }
    }

    static void strip(PoseStack stack, MultiBufferSource consumers, List<Vec3> points, float[] rgb, float alpha, float width) {
        VertexConsumer buffer = consumers.getBuffer(RenderTypes.linesTranslucent());

        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i - 1);
            Vec3 b = points.get(i);
            line(buffer, stack.last(), a.x, a.y, a.z, b.x, b.y, b.z, rgb, alpha, width);
        }

        finish(consumers, RenderTypes.linesTranslucent());
    }

    static void finish(MultiBufferSource consumers, RenderType type) {
        if (consumers instanceof BufferSource source) {
            source.endBatch(type);
        }
    }

    static void text(PoseStack stack, MultiBufferSource consumers, String text, double x, double y, double z, int color) {
        text(stack, consumers, text, x, y, z, color, 0.02F);
    }

    static void text(PoseStack stack, MultiBufferSource consumers, String text, double x, double y, double z, int color, float scale) {
        Minecraft client = Minecraft.getInstance();
        Camera camera = client.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        Font font = client.font;
        stack.pushPose();
        stack.translate(x - eye.x, y - eye.y + 0.07, z - eye.z);
        stack.mulPose(camera.rotation());
        stack.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2.0F, 0.0F, color, false, stack.last().pose(), consumers, DisplayMode.NORMAL, 0, 15728880);
        stack.popPose();
    }
}
