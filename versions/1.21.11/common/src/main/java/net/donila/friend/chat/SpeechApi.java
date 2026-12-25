package net.donila.friend.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Speech to words by DeepSeek, with the same key as the talk. Knows nothing about Minecraft. */
final class SpeechApi {
    private static final URI ADDRESS = URI.create("https://api.deepseek.com/v1/tools/asr");
    private static final int SECONDS = 20;

    private SpeechApi() {
    }

    /** @return the words, an empty string when there are none in the sound; it fails with {@link Reply.Failed} */
    static CompletableFuture<String> words(String key, byte[] wav) {
        String border = "borya-" + UUID.randomUUID();
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(ADDRESS).timeout(Duration.ofSeconds(SECONDS)).header("Content-Type", "multipart/form-data; boundary=" + border)
                .header("Authorization", "Bearer " + key).POST(HttpRequest.BodyPublishers.ofByteArray(body(border, wav))).build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new Reply.Failed(Reply.Trouble.SETTINGS, "ключ с недопустимыми знаками"));
        }
        return ChatApi.HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).orTimeout(SECONDS, TimeUnit.SECONDS).handle((response, error) -> {
            if (error != null) {
                throw ChatApi.trouble(error);
            }
            if (response.statusCode() != 200) {
                throw ChatApi.trouble(response.statusCode());
            }
            return parse(response.body());
        });
    }

    static byte[] body(String border, byte[] wav) {
        ByteArrayOutputStream body = new ByteArrayOutputStream(wav.length + 256);
        body.writeBytes(("--" + border + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"voice.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.writeBytes(wav);
        body.writeBytes(("\r\n--" + border + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return body.toByteArray();
    }

    static String parse(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonElement text = root.get("text");
            return text.isJsonNull() ? "" : text.getAsString().replaceAll("\\s+", " ").strip();
        } catch (RuntimeException e) {
            throw new Reply.Failed(Reply.Trouble.BROKEN, e.getClass().getSimpleName());
        }
    }
}
