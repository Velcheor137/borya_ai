package net.donila.friend.settings;

import java.util.LinkedHashMap;
import java.util.Map;
import net.donila.friend.chat.ChatApi;
import net.donila.friend.mind.Settings;

/** Reads and writes the AI block of mcfriend.json without logging the API key. */
public final class AiSettings {
    private AiSettings() {
    }

    public static String providerId() {
        String id = Settings.get().provider;
        return id == null ? "" : id;
    }

    /** Empty id is shown as the custom provider and is not written until the player chooses one. */
    public static AiProvider displayed() {
        String id = providerId();
        if (id.isEmpty()) return AiProvider.COMPATIBLE;
        return AiProvider.fromId(id);
    }

    public static void cycle() {
        AiProvider[] all = AiProvider.values();
        AiProvider current = displayed();
        int index = current == null ? -1 : current.ordinal();
        select(all[(index + 1) % all.length]);
    }

    public static void select(AiProvider next) {
        Settings settings = Settings.get();
        AiProvider previous = AiProvider.fromId(settings.provider);
        String previousFixed = previous == null ? null : previous.fixedUrl();
        keepKey(settings);
        settings.provider = next.id();
        if (next.fixedUrl() != null) {
            settings.url = next.fixedUrl();
        } else if (previousFixed != null || settings.url == null || settings.url.isEmpty()) {
            settings.url = next.suggestedUrl();
        }
        settings.apiKey = next.usesKey() ? storedKey(settings, next) : "";
        if (next.suggestedModel() != null) {
            settings.model = next.suggestedModel();
        }
        settings.save();
    }

    public static boolean enabled() {
        return Settings.get().enabled;
    }

    public static void toggleEnabled() {
        Settings settings = Settings.get();
        settings.enabled = !settings.enabled;
        settings.save();
    }

    public static boolean chat() {
        return Settings.get().chat;
    }

    public static void toggleChat() {
        Settings settings = Settings.get();
        settings.chat = !settings.chat;
        settings.save();
    }

    /** Off, then more and more, then without a limit. */
    public static void cycleFriends() {
        Settings settings = Settings.get();
        settings.friendLines = switch (settings.friendLines) {
            case 0 -> 10;
            case 10 -> 30;
            case 30 -> 100;
            case 100 -> -1;
            default -> 0;
        };
        settings.save();
    }

    public static boolean eyes() {
        return Settings.get().eyes;
    }

    public static void toggleEyes() {
        Settings settings = Settings.get();
        settings.eyes = !settings.eyes;
        settings.save();
    }

    public static boolean notices() {
        return Settings.get().notices;
    }

    public static void toggleNotices() {
        Settings settings = Settings.get();
        settings.notices = !settings.notices;
        settings.save();
    }

    /** The player allowed it and the model has not refused a picture. */
    public static boolean canSee() {
        return eyes() && !wordsOnly() && !model().equals(Settings.get().blindModel);
    }

    public static boolean wordsOnly() {
        return model().equals(Settings.get().wordsOnlyModel);
    }

    /** What the check of the current model has shown. */
    public static void checked(boolean functions, boolean pictures) {
        Settings settings = Settings.get();
        settings.wordsOnlyModel = functions ? "" : model();
        settings.blindModel = pictures ? "" : model();
        settings.save();
    }

    public static ChatApi.Access access() {
        Settings settings = Settings.get();
        return new ChatApi.Access(url(), model(), apiKey(), settings.temperature, settings.maxTokens, displayed() == AiProvider.DEEPSEEK);
    }

    /** Only DeepSeek makes words out of speech here. */
    public static boolean hears() {
        return displayed() == AiProvider.DEEPSEEK && !apiKey().isBlank();
    }

    public static void forgetKey() {
        setApiKey("");
    }

    public static String url() {
        String url = Settings.get().url;
        return url == null ? "" : url;
    }

    public static String model() {
        String model = Settings.get().model;
        return model == null ? "" : model;
    }

    public static String apiKey() {
        return AiChecks.cleanKey(Settings.get().apiKey);
    }

    public static String temperatureText() {
        return trimNumber(Settings.get().temperature);
    }

    public static String tokensText() {
        return Integer.toString(Settings.get().maxTokens);
    }

    public static String timeoutText() {
        return Integer.toString(Settings.get().timeoutSeconds);
    }

    public static boolean tryModel(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        Settings settings = Settings.get();
        settings.model = text.trim();
        settings.save();
        return true;
    }

    public static boolean tryUrl(String text) {
        if (text == null || !AiChecks.validUrl(text)) return false;
        Settings settings = Settings.get();
        settings.url = text.trim();
        settings.save();
        return true;
    }

    public static boolean tryTemperature(String text) {
        if (!AiChecks.validTemperature(text)) return false;
        Settings settings = Settings.get();
        settings.temperature = AiChecks.parseDouble(text);
        settings.save();
        return true;
    }

    public static boolean tryTokens(String text) {
        if (!AiChecks.validInt(text, 1, 8192)) return false;
        Settings settings = Settings.get();
        settings.maxTokens = AiChecks.parseInt(text);
        settings.save();
        return true;
    }

    public static boolean tryTimeout(String text) {
        if (!AiChecks.validInt(text, 1, 600)) return false;
        Settings settings = Settings.get();
        settings.timeoutSeconds = AiChecks.parseInt(text);
        settings.save();
        return true;
    }

    public static void setApiKey(String text) {
        Settings settings = Settings.get();
        settings.apiKey = AiChecks.cleanKey(text);
        keepKey(settings);
        settings.save();
    }

    /** Remembers the live key under the provider that owns it. Empty provider counts as custom. */
    private static void keepKey(Settings settings) {
        if (settings.apiKey == null) settings.apiKey = "";
        AiProvider owner = AiProvider.fromId(settings.provider);
        if (owner == null) owner = AiProvider.COMPATIBLE;
        if (!owner.usesKey()) return;
        keys(settings).put(owner.id(), settings.apiKey);
    }

    private static String storedKey(Settings settings, AiProvider provider) {
        String saved = keys(settings).get(provider.id());
        return saved == null ? "" : saved;
    }

    private static Map<String, String> keys(Settings settings) {
        if (settings.providerKeys == null) settings.providerKeys = new LinkedHashMap<String, String>();
        return settings.providerKeys;
    }

    public static String status(String url, String model, String apiKey, String temperature, String tokens, String timeout) {
        Settings settings = Settings.get();
        return AiChecks.status(settings.provider, settings.enabled, url, model, apiKey, temperature, tokens, timeout);
    }

    private static String trimNumber(double value) {
        String text = Double.toString(value);
        if (text.endsWith(".0")) return text.substring(0, text.length() - 2);
        return text;
    }
}
