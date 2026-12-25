package net.donila.friend.chat;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.donila.friend.McFriend;
import net.donila.friend.settings.AiSettings;
import net.donila.friend.talk.Language;
import net.donila.friend.talk.PlayerLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The ready lines of the mod are written in Russian. A player with another language gets them from the dictionary, and
 * what is not there is put into words by the model. The lines come in the order in which they were said.
 */
final class Interpreter {
    private static final int SECONDS = 6;
    private static final int KEEPS = 200;
    private static final Pattern RUSSIAN = Pattern.compile("\\p{IsCyrillic}");
    private static final Pattern LETTER = Pattern.compile("\\p{L}");
    private static final Map<String, String> known = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return this.size() > KEEPS;
        }
    });
    /** They write in Russian whatever the language of their game is. */
    private static final Set<UUID> russian = new HashSet<>();
    private static final Map<UUID, Deque<CompletableFuture<Component>>> queues = new HashMap<>();

    private Interpreter() {
    }

    static void clear() {
        russian.clear();
        queues.clear();
    }

    static void clear(UUID player) {
        russian.remove(player);
        queues.remove(player);
    }

    /** What the player writes tells more than the language of the game. */
    static void heard(UUID player, String line) {
        if (RUSSIAN.matcher(line).find()) {
            russian.add(player);
        } else if (LETTER.matcher(line).find()) {
            russian.remove(player);
        }
    }

    static String locale(ServerPlayer player) {
        return russian.contains(player.getUUID()) ? "ru_ru" : PlayerLanguage.code(player);
    }

    static boolean needed(String locale, String text) {
        return !Language.isRussian(locale) && RUSSIAN.matcher(text).find();
    }

    /** From the dictionary, or as it is. */
    static String ready(ServerPlayer player, String text) {
        return Language.translate(locale(player), text);
    }

    /** @param model whether the model may be asked for it */
    static CompletableFuture<String> words(ServerPlayer player, String text, boolean model) {
        String locale = locale(player);
        String found = needed(locale, text) ? Language.lookup(Language.lang(locale), text) : text;
        String was = found == null ? known.get(locale + text) : found;
        if (was != null) {
            return CompletableFuture.completedFuture(was);
        }
        if (!model) {
            return CompletableFuture.completedFuture(Language.translate(locale, text));
        }
        String language = Locale.forLanguageTag(locale.replace('_', '-')).getDisplayLanguage(Locale.ENGLISH);
        List<ChatApi.Message> messages = List.of(
            new ChatApi.Message("system", "Translate a line of the Minecraft mod about Borya, a talking cat, from Russian into " + language
                + ". Keep it short, simple and in the same tone. Keep numbers and player names, use the official Minecraft names of things. Answer with the translation only."),
            new ChatApi.Message("user", text));
        return ChatApi.ask(AiSettings.access(), messages, null).orTimeout(SECONDS, TimeUnit.SECONDS).handle((reply, error) -> {
            if (error != null || reply.text().isEmpty()) {
                McFriend.LOGGER.warn("Чат: реплика не переведена — {}", error == null ? "пустой ответ" : error.getClass().getSimpleName());
                return Language.translate(locale, text);
            }
            known.put(locale + text, reply.text());
            return reply.text();
        });
    }

    static void send(ServerPlayer player, CompletableFuture<String> words, Function<String, Component> look) {
        MinecraftServer server = player.level().getServer();
        UUID who = player.getUUID();
        CompletableFuture<Component> line = words.thenApply(look);
        queues.computeIfAbsent(who, one -> new ArrayDeque<>()).add(line);
        if (line.isDone()) {
            flush(server, who);
        } else {
            line.whenComplete((ready, error) -> server.execute(() -> flush(server, who)));
        }
    }

    static void send(ServerPlayer player, Component line) {
        send(player, CompletableFuture.completedFuture(""), empty -> line);
    }

    private static void flush(MinecraftServer server, UUID who) {
        Deque<CompletableFuture<Component>> queue = queues.get(who);
        ServerPlayer player = server.getPlayerList().getPlayer(who);
        while (queue != null && !queue.isEmpty() && queue.peek().isDone()) {
            CompletableFuture<Component> line = queue.poll();
            if (player != null && !line.isCompletedExceptionally()) {
                player.sendSystemMessage(line.join());
            }
        }
    }
}
