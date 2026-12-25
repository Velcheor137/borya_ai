package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

class SpeechApiTest {
    @Test
    void readsTheWords() {
        assertEquals("Боря, иди сюда", SpeechApi.parse("{\"request_id\":\"1\",\"text\":\" Боря,\\n иди сюда \",\"duration_ms\":1200}"));
        assertEquals("", SpeechApi.parse("{\"text\":\"\"}"));
        assertEquals("", SpeechApi.parse("{\"text\":null}"));
    }

    @Test
    void refusesBrokenAnswers() {
        for (String bad : List.of("", "не json", "{}", "[]", "{\"text\":{}}")) {
            assertEquals(Reply.Trouble.BROKEN, assertThrows(Reply.Failed.class, () -> SpeechApi.parse(bad)).trouble, bad);
        }
    }

    @Test
    void sendsTheSoundAsAFile() {
        String body = new String(SpeechApi.body("b", new byte[] {'R', 'I', 'F', 'F'}), StandardCharsets.UTF_8);
        assertTrue(body.startsWith("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"voice.wav\"\r\n"), body);
        assertTrue(body.endsWith("\r\n\r\nRIFF\r\n--b--\r\n"), body);
    }

    @Test
    void aBrokenKeyFailsQuietlyAndIsNotTold() {
        CompletionException e = assertThrows(CompletionException.class, () -> SpeechApi.words("секрет\nключ", new byte[0]).join());
        assertEquals(Reply.Trouble.SETTINGS, ((Reply.Failed)e.getCause()).trouble);
        assertTrue(!e.getMessage().contains("секрет"), e.getMessage());
    }
}
