package net.donila.friend.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** OpenAI-compatible chat request with one function. Knows nothing about Minecraft. */
public final class ChatApi {
    public static final String FUNCTION = "borya_act";
    static final int LEAST_TOKENS = 500;
    private static final int SECONDS = 20;
    /** Most answers come in one to four seconds, so after so many milliseconds the same is asked once more. */
    private static final long AGAIN = 6000L;
    private static final HttpClient HTTP = client();

    private ChatApi() {
    }

    public record Access(String url, String model, String key, double temperature, int maxTokens, boolean deepseek) {
        /** A record prints its fields, and this one holds the key. */
        @Override
        public String toString() {
            return "Access[" + this.model + "]";
        }
    }

    public record Message(String role, String text, byte[] jpeg) {
        public Message(String role, String text) {
            this(role, text, null);
        }
    }

    /** Cancelling the returned future drops the request. */
    public static CompletableFuture<Reply> ask(Access access, List<Message> messages, JsonArray tools) {
        HttpRequest request;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(access.url().trim()))
                .timeout(Duration.ofSeconds(SECONDS))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(body(access, messages, tools).toString(), StandardCharsets.UTF_8));
            if (access.key() != null && !access.key().isBlank()) {
                builder.header("Authorization", "Bearer " + access.key().trim());
            }
            request = builder.build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new Reply.Failed(Reply.Trouble.SETTINGS, "адрес или ключ с недопустимыми знаками"));
        }

        CompletableFuture<HttpResponse<String>> sent = send(request, AGAIN);
        CompletableFuture<Reply> answer = sent.orTimeout(SECONDS, TimeUnit.SECONDS).handle((response, error) -> {
            if (error != null) {
                throw trouble(error);
            }
            if (response.statusCode() != 200) {
                throw trouble(response.statusCode());
            }
            return parse(response.body());
        });
        answer.whenComplete((reply, error) -> {
            if (answer.isCancelled()) {
                sent.cancel(true);
            }
        });
        return answer;
    }

    /** Now and then a server holds one request for a long time while the next is answered at once: whichever answer is first is taken. */
    static CompletableFuture<HttpResponse<String>> send(HttpRequest request, long again) {
        CompletableFuture<HttpResponse<String>> first = new CompletableFuture<>();
        List<CompletableFuture<?>> tries = new CopyOnWriteArrayList<>();
        attempt(HTTP, request, first, tries);
        CompletableFuture.delayedExecutor(again, TimeUnit.MILLISECONDS).execute(() -> {
            if (!first.isDone()) {
                // A connection of its own, because the old one may be what is stuck.
                attempt(client(), request, first, tries);
            }
        });
        first.whenComplete((response, error) -> tries.forEach(one -> one.cancel(true)));
        return first;
    }

    /** A refusal counts only when there is nothing more to wait for. */
    private static void attempt(HttpClient client, HttpRequest request, CompletableFuture<HttpResponse<String>> first, List<CompletableFuture<?>> tries) {
        CompletableFuture<HttpResponse<String>> sent = client.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        tries.add(sent);
        sent.whenComplete((response, error) -> {
            boolean last = tries.stream().allMatch(CompletableFuture::isDone);
            if (error == null && (last || response.statusCode() == 200)) {
                first.complete(response);
            } else if (error != null && last) {
                first.completeExceptionally(error);
            }
        });
    }

    private static HttpClient client() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    static JsonObject body(Access access, List<Message> messages, JsonArray tools) {
        JsonArray list = new JsonArray();
        for (Message message : messages) {
            JsonObject one = new JsonObject();
            one.addProperty("role", message.role());
            if (message.jpeg() == null) {
                one.addProperty("content", message.text());
            } else {
                JsonArray parts = new JsonArray();
                JsonObject words = new JsonObject();
                words.addProperty("type", "text");
                words.addProperty("text", message.text());
                parts.add(words);
                JsonObject url = new JsonObject();
                url.addProperty("url", "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(message.jpeg()));
                JsonObject picture = new JsonObject();
                picture.addProperty("type", "image_url");
                picture.add("image_url", url);
                parts.add(picture);
                one.add("content", parts);
            }
            list.add(one);
        }

        JsonObject root = new JsonObject();
        root.addProperty("model", access.model());
        root.add("messages", list);
        if (tools != null && !tools.isEmpty()) {
            root.add("tools", tools);
            root.addProperty("tool_choice", "required");
        }
        root.addProperty("temperature", access.temperature());
        root.addProperty("max_tokens", Math.max(LEAST_TOKENS, access.maxTokens()));
        root.addProperty("stream", false);
        if (access.deepseek()) {
            JsonObject thinking = new JsonObject();
            thinking.addProperty("type", "disabled");
            root.add("thinking", thinking);
        }
        return root;
    }

    static Reply parse(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject first = root.getAsJsonArray("choices").get(0).getAsJsonObject();
            if ("length".equals(text(first, "finish_reason"))) {
                throw new Reply.Failed(Reply.Trouble.BROKEN, "ответ оборван по длине");
            }

            JsonObject message = first.getAsJsonObject("message");
            Reply.Call call = null;
            String said = "";
            JsonElement calls = message.get("tool_calls");
            if (calls != null && calls.isJsonArray() && !calls.getAsJsonArray().isEmpty()) {
                JsonObject given = given(calls.getAsJsonArray().get(0).getAsJsonObject().getAsJsonObject("function"));
                said = text(given, "say");
                if (!Deed.TALK.id.equals(text(given, "action"))) {
                    call = new Reply.Call(text(given, "action"), number(given, "number"), text(given, "choice"), text(given, "text"), text(given, "place"), text(given, "then"));
                }
            }

            String text = tidy(said.isEmpty() ? text(message, "content") : said);
            if (text.isEmpty() && call == null) {
                throw new Reply.Failed(Reply.Trouble.BROKEN, "пустой ответ");
            }

            JsonObject usage = root.has("usage") && root.get("usage").isJsonObject() ? root.getAsJsonObject("usage") : new JsonObject();
            return new Reply(text, call, number(usage, "prompt_tokens"), number(usage, "prompt_cache_hit_tokens"), number(usage, "completion_tokens"));
        } catch (Reply.Failed e) {
            throw e;
        } catch (RuntimeException e) {
            throw new Reply.Failed(Reply.Trouble.BROKEN, e.getClass().getSimpleName());
        }
    }

    private static JsonObject given(JsonObject function) {
        if (!FUNCTION.equals(text(function, "name"))) {
            throw new Reply.Failed(Reply.Trouble.BROKEN, "незнакомая функция");
        }
        return JsonParser.parseString(text(function, "arguments")).getAsJsonObject();
    }

    private static String text(JsonObject from, String name) {
        JsonElement value = from.get(name);
        return value == null || !value.isJsonPrimitive() ? "" : value.getAsString().strip();
    }

    private static int number(JsonObject from, String name) {
        JsonElement value = from.get(name);
        try {
            return value == null || !value.isJsonPrimitive() ? 0 : (int)value.getAsDouble();
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Models like to wrap a line in quotes, sign it or add a stage remark. */
    static String tidy(String raw) {
        String text = raw.replaceAll("\\s+", " ").strip();
        text = text.replaceFirst("^(<Боря>|Боря:)\\s*", "");
        text = text.replaceAll("\\[[^\\]]*]|\\*[^*]*\\*", "").replaceAll("\\s+", " ").strip();
        if (text.length() > 1 && (text.startsWith("«") && text.endsWith("»") || text.startsWith("\"") && text.endsWith("\""))) {
            text = text.substring(1, text.length() - 1).strip();
        }
        return text;
    }

    static Reply.Failed trouble(int code) {
        Reply.Trouble what = switch (code) {
            case 401, 403 -> Reply.Trouble.KEY;
            case 402 -> Reply.Trouble.MONEY;
            case 429, 500, 502, 503, 504 -> Reply.Trouble.BUSY;
            default -> Reply.Trouble.SETTINGS;
        };
        return new Reply.Failed(what, "код " + code);
    }

    private static Reply.Failed trouble(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        boolean late = cause instanceof HttpTimeoutException || cause instanceof TimeoutException;
        return new Reply.Failed(late ? Reply.Trouble.TIMEOUT : Reply.Trouble.NETWORK, cause instanceof IOException || late ? cause.getClass().getSimpleName() : "сбой запроса");
    }
}
