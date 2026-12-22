package net.donila.friend.chat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.donila.friend.McFriend;
import net.donila.friend.platform.Platform;

/** The constant beginning of every request. The player may replace it with a file of their own. */
final class Persona {
    private static final String NAME = "borya-system.ru.txt";

    private Persona() {
    }

    static String load() {
        Path own = Platform.get().configDir().resolve("mcfriend").resolve("prompts").resolve(NAME);
        if (Files.isRegularFile(own)) {
            try {
                String text = Files.readString(own, StandardCharsets.UTF_8).strip();
                if (!text.isEmpty()) {
                    McFriend.LOGGER.info("Чат: промпт взят из {}", own);
                    return text;
                }
            } catch (IOException e) {
                McFriend.LOGGER.warn("Чат: не смог прочитать {} — {}", own, e.getClass().getSimpleName());
            }
        }

        try (InputStream in = Persona.class.getResourceAsStream("/assets/mcfriend/prompts/" + NAME)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new IllegalStateException("нет промпта в сборке", e);
        }
    }
}
