package net.donila.friend.client;

import java.util.ArrayList;
import java.util.List;
import net.donila.friend.item.ModItems;
import net.donila.friend.platform.Client;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.platform.Platform;
import net.donila.friend.talk.Language;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.TapeState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Measuring off with the tape: two clicks make a box, the keys move its sides, several boxes make a figure. */
@ClientOnly
public final class TapeMarks {
    private static final double FAR = 64.0;
    private static final double IN_AIR = 4.0;
    private static final int FIRST_REPEAT = 8;
    private static final float[] GOLD = {1.0F, 0.85F, 0.35F};
    private static final float[] BRIGHT = {1.0F, 0.95F, 0.65F};
    private static final float[] BUILD = {0.45F, 0.75F, 0.95F};
    private static final float[] WORK = {0.55F, 0.85F, 0.45F};
    private static final float[] WRONG = {0.95F, 0.4F, 0.3F};
    private static final int[] KEYS = {
        GLFW.GLFW_KEY_PAGE_UP, GLFW.GLFW_KEY_PAGE_DOWN, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT,
        GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_ENTER
    };

    /** The figure he has not been given yet. */
    static final List<Area.Part> parts = new ArrayList<>();
    static int active;
    static CompoundTag state = new CompoundTag();
    /** Fill the figure instead of digging it out, and what with: a sample, it stays with the player. */
    static boolean fills;
    /** Changes the blocks of the figure for others, or remembers it as a sample. */
    static boolean swaps;
    static boolean samples;
    /** The window shows the farm of Borya instead of digging and building. */
    static boolean farm;
    static ItemStack block = ItemStack.EMPTY;
    private static String world = "";
    private static boolean measuring;
    private static BlockPos corner;
    private static BlockPos point;
    private static String wrong = "";
    private static boolean wasDown;
    /** After the choice the button is still held down and must not break the block. */
    private static boolean releases;
    private static final int[] held = new int[KEYS.length];

    private TapeMarks() {
    }

    public static void register() {
        Platform.get().events().attackBlock((player, level, hand, pos, side) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().attackEntity((player, level, hand, target, hit) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().useBlock((player, level, hand, hit) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().useEntity((player, level, hand, target, hit) -> level.isClientSide() && busy() ? InteractionResult.FAIL : InteractionResult.PASS);
        Platform.get().events().useItem((player, level, hand) -> {
            if (!level.isClientSide() || !busy() && !player.getItemInHand(hand).is(ModItems.TAPE)) {
                return InteractionResult.PASS;
            }
            if (busy()) {
                return InteractionResult.FAIL;
            }
            Minecraft.getInstance().setScreen(new TapeScreen());
            return InteractionResult.SUCCESS;
        });
        Platform.get().network().onClient(TapeState.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.data() != null) {
                state = packet.data();
                if (farm ? sections().stream().anyMatch(one -> parts.stream().anyMatch(part -> one.beside(part, 0))) : !work().isEmpty()) {
                    // The figure has become his work; a refused one stays to be corrected.
                    parts.clear();
                }
            }
        }));
        Platform.get().client().tickEnd(TapeMarks::tick);
        Platform.get().client().afterEntities(TapeMarks::render);
        Platform.get().client().playDisconnect((handler, client) -> clear());
    }

    private static void clear() {
        parts.clear();
        active = 0;
        measuring = false;
        corner = null;
        state = new CompoundTag();
        fills = false;
        block = ItemStack.EMPTY;
    }

    static void begin() {
        measuring = true;
        corner = null;
        wrong = "";
        wasDown = true;
    }

    private static boolean busy() {
        return measuring || releases;
    }

    private static boolean holds(Player player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.TAPE) || player.getItemInHand(InteractionHand.OFF_HAND).is(ModItems.TAPE);
    }

    private static boolean mouse(Minecraft client, int button) {
        return GLFW.glfwGetMouseButton(client.getWindow().handle(), button) == GLFW.GLFW_PRESS;
    }

    private static boolean key(Minecraft client, int key) {
        return GLFW.glfwGetKey(client.getWindow().handle(), key) == GLFW.GLFW_PRESS;
    }

    private static void tick(Minecraft client) {
        boolean left = mouse(client, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        boolean right = mouse(client, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        if (!left && !right) {
            releases = false;
        }
        if (client.player == null || client.level == null) {
            return;
        }
        String here = client.level.dimension().identifier().toString();
        if (!here.equals(world)) {
            world = here;
            parts.clear();
            measuring = false;
        }
        if (!measuring) {
            return;
        }
        if (client.screen != null) {
            wasDown = true;
            return;
        }
        if (!holds(client.player)) {
            measuring = false;
            return;
        }

        Vec3 eye = client.player.getEyePosition();
        Vec3 view = client.player.getViewVector(1.0F);
        var hit = client.level.clip(new ClipContext(eye, eye.add(view.scale(FAR)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
        point = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : BlockPos.containing(eye.add(view.scale(IN_AIR)));
        if (left && !wasDown) {
            if (corner == null) {
                corner = point;
                wrong = "";
            } else if (put(-1, Area.Part.of(corner, point))) {
                corner = null;
            }
        } else if (right && !wasDown) {
            releases = true;
            if (corner == null) {
                back(client);
                return;
            }
            corner = null;
            wrong = "";
        }
        wasDown = left || right;
        keys(client);
    }

    private static void back(Minecraft client) {
        measuring = false;
        client.setScreen(new TapeScreen());
    }

    private static void keys(Minecraft client) {
        for (int i = 0; i < KEYS.length; i++) {
            held[i] = key(client, KEYS[i]) ? held[i] + 1 : 0;
            boolean pressed = held[i] == 1;
            if (i < 6 ? !pressed && (held[i] < FIRST_REPEAT || held[i] % 2 != 0) : !pressed) {
                continue;
            }
            if (KEYS[i] == GLFW.GLFW_KEY_ENTER) {
                back(client);
                return;
            } else if (KEYS[i] == GLFW.GLFW_KEY_BACKSPACE) {
                if (corner != null) {
                    corner = null;
                } else {
                    remove(active);
                }
                wrong = "";
            } else if (corner == null) {
                Direction ahead = client.player.getDirection();
                Direction side = switch (KEYS[i]) {
                    case GLFW.GLFW_KEY_PAGE_UP -> Direction.UP;
                    case GLFW.GLFW_KEY_PAGE_DOWN -> Direction.DOWN;
                    case GLFW.GLFW_KEY_DOWN -> ahead.getOpposite();
                    case GLFW.GLFW_KEY_LEFT -> ahead.getCounterClockWise();
                    case GLFW.GLFW_KEY_RIGHT -> ahead.getClockWise();
                    default -> ahead;
                };
                grow(side, key(client, GLFW.GLFW_KEY_LEFT_SHIFT) || key(client, GLFW.GLFW_KEY_RIGHT_SHIFT) ? -1 : 1);
            }
        }
    }

    static void remove(int index) {
        if (index >= 0 && index < parts.size()) {
            parts.remove(index);
            active = Math.max(0, Math.min(active, parts.size() - 1));
        }
    }

    static void grow(Direction side, int by) {
        if (active < parts.size()) {
            put(active, parts.get(active).grow(side, by));
        }
    }

    /** @param index which box to replace, a negative one adds a new box */
    private static boolean put(int index, Area.Part part) {
        List<Area.Part> next = new ArrayList<>(parts);
        if (index < 0) {
            next.add(part);
        } else {
            next.set(index, part);
        }
        wrong = Area.wrong(next);
        if (!wrong.isEmpty()) {
            return false;
        }
        parts.clear();
        parts.addAll(next);
        active = index < 0 ? parts.size() - 1 : index;
        return true;
    }

    /** What Borya works on, empty when he has no such work. */
    static List<Area.Part> work() {
        return Area.load(state.getIntArray("parts").orElse(new int[0]));
    }

    /** The sections of his farm, seen from above. */
    private static List<Area.Part> sections() {
        return Area.load(state.getCompoundOrEmpty("farm").getIntArray("parts").orElse(new int[0]));
    }

    private static void render(Client.WorldRender context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || context.matrixStack() == null || !holds(client.player)) {
            return;
        }
        List<Area.Part> work = farm ? sections() : work();
        for (Area.Part part : work) {
            box(context, part.box(), farm || state.contains("fill") ? BUILD : WORK, 0.08F, false);
        }
        if (!measuring && !farm && !work.isEmpty()) {
            return;
        }
        for (int i = 0; i < parts.size(); i++) {
            boolean chosen = i == active && corner == null;
            box(context, parts.get(i).box(), chosen ? BRIGHT : GOLD, chosen ? 0.16F : 0.09F, chosen);
            if (chosen) {
                sizes(context, parts.get(i));
            }
        }
        if (measuring && point != null) {
            Area.Part drawn = corner == null ? Area.Part.of(point, point) : Area.Part.of(corner, point);
            List<Area.Part> all = new ArrayList<>(parts);
            all.add(drawn);
            box(context, drawn.box(), corner == null || Area.wrong(all).isEmpty() ? BRIGHT : WRONG, 0.2F, true);
            if (corner != null) {
                sizes(context, drawn);
            }
        }
    }

    private static void box(Client.WorldRender context, AABB box, float[] rgb, float fill, boolean through) {
        Vec3 camera = context.camera().position();
        var stack = context.matrixStack();
        AABB outer = box.inflate(0.01);
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);
        WorldDraw.fill(stack, context.consumers(), outer, rgb[0], rgb[1], rgb[2], fill);
        if (through) {
            WorldDraw.edges(context.consumers().getBuffer(WorldDraw.THROUGH), stack.last(), outer, rgb, 0.35F, 2.0F);
            WorldDraw.finish(context.consumers(), WorldDraw.THROUGH);
        }
        for (int row = 0; row < 2; row++) {
            double y = row == 0 ? outer.minY : outer.maxY;
            WorldDraw.strip(stack, context.consumers(), List.of(
                new Vec3(outer.minX, y, outer.minZ), new Vec3(outer.maxX, y, outer.minZ), new Vec3(outer.maxX, y, outer.maxZ),
                new Vec3(outer.minX, y, outer.maxZ), new Vec3(outer.minX, y, outer.minZ)
            ), rgb, 0.95F, 3.0F);
        }
        for (double[] at : new double[][] {{outer.minX, outer.minZ}, {outer.maxX, outer.minZ}, {outer.maxX, outer.maxZ}, {outer.minX, outer.maxZ}}) {
            WorldDraw.strip(stack, context.consumers(), List.of(new Vec3(at[0], outer.minY, at[1]), new Vec3(at[0], outer.maxY, at[1])), rgb, 0.95F, 3.0F);
        }
        stack.popPose();
    }

    /** The lengths at the edges nearest to the player, like numbers on the tape. */
    private static void sizes(Client.WorldRender context, Area.Part part) {
        AABB box = part.box();
        Vec3 eye = context.camera().position();
        double x = Math.abs(eye.x - box.minX) < Math.abs(eye.x - box.maxX) ? box.minX : box.maxX;
        double z = Math.abs(eye.z - box.minZ) < Math.abs(eye.z - box.maxZ) ? box.minZ : box.maxZ;
        double top = box.maxY + 0.2;
        label(context, part.size(Direction.Axis.X), box.getCenter().x, top, z, eye);
        label(context, part.size(Direction.Axis.Z), x, top, box.getCenter().z, eye);
        label(context, part.size(Direction.Axis.Y), x, box.getCenter().y, z, eye);
    }

    private static void label(Client.WorldRender context, int size, double x, double y, double z, Vec3 eye) {
        float scale = (float)Math.clamp(eye.distanceTo(new Vec3(x, y, z)) * 0.004, 0.02, 0.12);
        WorldDraw.text(context.matrixStack(), context.consumers(), String.valueOf(size), x, y, z, 0xFFFFE9A8, scale);
    }

    /** The keys on the right edge of the screen while he measures. */
    static void hint(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        if (!measuring || client.screen != null || client.options.hideGui || client.player == null) {
            return;
        }
        Font font = client.font;
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] {Language.tr("ЛКМ"), Language.tr(corner == null ? "первый угол" : "второй угол")});
        rows.add(new String[] {Language.tr("ПКМ"), Language.tr(corner == null ? "готово" : "убрать угол")});
        if (corner == null && !parts.isEmpty()) {
            rows.add(new String[] {"PgUp", Language.tr("выше")});
            rows.add(new String[] {"PgDn", Language.tr("глубже")});
            rows.add(new String[] {"↑ ↓ ← →", Language.tr("шире, куда смотришь")});
            rows.add(new String[] {"Shift +", Language.tr("наоборот, уменьшить")});
            rows.add(new String[] {"Backspace", Language.tr("убрать часть")});
        }
        Area.Part shown = corner != null && point != null ? Area.Part.of(corner, point) : corner == null && active < parts.size() ? parts.get(active) : null;
        String title = shown == null ? Language.tr("Рулетка") : size(shown);
        String about = wrong.isEmpty() ? shown == null ? "" : Language.tr("блоков") + ": " + shown.volume() : Language.tr(wrong);

        int caps = rows.stream().mapToInt(row -> font.width(row[0])).max().orElse(0) + 8;
        int wide = Math.max(Math.max(font.width(title), font.width(about)) + 16, caps + 14 + rows.stream().mapToInt(row -> font.width(row[1])).max().orElse(0) + 8);
        int high = 34 + rows.size() * 15 + (about.isEmpty() ? 0 : 11);
        int x = g.guiWidth() - wide - 6;
        int y = (g.guiHeight() - high) / 2;
        Paint.fill(g, x, y, x + wide, y + high, 0xFF6B5326);
        Paint.fill(g, x + 1, y + 1, x + wide - 1, y + high - 1, 0xD81B1409);
        ruler(g, font, x + 1, y + 1, x + wide - 1, false);
        int line = y + 17;
        Paint.drawString(g, font, title, x + 8, line, 0xFFFFD966, true);
        line += 13;
        if (!about.isEmpty()) {
            Paint.drawString(g, font, about, x + 8, line - 1, wrong.isEmpty() ? 0xFF9C8A66 : 0xFFE08A6A, true);
            line += 11;
        }
        for (String[] row : rows) {
            Paint.fill(g, x + 7, line, x + 7 + caps, line + 13, 0xFF8C7A55);
            Paint.fill(g, x + 8, line + 1, x + 6 + caps, line + 11, 0xFF2B1E0E);
            Paint.drawCenteredString(g, font, row[0], x + 7 + caps / 2, line + 2, 0xFFFFE9A8);
            Paint.drawString(g, font, row[1], x + caps + 14, line + 2, 0xFFE6D7B8, true);
            line += 15;
        }
    }

    static String size(Area.Part part) {
        return part.size(Direction.Axis.X) + " × " + part.size(Direction.Axis.Z) + " × " + part.size(Direction.Axis.Y);
    }

    /** A strip of the yellow tape with its marks. */
    static void ruler(GuiGraphics g, Font font, int x1, int y, int x2, boolean numbers) {
        int high = numbers ? 14 : 9;
        Paint.fill(g, x1, y, x2, y + high, 0xFFE3B437);
        Paint.fill(g, x1, y, x2, y + 1, 0xFFFFE48A);
        Paint.fill(g, x1, y + high - 1, x2, y + high, 0xFF9A7420);
        for (int i = 1; x1 + i * 4 < x2 - 2; i++) {
            int mark = i % 10 == 0 ? high - 5 : i % 5 == 0 ? 4 : 2;
            Paint.fill(g, x1 + i * 4, y + 1, x1 + i * 4 + 1, y + 1 + mark, i % 10 == 0 ? 0xFFB0301C : 0xFF3A2708);
            if (numbers && i % 10 == 0 && x1 + i * 4 + 14 < x2) {
                Paint.drawString(g, font, String.valueOf(i / 10), x1 + i * 4 + 3, y + 4, 0xFF3A2708, false);
            }
        }
    }
}
