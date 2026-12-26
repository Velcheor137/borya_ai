package net.donila.friend.voice;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.GenerationConfig;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.donila.friend.McFriend;

/** The voice itself: Supertonic 3, on this computer and without the net. It is fetched once, when the voice is turned on. */
public final class VoiceModel {
    private static final String NAME = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11";
    private static final ModelFiles FILES = new ModelFiles(NAME, "https://huggingface.co/csukuangfj2/" + NAME + "/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4/", Map.of(
        "duration_predictor.int8.onnx", "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db",
        "text_encoder.int8.onnx", "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff",
        "vector_estimator.int8.onnx", "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd",
        "vocoder.int8.onnx", "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152",
        "tts.json", "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09",
        "unicode_indexer.bin", "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30",
        "voice.bin", "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8"), 145295768L);
    /** Of the languages of the mod only Chinese is missing. */
    private static final Set<String> LANGUAGES = Set.of("ru", "en", "de", "fr", "pt", "ja");
    /** The voice the player has chosen for him: a man's one, spoken slower and then played faster, so it comes out high like a kitten's. */
    private static final int SPEAKER = 6;
    /** More steps make the voice cleaner and take longer. */
    private static final int LEAST_STEPS = 5;
    private static final int MOST_STEPS = 10;
    private static final float PITCH = 1.35F;
    private static final float SPEED = 1.05F;
    private static final int THREADS = 2;

    /** What one step for one letter costs on this computer, in milliseconds. */
    private static double cost;
    private static OfflineTts tts;

    private VoiceModel() {
    }

    public static ModelFiles.State state() {
        return FILES.state();
    }

    public static int percent() {
        return FILES.percent();
    }

    static boolean ready() {
        return FILES.state() == ModelFiles.State.READY;
    }

    /** The language of the voice for the player's {@code ru_ru}, or an empty string when he cannot speak it. */
    static String language(String locale) {
        String language = locale.split("_")[0];
        return LANGUAGES.contains(language) ? language : "";
    }

    static void want() {
        FILES.want();
    }

    public static void again() {
        FILES.again();
        FILES.want();
    }

    static boolean complete(Path folder) {
        return FILES.complete(folder);
    }

    static void save(InputStream in, Path to, String sha256, long had) throws IOException {
        FILES.save(in, to, sha256, had);
    }

    /** Only from the thread of the voice. */
    static void load() {
        if (tts == null) {
            try {
                tts = load(FILES.plain());
            } catch (RuntimeException | LinkageError e) {
                broken(e);
            }
        }
    }

    private static void broken(Throwable error) {
        FILES.failed();
        McFriend.LOGGER.warn("Голос: не работает на этом компьютере", error);
    }

    /** As clean as there is time for. */
    static int steps(long left, int letters, double cost) {
        return cost <= 0.0 ? LEAST_STEPS : (int)Math.clamp(left / (letters * cost), LEAST_STEPS, MOST_STEPS);
    }

    /**
     * Only from the thread of the voice.
     *
     * @param left the sound is not needed for so many milliseconds
     */
    static short[] sound(String words, String language, long left) {
        load();
        if (tts == null) {
            return new short[0];
        }
        try {
            int steps = steps(left, words.length(), cost);
            long began = System.nanoTime();
            GenerationConfig config = new GenerationConfig();
            config.setSid(SPEAKER);
            config.setNumSteps(steps);
            config.setSpeed(SPEED / PITCH);
            config.setExtra(Map.of("lang", language));
            GeneratedAudio audio = tts.generateWithConfig(words, config);
            cost = (System.nanoTime() - began) / 1.0E6 / steps / words.length();
            return Voice.sound(audio.getSamples(), Math.round(audio.getSampleRate() * PITCH));
        } catch (RuntimeException | LinkageError e) {
            broken(e);
            return new short[0];
        }
    }

    private static OfflineTts load(String folder) {
        OfflineTtsSupertonicModelConfig files = OfflineTtsSupertonicModelConfig.builder()
            .setDurationPredictor(folder + "/duration_predictor.int8.onnx")
            .setTextEncoder(folder + "/text_encoder.int8.onnx")
            .setVectorEstimator(folder + "/vector_estimator.int8.onnx")
            .setVocoder(folder + "/vocoder.int8.onnx")
            .setTtsJson(folder + "/tts.json")
            .setUnicodeIndexer(folder + "/unicode_indexer.bin")
            .setVoiceStyle(folder + "/voice.bin")
            .build();
        return new OfflineTts(OfflineTtsConfig.builder()
            .setModel(OfflineTtsModelConfig.builder().setSupertonic(files).setNumThreads(THREADS).build())
            .build());
    }
}
