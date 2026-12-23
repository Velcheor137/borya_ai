package net.donila.friend.client;

import java.util.ArrayList;
import java.util.List;
import net.donila.friend.okno.OrderPacket;
import net.donila.friend.platform.Client;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.platform.Platform;
import net.donila.friend.talk.Language;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** «Покажу в мире»: a golden ring under the look, the wheel changes its size, a click sends Borya there. */
@ClientOnly
public final class PlacePicker {
    private static final double FAR = 32.0;
    private static final int LEAST = 3;
    private static final int MOST = 24;
    private static final int CORNERS = 48;
    private static final float[] GOLD = {1.0F, 0.85F, 0.35F};
    private static CompoundTag order;
    private static int radius;
    private static int slot;
    private static BlockPos point;
    private static boolean wasDown;
    /** After the choice the button is still held down and must not break the block. */
    private static boolean releases;

    private PlacePicker() {
    }

    public static void register() {
        Platform.get().events().attackBlock((player, level, hand, pos, side) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().attackEntity((player, level, hand, target, hit) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().useBlock((player, level, hand, hit) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().useEntity((player, level, hand, target, hit) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().useItem((player, level, hand) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().client().tickEnd(PlacePicker::tick);
        Platform.get().client().afterEntities(PlacePicker::render);
        Platform.get().client().playDisconnect((handler, client) -> order = null);
    }

    /** @param usual the radius to begin with, zero when only a point is needed */
    public static void begin(CompoundTag what, int usual) {
        order = what;
        radius = usual;
        slot = Minecraft.getInstance().player.getInventory().getSelectedSlot();
        point = null;
        wasDown = true;
    }

    private static boolean busy() {
        return order != null || releases;
    }

    private static boolean down(Minecraft client, int button) {
        return GLFW.glfwGetMouseButton(client.getWindow().handle(), button) == GLFW.GLFW_PRESS;
    }

    private static void tick(Minecraft client) {
        boolean left = down(client, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        boolean right = down(client, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        if (!left && !right) {
            releases = false;
        }
        if (order == null) {
            return;
        }
        if (client.player == null || client.level == null || client.screen != null) {
            order = client.player == null ? null : order;
            wasDown = true;
            return;
        }

        Inventory inventory = client.player.getInventory();
        int turned = inventory.getSelectedSlot() - slot;
        if (turned != 0) {
            // The wheel turns the hotbar over its end, so the shorter way round is the real one.
            int by = turned > 4 ? turned - 9 : turned < -4 ? turned + 9 : turned;
            inventory.setSelectedSlot(slot);
            if (radius > 0) {
                radius = Mth.clamp(radius - by, LEAST, MOST);
            }
        }

        Vec3 eye = client.player.getEyePosition();
        var hit = client.level.clip(new ClipContext(eye, eye.add(client.player.getViewVector(1.0F).scale(FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
        point = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
        if (right && !wasDown) {
            order = null;
            releases = true;
        } else if (left && !wasDown && point != null) {
            order.putLong("point", point.asLong());
            order.putInt("radius", radius);
            Platform.get().sendToServer(new OrderPacket(order));
            order = null;
            releases = true;
        }
        wasDown = left || right;
    }

    private static void render(Client.WorldRender context) {
        BlockPos at = point;
        if (order == null || at == null || context.matrixStack() == null) {
            return;
        }
        Vec3 camera = context.camera().position();
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);
        WorldDraw.fill(stack, context.consumers(), new AABB(at).inflate(0.01), GOLD[0], GOLD[1], GOLD[2], 0.35F);
        if (radius > 0) {
            Vec3 centre = at.getCenter();
            for (int row = 0; row < 3; row++) {
                List<Vec3> ring = new ArrayList<>();
                for (int i = 0; i <= CORNERS; i++) {
                    double turn = Math.PI * 2.0 * i / CORNERS;
                    ring.add(new Vec3(centre.x + Math.cos(turn) * radius, centre.y + 0.6 + row * 0.7, centre.z + Math.sin(turn) * radius));
                }
                WorldDraw.strip(stack, context.consumers(), ring, GOLD, 0.95F - row * 0.3F, 3.0F);
            }
        }
        stack.popPose();
    }

    static void hint(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        if (order == null || client.screen != null) {
            return;
        }
        String text = point == null ? Language.tr("Посмотри на землю ближе") : Language.tr("Левая кнопка — сюда")
            + (radius > 0 ? "  ·  " + Language.tr("колесо — радиус") + " " + radius : "") + "  ·  " + Language.tr("правая — отмена");
        int wide = client.font.width(text) + 16;
        int x = (g.guiWidth() - wide) / 2;
        int y = g.guiHeight() - 72;
        plate(g, x, y, x + wide, y + 18);
        Paint.drawCenteredString(g, client.font, text, g.guiWidth() / 2, y + 5, 0xFFFFD966);
    }

    /** Black with a golden edge and brighter corners, like the frame of his window. */
    private static void plate(GuiGraphics g, int x1, int y1, int x2, int y2) {
        Paint.fill(g, x1, y1, x2, y2, 0xFF6B5326);
        Paint.fill(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xE01B1409);
        for (int[] corner : new int[][] {{x1, y1}, {x2 - 3, y1}, {x1, y2 - 3}, {x2 - 3, y2 - 3}}) {
            Paint.fill(g, corner[0], corner[1], corner[0] + 3, corner[1] + 3, 0xFFC9A24A);
        }
    }
}
