package net.donila.friend.mind;

import net.donila.friend.platform.Platform;
import net.donila.friend.settings.MindFiles;
import net.donila.friend.settings.Secrets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.donila.friend.McFriend;

public class Settings {
    public String url = "http://127.0.0.1:11434/v1/chat/completions";
    public String model = "friend";
    public double temperature = 0.7;
    public int maxTokens = 120;
    public int timeoutSeconds = 60;
    public boolean enabled = true;
    public String provider = "";
    public String apiKey = "";
    /** Keys kept per provider so a switch does not send one service's secret to another. */
    public Map<String, String> providerKeys = new LinkedHashMap<String, String>();
    public boolean chat = false;
    public boolean eyes = false;
    /** How many lines of one friend are answered in an hour when the world is open: 0 is none, -1 is without a limit. */
    public int friendLines = 30;
    /** Lines in the chat about finished works. */
    public boolean notices = true;
    /** He speaks of the next goal in the game himself. */
    public boolean goals = true;
    /** He hears the player through a voice chat mod and answers aloud. */
    public boolean voice = false;
    /** The player knows that what is said near him goes to DeepSeek when it is not made out on this computer. */
    public boolean voiceTold = false;
    /** Models that refused a function or a picture when they were checked. */
    public String wordsOnlyModel = "";
    public String blindModel = "";
    public boolean reactToHits = true;
    public double hearingRange = 16.0;
    public boolean explain = true;
    public boolean showPaths = true;
    public boolean lay = false;
    public int layPause = 8;
    public int ownLoading = 4;
    public double satietyPerMinute = 0.5;
    public double attentionPerMinute = 0.2;
    public double energyPerMinute = 0.14285714285714285;
    public int eatPause = 6;
    public int talkPause = 30;
    public double pickupReach = 1.5;
    public boolean panelOpen = true;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Settings current;
    public double idleStandMinSeconds = 4.0;
    public double idleStandMaxSeconds = 15.0;
    public double idleStandAgainChance = 0.4;
    public double idleShortWalkChance = 0.7;
    public double idleLookAroundMinSeconds = 1.5;
    public double idleLookAroundMaxSeconds = 5.0;
    public double idleStepAsideChance = 0.15;

    public int layPause() {
        return Math.max(0, Math.min(40, this.layPause));
    }

    public int ownLoading() {
        return Math.max(2, Math.min(10, this.ownLoading));
    }

    public double satietyPerMinute() {
        return Math.max(0.0, Math.min(10.0, this.satietyPerMinute));
    }

    public double energyPerMinute() {
        return Math.max(0.0, Math.min(10.0, this.energyPerMinute));
    }

    public double attentionPerMinute() {
        return Math.max(0.0, Math.min(10.0, this.attentionPerMinute));
    }

    public int eatPause() {
        return Math.max(1, Math.min(40, this.eatPause));
    }

    public int talkPause() {
        return Math.max(0, Math.min(200, this.talkPause));
    }

    public double pickupReach() {
        return Math.max(0.0, Math.min(8.0, this.pickupReach));
    }

    public static Settings get() {
        if (current == null) {
            current = load();
        }

        return current;
    }

    public Llm.Settings forRequest() {
        return new Llm.Settings(this.url, this.model, this.temperature, this.maxTokens, this.timeoutSeconds, this.apiKey);
    }

    private static Path file() {
        return Platform.get().configDir().resolve("mcfriend.json");
    }

    private static Settings load() {
        Path path = file();
        if (Files.exists(path)) {
            try {
                String json = Files.readString(path, StandardCharsets.UTF_8);
                Settings loaded = (Settings)GSON.fromJson(json, Settings.class);
                if (loaded != null) {
                    MindFiles.afterLoad(loaded, json);
                    McFriend.LOGGER.info("Настройки прочитаны: {}", path);
                    return loaded;
                }
            } catch (Exception e) {
                McFriend.LOGGER.warn("Не смог прочитать {}, беру значения по умолчанию: {}", path, Secrets.redact(e.getMessage()));
            }
        }

        Settings fresh = new Settings();
        fresh.save();
        return fresh;
    }

    public void save() {
        Path path = file();

        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this), StandardCharsets.UTF_8);
            McFriend.LOGGER.info("Настройки записаны: {}", path);
        } catch (IOException e) {
            McFriend.LOGGER.warn("Не смог записать настройки: {}", e.getMessage());
        }
    }

    public int idleStandMinTicks() {
        return ticks(this.idleStandMinSeconds, 1.0, 120.0);
    }

    public int idleStandMaxTicks() {
        return Math.max(this.idleStandMinTicks(), ticks(this.idleStandMaxSeconds, 1.0, 120.0));
    }

    public double idleStandAgainChance() {
        return share(this.idleStandAgainChance);
    }

    public double idleShortWalkChance() {
        return share(this.idleShortWalkChance);
    }

    public int idleLookAroundMinTicks() {
        return ticks(this.idleLookAroundMinSeconds, 0.25, 30.0);
    }

    public int idleLookAroundMaxTicks() {
        return Math.max(this.idleLookAroundMinTicks(), ticks(this.idleLookAroundMaxSeconds, 0.25, 30.0));
    }

    public double idleStepAsideChance() {
        return share(this.idleStepAsideChance);
    }

    private static int ticks(double seconds, double least, double most) {
        return (int)Math.round(Math.max(least, Math.min(most, seconds)) * 20.0);
    }

    private static double share(double raw) {
        return Math.max(0.0, Math.min(1.0, raw));
    }
}
