package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatApiTest {
    private static final ChatApi.Access DEEPSEEK = new ChatApi.Access("https://example.invalid", "m", "secret", 0.7, 10, true);
    private static final List<ChatApi.Message> HELLO = List.of(new ChatApi.Message("user", "привет"));

    @Test
    void readsWordsAndPrice() {
        Reply reply = ChatApi.parse("""
            {"choices":[{"finish_reason":"stop","message":{"content":"Боря: *машет* Привет!"}}],
             "usage":{"prompt_tokens":100,"prompt_cache_hit_tokens":64,"completion_tokens":5}}""");
        assertEquals("Привет!", reply.text());
        assertNull(reply.call());
        assertEquals(100, reply.promptTokens());
        assertEquals(64, reply.cachedTokens());
    }

    @Test
    void readsADeed() {
        Reply reply = ChatApi.parse("""
            {"choices":[{"finish_reason":"tool_calls","message":{"content":null,"tool_calls":[{"function":
             {"name":"borya_act","arguments":"{\\"action\\":\\"рубить_дерево\\",\\"number\\":\\"20\\"}"}}]}}]}""");
        assertEquals(Deed.WOOD, Deed.of(reply.call().action()));
        assertEquals(20, reply.call().number());
        assertEquals("", reply.call().choice());
        assertEquals("", reply.text());
    }

    @Test
    void justTalkingIsNotADeed() {
        Reply reply = ChatApi.parse("""
            {"choices":[{"finish_reason":"tool_calls","message":{"content":"","tool_calls":[{"function":
             {"name":"borya_act","arguments":"{\\"action\\":\\"просто_сказать\\",\\"say\\":\\"Мяу.\\"}"}}]}}]}""");
        assertNull(reply.call());
        assertEquals("Мяу.", reply.text());
    }

    @Test
    void refusesBrokenAnswers() {
        for (String bad : List.of(
            "", "не json", "{}", "{'choices':[]}",
            "{'choices':[{'finish_reason':'stop','message':{'content':''}}]}",
            "{'choices':[{'finish_reason':'length','message':{'content':'обрыв'}}]}",
            "{'choices':[{'message':{'tool_calls':[{'function':{'name':'other','arguments':'{}'}}]}}]}"
        )) {
            assertEquals(Reply.Trouble.BROKEN, assertThrows(Reply.Failed.class, () -> ChatApi.parse(bad.replace('\'', '"'))).trouble, bad);
        }
    }

    @Test
    void explainsHttpCodes() {
        assertEquals(Reply.Trouble.KEY, ChatApi.trouble(401).trouble);
        assertEquals(Reply.Trouble.MONEY, ChatApi.trouble(402).trouble);
        assertEquals(Reply.Trouble.BUSY, ChatApi.trouble(429).trouble);
        assertEquals(Reply.Trouble.SETTINGS, ChatApi.trouble(400).trouble);
    }

    @Test
    void buildsTheRequest() {
        JsonObject body = ChatApi.body(DEEPSEEK, HELLO, Deed.schema(false));
        assertEquals("disabled", body.getAsJsonObject("thinking").get("type").getAsString());
        assertEquals(ChatApi.LEAST_TOKENS, body.get("max_tokens").getAsInt());
        assertFalse(body.toString().contains("secret"));
        assertFalse(DEEPSEEK.toString().contains("secret"));

        ChatApi.Access other = new ChatApi.Access("https://example.invalid", "m", "", 0.7, 900, false);
        JsonObject plain = ChatApi.body(other, List.of(new ChatApi.Message("user", "что это", new byte[]{1, 2, 3})), null);
        assertNull(plain.get("thinking"));
        assertNull(plain.get("tools"));
        assertTrue(plain.toString().contains("data:image/jpeg;base64,AQID"));
    }

    @Test
    void aWrongAddressFailsQuietly() {
        ChatApi.Access wrong = new ChatApi.Access("не адрес", "m", "", 0.7, 900, false);
        assertTrue(ChatApi.ask(wrong, HELLO, null).isCompletedExceptionally());
    }

    @Test
    void looksOnlyWithEyes() {
        assertTrue(Deed.schema(true).toString().contains(Deed.LOOK.id));
        assertFalse(Deed.schema(false).toString().contains(Deed.LOOK.id));
        assertNull(Deed.of("взорвать"));
        assertNotNull(Deed.of("запомнить"));
    }
}
