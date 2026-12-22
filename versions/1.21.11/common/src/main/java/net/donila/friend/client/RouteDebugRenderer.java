package net.donila.friend.client;

import net.donila.friend.talk.Language;
import net.donila.friend.platform.Client;


import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.donila.friend.debug.RouteReport;
import net.donila.friend.entity.ModEntities;
import net.donila.friend.move.Move;
import net.donila.friend.move.Moves;
import net.donila.friend.move.Terrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@ClientOnly
public final class RouteDebugRenderer {
    private static final Map<Long, RouteReport> ROUTES = new HashMap<>();
    private static int mode;
    private static final float[] HUMAN = new float[]{0.75F, 0.45F, 1.0F};
    private static final float[] START = new float[]{1.0F, 1.0F, 1.0F};
    private static final float[] WALK_THROUGH = new float[]{1.0F, 1.0F, 1.0F};
    private static final float[] DIGGING = new float[]{0.62F, 0.42F, 0.22F};

    private static long key(RouteReport report) {
        return (long)report.entityId() << 8 | report.channel() & 0xFF;
    }

    private RouteDebugRenderer() {
    }

    public static int cycle() {
        mode = (mode + 1) % 3;
        return mode;
    }

    public static void accept(RouteReport report) {
        if (report.steps().isEmpty()) {
            ROUTES.remove(key(report));
        } else {
            ROUTES.put(key(report), report);
            clock(report);
        }
    }

    private static void clock(RouteReport report) {
        if (mode != 0 && report.cells() > 0) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                double perCell = report.millis() * 1000.0 / report.cells();
                client.player
                    .displayClientMessage(
                        Component.literal(
                            String.format(
                                Language.tr("%s  %.1f мс · %d клеток · %.0f мкс/клетка"),
                                Language.tr(report.channel() == 1 ? "Указка:" : "Ходок:"),
                                report.millis(),
                                report.cells(),
                                perCell
                            )
                        ),
                        true
                    );
            }
        }
    }

    public static void forget() {
        ROUTES.clear();
    }

    public static void render(Client.WorldRender context) {
        if (mode != 0 && !ROUTES.isEmpty()) {
            Minecraft client = Minecraft.getInstance();
            PoseStack stack = context.matrixStack();
            if (client.level != null && stack != null) {
                Vec3 camera = context.camera().position();
                MultiBufferSource consumers = context.consumers();

                for (Entry<Long, RouteReport> entry : ROUTES.entrySet()) {
                    Entity author = client.level.getEntity((int)(entry.getKey() >> 8));
                    if (author != null) {
                        RouteReport report = entry.getValue();
                        boolean owned = report.step() >= 0;
                        boolean human = report.channel() == 2;
                        stack.pushPose();
                        if (report.goal() != null) {
                            WorldDraw.text(
                                stack, consumers, Language.tr("ЦЕЛЬ"), report.goal().getX() + 0.5, report.goal().getY() + 1.2, report.goal().getZ() + 0.5, -1
                            );
                        }

                        if (mode == 2) {
                            List<BlockPos> steps = report.steps();

                            for (int i = 0; i < steps.size(); i++) {
                                BlockPos pos = steps.get(i);
                                WorldDraw.text(stack, consumers, String.valueOf(i), pos.getX() + 0.5, floor(pos) + 0.35, pos.getZ() + 0.5, -1);
                            }
                        }

                        stack.popPose();
                        stack.pushPose();
                        stack.translate(-camera.x, -camera.y, -camera.z);
                        BlockPos first = report.steps().isEmpty() ? null : report.steps().get(0);
                        Vec3 from = !owned && first != null
                            ? new Vec3(first.getX() + 0.5, first.getY() + 0.2, first.getZ() + 0.5)
                            : author.position().add(0.0, 0.5, 0.0);
                        draw(stack, consumers, report, from, human, owned);
                        stack.popPose();
                    }
                }
            }
        }
    }

    private static void draw(PoseStack stack, MultiBufferSource consumers, RouteReport report, Vec3 from, boolean human, boolean owned) {
        List<BlockPos> steps = report.steps();
        List<RouteDebugRenderer.Ghost> ghosts = new ArrayList<>();
        List<Vec3[]> threads = new ArrayList<>();
        List<BlockPos> cells = new ArrayList<>(3);
        List<Vec3> line = new ArrayList<>(steps.size() + 1);
        line.add(from);

        for (BlockPos pos : steps) {
            line.add(new Vec3(pos.getX() + 0.5, floor(pos) + 0.2, pos.getZ() + 0.5));
        }

        WorldDraw.strip(stack, consumers, line, new float[]{1.0F, 1.0F, 1.0F}, 0.9F, 3.0F);

        for (int i = 0; i < steps.size(); i++) {
            boolean passed = i <= report.step();
            float[] rgb = human ? HUMAN : (i == 0 ? START : colorOf(kindAt(report, i - 1)));
            BlockPos pos = steps.get(i);
            AABB shape = human ? new AABB(pos).deflate(0.25) : (owned ? tile(pos) : footing(pos));
            WorldDraw.fill(stack, consumers, shape, rgb[0], rgb[1], rgb[2], human ? 0.55F : (passed ? 0.15F : 0.55F));
            if (!human && i > 0) {
                BlockPos was = steps.get(i - 1);
                cells.clear();
                Moves.broken(Minecraft.getInstance().level, was, pos, height(), width(), Move.Kind.values()[kindAt(report, i - 1)], cells);
                if (!cells.isEmpty()) {
                    for (BlockPos cell : cells) {
                        ghosts.add(new RouteDebugRenderer.Ghost(new AABB(cell).inflate(0.006), DIGGING));
                    }

                    ghosts.add(
                        new RouteDebugRenderer.Ghost(
                            new AABB(pos.getX() + 0.18, pos.getY() + 0.03, pos.getZ() + 0.18, pos.getX() + 0.82, pos.getY() + 0.09, pos.getZ() + 0.82),
                            WALK_THROUGH
                        )
                    );
                    threads.add(
                        new Vec3[]{
                            new Vec3(was.getX() + 0.5, floor(was) + 0.06, was.getZ() + 0.5), new Vec3(pos.getX() + 0.5, pos.getY() + 0.06, pos.getZ() + 0.5)
                        }
                    );
                }
            }
        }

        if (report.goal() != null) {
            WorldDraw.fill(stack, consumers, new AABB(report.goal()).deflate(0.2), 1.0F, 1.0F, 1.0F, 0.35F);
        }

        if (consumers instanceof BufferSource source) {
            source.endBatch();
        }

        outline(stack, consumers, ghosts, threads);
    }

    private static int kindAt(RouteReport report, int index) {
        return index >= 0 && index < report.kinds().size() ? report.kinds().get(index) : 0;
    }

    private static double floor(BlockPos pos) {
        Minecraft client = Minecraft.getInstance();
        return client.level == null ? pos.getY() : Terrain.footHeight(client.level, pos);
    }

    private static AABB tile(BlockPos pos) {
        double y = floor(pos);
        return new AABB(pos.getX() + 0.2, y + 0.02, pos.getZ() + 0.2, pos.getX() + 0.8, y + 0.12, pos.getZ() + 0.8);
    }

    private static AABB footing(BlockPos pos) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return tile(pos);
        }

        double y = floor(pos);
        double east = Terrain.footingReach(client.level, pos, 1.0, 0.0);
        double west = Terrain.footingReach(client.level, pos, -1.0, 0.0);
        double south = Terrain.footingReach(client.level, pos, 0.0, 1.0);
        double north = Terrain.footingReach(client.level, pos, 0.0, -1.0);
        return new AABB(pos.getX() + 0.5 - west, y + 0.02, pos.getZ() + 0.5 - north, pos.getX() + 0.5 + east, y + 0.14, pos.getZ() + 0.5 + south);
    }

    private static float[] colorOf(int kind) {
        return switch (kind) {
            case 0 -> new float[]{0.25F, 1.0F, 0.35F};
            case 1 -> new float[]{0.3F, 0.8F, 1.0F};
            case 2 -> new float[]{1.0F, 0.9F, 0.2F};
            case 3 -> new float[]{1.0F, 0.55F, 0.15F};
            case 4 -> new float[]{1.0F, 0.2F, 0.5F};
            default -> new float[]{0.62F, 0.42F, 0.22F};
        };
    }

    private static double height() {
        return ModEntities.WALKER.getDimensions().height();
    }

    private static double width() {
        return ModEntities.WALKER.getDimensions().width();
    }

    private static void outline(PoseStack stack, MultiBufferSource consumers, List<RouteDebugRenderer.Ghost> ghosts, List<Vec3[]> threads) {
        if (!ghosts.isEmpty() || !threads.isEmpty()) {
            VertexConsumer buffer = consumers.getBuffer(WorldDraw.THROUGH);

            for (RouteDebugRenderer.Ghost ghost : ghosts) {
                WorldDraw.edges(buffer, stack.last(), ghost.box(), ghost.rgb(), 1.0F, 3.0F);
            }

            for (Vec3[] thread : threads) {
                WorldDraw.line(buffer, stack.last(), thread[0].x, thread[0].y, thread[0].z, thread[1].x, thread[1].y, thread[1].z, WALK_THROUGH, 1.0F, 3.0F);
            }

            WorldDraw.finish(consumers, WorldDraw.THROUGH);
        }
    }

    @ClientOnly
    private record Ghost(AABB box, float[] rgb) {
    }
}
