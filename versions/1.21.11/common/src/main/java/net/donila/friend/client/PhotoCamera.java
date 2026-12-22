package net.donila.friend.client;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import javax.imageio.ImageIO;
import net.donila.friend.McFriend;
import net.donila.friend.chat.PhotoAsk;
import net.donila.friend.chat.PhotoTaken;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.platform.Platform;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * One 640x360 frame from Borya's eyes. The world is drawn between two ordinary frames the way the game takes its
 * own panorama, so the player sees no flicker. The frame lives in memory only.
 */
@ClientOnly
final class PhotoCamera {
    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;
    /** Drawn twice as large and averaged: thin edges stay readable. */
    private static final int SMOOTH = 2;
    /** The camera moves to the new eye height by half every tick. */
    private static final int EYE_TICKS = 12;

    private PhotoCamera() {
    }

    static void take(PhotoAsk ask) {
        Minecraft client = Minecraft.getInstance();
        try {
            if (client.player == null || client.level == null || !(client.level.getEntity(ask.borya()) instanceof LivingEntity borya)) {
                send(ask, new byte[0]);
                return;
            }
            draw(client, borya, new Vec3(ask.x(), ask.y(), ask.z()));
            Screenshot.takeScreenshot(client.getMainRenderTarget(), SMOOTH, image -> encode(client, ask, image));
        } catch (RuntimeException e) {
            McFriend.LOGGER.warn("Кадр из глаз Бори не получился", e);
            send(ask, new byte[0]);
        } finally {
            restore(client);
        }
    }

    private static int windowWidth;
    private static int windowHeight;
    private static Entity camera;
    private static CameraType view;
    private static boolean hidden;

    private static void draw(Minecraft client, LivingEntity borya, Vec3 toward) {
        Window window = client.getWindow();
        windowWidth = window.getWidth();
        windowHeight = window.getHeight();
        camera = client.getCameraEntity();
        view = client.options.getCameraType();
        hidden = client.options.hideGui;

        Vec3 to = toward.subtract(borya.getEyePosition());
        float yaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
        float[] was = {borya.yHeadRot, borya.yHeadRotO, borya.getXRot(), borya.xRotO};
        try {
            borya.yHeadRot = yaw;
            borya.yHeadRotO = yaw;
            borya.setXRot(pitch);
            borya.xRotO = pitch;
            client.options.setCameraType(CameraType.FIRST_PERSON);
            client.options.hideGui = true;
            client.setCameraEntity(borya);
            client.gameRenderer.setRenderBlockOutline(false);
            window.setWidth(WIDTH * SMOOTH);
            window.setHeight(HEIGHT * SMOOTH);
            client.getMainRenderTarget().resize(WIDTH * SMOOTH, HEIGHT * SMOOTH);
            client.gameRenderer.updateCamera(DeltaTracker.ONE);
            settleEyes(client);
            client.gameRenderer.updateCamera(DeltaTracker.ONE);
            client.gameRenderer.renderLevel(DeltaTracker.ONE);
        } finally {
            borya.yHeadRot = was[0];
            borya.yHeadRotO = was[1];
            borya.setXRot(was[2]);
            borya.xRotO = was[3];
        }
    }

    private static void settleEyes(Minecraft client) {
        for (int i = 0; i < EYE_TICKS; i++) {
            client.gameRenderer.getMainCamera().tick();
        }
    }

    private static void restore(Minecraft client) {
        if (view == null) {
            return;
        }
        RenderTarget target = client.getMainRenderTarget();
        client.options.setCameraType(view);
        client.options.hideGui = hidden;
        client.setCameraEntity(camera);
        client.gameRenderer.setRenderBlockOutline(true);
        client.getWindow().setWidth(windowWidth);
        client.getWindow().setHeight(windowHeight);
        target.resize(windowWidth, windowHeight);
        client.gameRenderer.updateCamera(DeltaTracker.ONE);
        settleEyes(client);
        view = null;
        camera = null;
    }

    private static void encode(Minecraft client, PhotoAsk ask, NativeImage image) {
        Util.ioPool().execute(() -> {
            byte[] jpeg = new byte[0];
            try (image) {
                BufferedImage picture = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        picture.setRGB(x, y, image.getPixel(x, y));
                    }
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (ImageIO.write(picture, "jpg", out) && out.size() <= PhotoTaken.LARGEST) {
                    jpeg = out.toByteArray();
                }
            } catch (IOException e) {
                McFriend.LOGGER.warn("Кадр из глаз Бори не сжался: {}", e.getClass().getSimpleName());
            }
            byte[] ready = jpeg;
            client.execute(() -> send(ask, ready));
        });
    }

    private static void send(PhotoAsk ask, byte[] jpeg) {
        if (Minecraft.getInstance().getConnection() != null) {
            Platform.get().sendToServer(new PhotoTaken(ask.number(), jpeg));
        }
    }
}
