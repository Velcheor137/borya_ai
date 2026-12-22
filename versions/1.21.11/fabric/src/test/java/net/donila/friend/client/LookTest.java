package net.donila.friend.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import net.donila.friend.talk.Lines;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Borya's looks and the words that went from the bubble to the chat. */
class LookTest {
    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Without this mixin the game draws him as Steve. */
    @Test
    void ourStatesKeepTheirRenderer() {
        assertTrue(Arrays.stream(EntityRenderDispatcher.class.getDeclaredMethods()).anyMatch(method -> method.getName().contains("mcfriend$own")));
    }

    @Test
    void everyOutfitHasItsPicture() throws Exception {
        for (BoryaLook.Clothes one : BoryaLook.Clothes.values()) {
            if (one != BoryaLook.Clothes.NONE) {
                picture("clothes/" + one.name().toLowerCase(Locale.ROOT));
            }
        }
        for (BoryaLook.Hat one : BoryaLook.Hat.values()) {
            assertDoesNotThrow(() -> HatLayer.model(one), one.name());
            if (one != BoryaLook.Hat.NONE) {
                picture("hats/" + one.name().toLowerCase(Locale.ROOT));
            }
        }
    }

    private static void picture(String name) throws Exception {
        try (InputStream in = LookTest.class.getResourceAsStream("/assets/mcfriend/textures/entity/" + name + ".png")) {
            assertNotNull(in, name);
            BufferedImage image = ImageIO.read(in);
            assertEquals(64, image.getWidth(), name);
            assertEquals(64, image.getHeight(), name);
        }
    }

    @Test
    void theChatGetsTheWholeLineInTheLanguageOfThePlayer() {
        Lines.Piece first = new Lines.Piece("Привет.", 0, "спокойно", 0, false, Map.of("en", "Hi."));
        Lines.Piece purr = new Lines.Piece("", 0, "мурчит");
        Lines.Piece last = new Lines.Piece("Идём?", 0, "спокойно");
        Lines.Phrase phrase = new Lines.Phrase(List.of(first, purr, last), 0, "спокойно");
        assertEquals("Привет. Идём?", phrase.textFor("ru_ru"));
        assertEquals("Hi. Идём?", phrase.textFor("en_us"));
        assertEquals("", new Lines.Phrase(List.of(purr), 0, "мурчит").textFor("ru_ru"));
    }

    @Test
    void onlyGreyIsDyed() {
        assertEquals(0xFFFF0000, BoryaLook.tint(0xFFFFFFFF, 0xFF0000));
        assertEquals(0x80800000, BoryaLook.tint(0x80808080, 0xFF0000));
        assertEquals(0xFFFAF7EE, BoryaLook.tint(0xFFFAF7EE, 0xFF0000));
        assertEquals(0xFF000000, BoryaLook.tint(0xFF000000, 0xFF0000));
    }
}
