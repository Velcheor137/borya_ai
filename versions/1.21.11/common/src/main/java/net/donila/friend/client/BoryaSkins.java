package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.donila.friend.McFriend;
import net.donila.friend.platform.Platform;
import net.donila.friend.settings.SettingsFile;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Встроенные окрасы Бори, скины игрока из папки {@code config/mcfriend/skins} и выбор, который хранится
 * только на клиенте.
 *
 * <p>Файл {@code config/mcfriend-client.properties}, ключ {@code borya.skin}. Значение — одно из
 * {@code black}, {@code ginger}, {@code silver}, {@code calico}, {@code siamese}, {@code tuxedo} или
 * {@code file:имя.png}; нет ключа, файла или неизвестная строка — {@code black}. На сервер выбор
 * не уходит: каждый игрок видит своего Борю в выбранном окрасе.
 */
@ClientOnly
public final class BoryaSkins {
    public static final String CONFIG_KEY = "borya.skin";
    private static final String FILE = "file:";
    private static final List<Skin> SKINS = Stream.of("black", "ginger", "silver", "calico", "siamese", "tuxedo")
        .map(key -> new Skin(key, Component.translatable("mcfriend.skin." + key), McFriend.id("textures/entity/skins/borya_" + key + ".png"), null))
        .toList();
    public static final Skin DEFAULT = SKINS.get(0);

    private static Skin selected;

    private BoryaSkins() {
    }

    /** Текущий окрас. Первый вызов читает файл настроек. */
    public static Skin get() {
        if (selected == null) {
            String raw = SettingsFile.client().get(CONFIG_KEY, DEFAULT.key());
            selected = all().stream().filter(skin -> skin.key().equals(raw)).findFirst().orElse(null);
            if (selected == null) {
                McFriend.LOGGER.warn("Unknown Borya skin '{}', using black", raw);
                selected = DEFAULT;
            }
        }
        return selected;
    }

    /** Соседний окрас по кругу и сразу запись в клиентский файл. Папка читается заново: файл могли только что положить. */
    static void step(int by) {
        List<Skin> all = all();
        int now = Math.max(0, all.indexOf(get()));
        selected = all.get(Math.floorMod(now + by, all.size()));
        SettingsFile.client().set(CONFIG_KEY, selected.key());
    }

    static void choose(String key) {
        all().stream().filter(skin -> skin.key().equals(key)).findFirst().ifPresent(skin -> {
            selected = skin;
            SettingsFile.client().set(CONFIG_KEY, skin.key());
        });
    }

    static Path folder() {
        return Platform.get().configDir().resolve("mcfriend").resolve("skins");
    }

    private static List<Skin> all() {
        List<Skin> all = new ArrayList<>(SKINS);
        if (Files.isDirectory(folder())) {
            try (Stream<Path> files = Files.list(folder())) {
                files.filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted().forEach(file -> {
                    String name = file.getFileName().toString();
                    all.add(new Skin(FILE + name, Component.literal(name.substring(0, name.length() - 4)), null, file));
                });
            } catch (IOException e) {
                McFriend.LOGGER.warn("Could not list Borya skins in {}", folder(), e);
            }
        }
        return all;
    }

    /** @param texture встроенный окрас, @param file скин игрока; заполнено что-то одно */
    public record Skin(String key, Component name, Identifier texture, Path file) {
    }
}
