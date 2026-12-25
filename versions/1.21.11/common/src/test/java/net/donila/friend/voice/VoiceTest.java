package net.donila.friend.voice;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VoiceTest {
    @Test
    void readsWordsAndNotSigns() {
        assertEquals("Нашёл железо ×12, идём!", Voice.words("**Нашёл** железо ×12, ⛏ идём!"));
        assertEquals("", Voice.words("..."));
        assertEquals("", Voice.words(""));
    }

    @Test
    void takesTheLanguageOfThePlayer() {
        assertEquals("ru", VoiceModel.language("ru_ru"));
        assertEquals("pt", VoiceModel.language("pt_br"));
        assertEquals("", VoiceModel.language("zh_cn"));
        assertEquals("", VoiceModel.language(""));
    }

    @Test
    void aLongLineEndsAtAWord() {
        String words = Voice.words("слово ".repeat(100));
        assertTrue(words.length() <= 300 && words.endsWith("слово"), words);
        assertEquals(300, Voice.words("а".repeat(400)).length());
    }

    @Test
    void soundGetsTheRateAndLoudnessOfTheVoiceChats() {
        float[] second = new float[44100];
        for (int i = 0; i < second.length; i++) {
            second[i] = (float)Math.sin(i * 0.05) * 0.4F;
        }
        short[] sound = Voice.sound(second, 44100);
        int peak = 0;
        for (short one : sound) {
            peak = Math.max(peak, Math.abs(one));
        }
        assertEquals(48000, sound.length);
        assertEquals(0.8 * Short.MAX_VALUE, peak, 50.0);
    }

    @Test
    void silenceIsNotPlayed() {
        assertEquals(0, Voice.sound(new float[100], 44100).length);
        assertEquals(0, Voice.sound(new float[0], 44100).length);
    }

    @Test
    void aDamagedFileIsRefused(@TempDir Path folder) throws IOException {
        byte[] bytes = "abc".getBytes();
        String right = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        Path whole = folder.resolve("whole");
        VoiceModel.save(new ByteArrayInputStream(bytes), whole, right, 0L);
        assertArrayEquals(bytes, Files.readAllBytes(whole));
        assertThrows(IOException.class, () -> VoiceModel.save(new ByteArrayInputStream("abd".getBytes()), folder.resolve("broken"), right, 0L));
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void theVoiceIsReadyOnlyWithAllItsFiles(@TempDir Path folder) throws IOException {
        List<String> files = List.of("duration_predictor.int8.onnx", "text_encoder.int8.onnx", "vector_estimator.int8.onnx", "vocoder.int8.onnx",
            "tts.json", "unicode_indexer.bin");
        for (String file : files) {
            Files.createFile(folder.resolve(file));
        }
        assertFalse(VoiceModel.complete(folder));
        Files.createFile(folder.resolve("voice.bin"));
        assertTrue(VoiceModel.complete(folder));
    }
}
