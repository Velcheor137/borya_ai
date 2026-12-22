package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LookAroundTest {
    private static final long PLENTY = 10_000_000_000L;

    @Test
    void keepsTheOrderAndDropsEmptyLines() {
        LookAround look = new LookAround();
        look.part("a", () -> "первое");
        look.part("b", () -> "");
        look.part("c", () -> "третье");
        assertTrue(look.step(PLENTY));
        assertEquals("первое\nтретье", look.words());
    }

    @Test
    void nothingToLookAtIsReadyAtOnce() {
        LookAround look = new LookAround();
        assertTrue(look.step(PLENTY));
        assertEquals("", look.words());
    }

    @Test
    void goesOnWhereItStoppedWhenTheTimeIsOut() {
        int[] calls = {0};
        LookAround look = new LookAround();
        look.part("долгое", () -> ++calls[0] < 3 ? null : "готово");
        look.part("после", () -> "конец");
        assertFalse(look.step(0L));
        assertEquals("", look.words());
        assertFalse(look.step(0L));
        assertFalse(look.step(0L));
        assertEquals(3, calls[0]);
        assertTrue(look.step(0L));
        assertEquals("готово\nконец", look.words());
    }

    @Test
    void tellsTheSideFromWhereOneLooks() {
        Vec3 player = new Vec3(0.0, 64.0, 0.0);
        // Yaw 0 looks to the south, that is along +z, and the west is on the right.
        assertEquals("впереди", Surroundings.side(player, 0.0F, new Vec3(0.0, 64.0, 10.0)));
        assertEquals("сзади", Surroundings.side(player, 0.0F, new Vec3(0.0, 64.0, -10.0)));
        assertEquals("справа", Surroundings.side(player, 0.0F, new Vec3(-10.0, 64.0, 0.0)));
        assertEquals("слева", Surroundings.side(player, 0.0F, new Vec3(10.0, 64.0, 0.0)));
        assertEquals("впереди", Surroundings.side(player, 540.0F, new Vec3(0.0, 64.0, -10.0)));
    }
}
