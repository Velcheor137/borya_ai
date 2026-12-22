package net.donila.friend.client;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.donila.friend.platform.Client;

import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import net.donila.friend.platform.Platform;
import net.donila.friend.home.HomeGuess;
import net.donila.friend.home.HomeZones;
import net.donila.friend.home.PlacedAsk;
import net.donila.friend.home.PlacedMarks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

@ClientOnly
public final class PlacedRenderer {
    private static final int AROUND_SHORT = 48;
    private static final int EVERY = 20;
    private static final float[] COLOR = new float[]{1.0F, 0.78F, 0.25F};
    private static int mode2;
    private static int wait2;
    private static LongOpenHashSet cell2 = new LongOpenHashSet();
    private static int[] rib = new int[0];
    private static List<HomeZones.Zone> zones2 = List.of();

    private PlacedRenderer() {
    }

    public static int toggle() {
        mode2 = (mode2 + 1) % 3;
        wait2 = 0;
        if (mode2 == 0) {
            forget();
        }

        return mode2;
    }

    public static boolean toggleZones() {
        mode2 = mode2 == 2 ? 0 : 2;
        wait2 = 0;
        if (mode2 == 0) {
            forget();
        }

        return mode2 == 2;
    }

    public static void forget() {
        cell2 = new LongOpenHashSet();
        rib = new int[0];
        zones2 = List.of();
    }

    public static void tick(Minecraft client) {
        if (mode2 != 0 && client.player != null && client.getConnection() != null) {
            if (--wait2 <= 0) {
                wait2 = 20;
                Platform.get().sendToServer(new PlacedAsk(48));
            }
        }
    }

    public static void accept(PlacedMarks marks) {
        if (mode2 != 0) {
            LongOpenHashSet newOnes = new LongOpenHashSet(marks.cells());
            if (!newOnes.equals(cell2)) {
                cell2 = newOnes;
                rib = outline(newOnes);
            }
        }
    }

    public static void accept(HomeZones scores) {
        if (mode2 != 0) {
            zones2 = scores.zones2();
            Minecraft client = Minecraft.getInstance();
            if (mode2 == 2 && client.player != null) {
                HomeZones.Zone here = insideWhich(client.player.getX(), client.player.getZ());
                String text;
                if (here == null) {
                    boolean hasHome = zones2.stream().anyMatch(z2 -> z2.borya() == HomeZones.HOME_ROLE);
                    boolean hasCamp = zones2.stream().anyMatch(z2 -> z2.borya() == HomeZones.CAMP_ROLE);
                    text = "[дом] Вне зон (дом: " + (hasHome ? "есть" : "нет") + ", времянка: " + (hasCamp ? "есть" : "нет") + ")";
                } else if (here.borya() == HomeZones.HOME_ROLE) {
                    text = "[дом] Ты в: ГЛАВНЫЙ ДОМ (зелёный)";
                } else if (here.borya() == HomeZones.CAMP_ROLE) {
                    text = "[дом] Ты в: ВРЕМЯНКА (оранжевый)";
                } else if (here.borya() == HomeZones.OLD_HOME_ROLE) {
                    text = "[дом] Ты в: СТАРЫЙ ДОМ (красный)";
                } else {
                    text = "[дом] Вне зон";
                }
                client.player.displayClientMessage(Component.literal(text), true);
            }
        }
    }

    private static HomeZones.Zone insideWhich(double px, double pz) {
        HomeZones.Zone special = null;
        for (HomeZones.Zone z2 : zones2) {
            if (inside(z2, px, pz)) {
                special = z2;
                if (z2.borya() == HomeZones.HOME_ROLE) {
                    return z2;
                }
            }
        }
        return special;
    }

    private static HomeZones.Zone where(double px, double pz) {
        HomeZones.Zone nearest = null;
        double better = Double.MAX_VALUE;

        HomeZones.Zone special = null;
        for (HomeZones.Zone z2 : zones2) {
            if (z2.borya() >= HomeZones.HOME_ROLE && inside(z2, px, pz)) {
                special = z2;
                if (z2.borya() == HomeZones.HOME_ROLE) {
                    return z2;
                }
            }
        }
        if (special != null) {
            return special;
        }

        for (HomeZones.Zone z2 : zones2) {
            if (inside(z2, px, pz)) {
                return z2;
            }

            double cx = 0.0;
            double cz = 0.0;

            for (int i = 0; i < z2.x().length; i++) {
                cx += z2.x()[i] / z2.x().length;
                cz += z2.z()[i] / z2.z().length;
            }

            double d3 = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
            if (d3 < better) {
                better = d3;
                nearest = z2;
            }
        }

        return nearest;
    }

    private static boolean inside(HomeZones.Zone z2, double px, double pz) {
        int n = z2.x().length;

        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            if ((z2.x()[j] - z2.x()[i]) * (pz - z2.z()[i]) - (z2.z()[j] - z2.z()[i]) * (px - z2.x()[i]) < 0.0) {
                return false;
            }
        }

        return true;
    }

    public static int[] outline(LongOpenHashSet s) {
        IntArrayList out = new IntArrayList();
        LongOpenHashSet[] saw = new LongOpenHashSet[]{new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};
        LongIterator var3 = s.iterator();

        while (var3.hasNext()) {
            long toward = (Long)var3.next();
            int x = BlockPos.getX(toward);
            int y = BlockPos.getY(toward);
            int z = BlockPos.getZ(toward);

            for (int axis = 0; axis < 3; axis++) {
                for (int a = 0; a <= 1; a++) {
                    for (int b = 0; b <= 1; b++) {
                        int ex = x + (axis == 0 ? 0 : a);
                        int ey = y + (axis == 1 ? 0 : (axis == 0 ? a : b));
                        int ez = z + (axis == 2 ? 0 : b);
                        if (saw[axis].add(BlockPos.asLong(ex, ey, ez))) {
                            boolean p00;
                            boolean p10;
                            boolean p01;
                            boolean p11;
                            if (axis == 0) {
                                p00 = s.contains(BlockPos.asLong(ex, ey - 1, ez - 1));
                                p10 = s.contains(BlockPos.asLong(ex, ey, ez - 1));
                                p01 = s.contains(BlockPos.asLong(ex, ey - 1, ez));
                                p11 = s.contains(BlockPos.asLong(ex, ey, ez));
                            } else if (axis == 1) {
                                p00 = s.contains(BlockPos.asLong(ex - 1, ey, ez - 1));
                                p10 = s.contains(BlockPos.asLong(ex, ey, ez - 1));
                                p01 = s.contains(BlockPos.asLong(ex - 1, ey, ez));
                                p11 = s.contains(BlockPos.asLong(ex, ey, ez));
                            } else {
                                p00 = s.contains(BlockPos.asLong(ex - 1, ey - 1, ez));
                                p10 = s.contains(BlockPos.asLong(ex, ey - 1, ez));
                                p01 = s.contains(BlockPos.asLong(ex - 1, ey, ez));
                                p11 = s.contains(BlockPos.asLong(ex, ey, ez));
                            }

                            int n = (p00 ? 1 : 0) + (p10 ? 1 : 0) + (p01 ? 1 : 0) + (p11 ? 1 : 0);
                            if (n == 1 || n == 3 || n == 2 && p00 == p11) {
                                out.add(ex);
                                out.add(ey);
                                out.add(ez);
                                out.add(ex + (axis == 0 ? 1 : 0));
                                out.add(ey + (axis == 1 ? 1 : 0));
                                out.add(ez + (axis == 2 ? 1 : 0));
                            }
                        }
                    }
                }
            }
        }

        return out.toIntArray();
    }

    public static void render(Client.WorldRender context) {
        if (mode2 != 0 && (mode2 == 1 ? rib.length != 0 : !zones2.isEmpty())) {
            PoseStack stack = context.matrixStack();
            Vec3 camera = context.camera().position();
            show2(stack, camera, context.consumers(), WorldDraw.THROUGH, 0.3F);
            show2(stack, camera, context.consumers(), RenderTypes.linesTranslucent(), 1.0F);
        }
    }

    private static void show2(PoseStack stack, Vec3 camera, MultiBufferSource consumers, RenderType type, float ALPHA) {
        VertexConsumer buffer = consumers.getBuffer(type);
        Pose pose = stack.last();
        if (mode2 == 1) {
            for (int i = 0; i + 5 < rib.length; i += 6) {
                line(buffer, pose, camera, COLOR, ALPHA, rib[i], rib[i + 1], rib[i + 2], rib[i + 3], rib[i + 4], rib[i + 5]);
            }
        } else {
            for (HomeZones.Zone z2 : zones2) {
                float[] color2 = color2(z2);
                int n = z2.x().length;

                for (int i = 0; i < n; i++) {
                    int j = (i + 1) % n;
                    line(buffer, pose, camera, color2, ALPHA, z2.x()[i], z2.lower(), z2.z()[i], z2.x()[j], z2.lower(), z2.z()[j]);
                    line(buffer, pose, camera, color2, ALPHA, z2.x()[i], z2.top(), z2.z()[i], z2.x()[j], z2.top(), z2.z()[j]);
                    line(buffer, pose, camera, color2, ALPHA, z2.x()[i], z2.lower(), z2.z()[i], z2.x()[i], z2.top(), z2.z()[i]);
                }
            }
        }

        WorldDraw.finish(consumers, type);
    }

    private static float[] color2(HomeZones.Zone z2) {
        if (z2.borya() == HomeZones.HOME_ROLE) {
            return new float[]{0.15F, 1.0F, 0.35F};
        }
        if (z2.borya() == HomeZones.CAMP_ROLE) {
            return new float[]{1.0F, 0.72F, 0.15F};
        }
        if (z2.borya() == HomeZones.OLD_HOME_ROLE) {
            return new float[]{0.95F, 0.3F, 0.3F};
        }
        return switch (HomeGuess.tier(z2.chance())) {
            case BUILDING -> new float[]{0.6F, 0.6F, 0.6F};
            case SHACK -> new float[]{1.0F, 0.65F, 0.2F};
            case ALMOST_HOME -> new float[]{0.75F, 0.95F, 0.3F};
            case HOME -> new float[]{0.25F, 1.0F, 0.35F};
        };
    }

    private static void line(
        VertexConsumer buffer, Pose pose, Vec3 camera, float[] color2, float ALPHA, double x1, double y1, double z1, double x2, double y2, double z2
    ) {
        WorldDraw.line(
            buffer, pose, x1 - camera.x, y1 - camera.y, z1 - camera.z, x2 - camera.x, y2 - camera.y, z2 - camera.z, color2, ALPHA, 2.5F
        );
    }
}
