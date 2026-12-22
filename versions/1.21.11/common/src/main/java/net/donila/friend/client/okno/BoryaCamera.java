package net.donila.friend.client.okno;

import net.donila.friend.platform.ClientOnly;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;

/**
 * Живое окно в мир Бори. Прежняя камера рисовала напрямую через OpenGL, чего в 1.21.11 нет,
 * поэтому пока она выключена, и окно показывает самого Борю.
 */
@ClientOnly
final class BoryaCamera {
    private BoryaCamera() {
    }

    static boolean may() {
        return false;
    }

    static void drawPic(GuiGraphics g, LivingEntity whom, int x0, int y0, int x1, int y1, float partial) {
    }

    static void take2() {
    }

    static void pulls2(double dx, double dy) {
    }

    static void release2() {
    }

    static void closes2() {
    }
}
