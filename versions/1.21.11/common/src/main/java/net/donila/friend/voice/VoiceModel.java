package net.donila.friend.voice;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.GenerationConfig;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import net.donila.friend.McFriend;
import net.donila.friend.platform.Platform;

/** The voice itself: Supertonic 3, on this computer and without the net. It is fetched once, when the voice is turned on. */
public final class VoiceModel {
    private static final String NAME = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11";
    private static final String FROM = "https://huggingface.co/csukuangfj2/" + NAME + "/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4/";
    /** What he needs of it, with the SHA-256 of every file. */
    private static final Map<String, String> FILES = Map.of(
        "duration_predictor.int8.onnx", "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db",
        "text_encoder.int8.onnx", "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff",
        "vector_estimator.int8.onnx", "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd",
        "vocoder.int8.onnx", "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152",
        "tts.json", "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09",
        "unicode_indexer.bin", "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30",
        "voice.bin", "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8");
    private static final long SIZE = 145295768L;
    /** Of the languages of the mod only Chinese is missing. */
    private static final Set<String> LANGUAGES = Set.of("ru", "en", "de", "fr", "pt", "ja");
    /** The voice the player has chosen for him: a man's one, spoken slower and then played faster, so it comes out high like a kitten's. */
    private static final int SPEAKER = 6;
    private static final int STEPS = 10;
    private static final float PITCH = 1.35F;
    private static final float SPEED = 1.05F;
    private static final int THREADS = 2;

    public enum State { NONE, FETCHES, READY, FAILED }

    private static volatile State state = State.NONE;
    private static volatile int percent;
    private static OfflineTts tts;

    private VoiceModel() {
    }

    public static State state() {
        return state;
    }

    public static int percent() {
        return percent;
    }

    static boolean ready() {
        return state == State.READY;
    }

    /** The language of the voice for the player's {@code ru_ru}, or an empty string when he cannot speak it. */
    static String language(String locale) {
        String language = locale.split("_")[0];
        return LANGUAGES.contains(language) ? language : "";
    }

    /** Fetches the voice unless it is here already. After a failure it tries again only when the voice is turned on anew. */
    public static synchronized void want() {
        if (state != State.NONE) {
            return;
        }
        if (complete(folder())) {
            state = State.READY;
            return;
        }
        state = State.FETCHES;
        percent = 0;
        Thread thread = new Thread(() -> {
            try {
                fetch(folder());
                state = State.READY;
                McFriend.LOGGER.info("Голос: скачан");
            } catch (IOException | RuntimeException e) {
                state = State.FAILED;
                McFriend.LOGGER.warn("Голос: не скачался", e);
            } catch (InterruptedException e) {
                state = State.FAILED;
                Thread.currentThread().interrupt();
            }
        }, "Borya voice download");
        thread.setDaemon(true);
        thread.start();
    }

    public static synchronized void again() {
        if (state == State.FAILED) {
            state = State.NONE;
        }
        want();
    }

    private static Path folder() {
        return Platform.get().configDir().resolve("mcfriend").resolve("voice").resolve(NAME);
    }

    static boolean complete(Path folder) {
        return FILES.keySet().stream().allMatch(name -> Files.isRegularFile(folder.resolve(name)));
    }

    private static void fetch(Path folder) throws IOException, InterruptedException {
        Files.createDirectories(folder);
        try (HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()) {
            long had = 0L;
            for (Map.Entry<String, String> file : FILES.entrySet()) {
                Path to = folder.resolve(file.getKey());
                if (!Files.isRegularFile(to)) {
                    HttpResponse<InputStream> answer = client.send(HttpRequest.newBuilder(URI.create(FROM + file.getKey())).build(), HttpResponse.BodyHandlers.ofInputStream());
                    try (InputStream in = answer.body()) {
                        if (answer.statusCode() != 200) {
                            throw new IOException("ответ " + answer.statusCode());
                        }
                        save(in, to, file.getValue(), had);
                    }
                }
                had += Files.size(to);
            }
        }
    }

    /** The file gets its name only when it is whole. */
    static void save(InputStream in, Path to, String sha256, long had) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        Path part = to.resolveSibling(to.getFileName() + ".part");
        try {
            try (DigestInputStream checked = new DigestInputStream(in, digest); OutputStream out = Files.newOutputStream(part)) {
                byte[] piece = new byte[1 << 16];
                long got = had;
                for (int n = checked.read(piece); n >= 0; n = checked.read(piece)) {
                    out.write(piece, 0, n);
                    got += n;
                    percent = (int)Math.min(99L, got * 100L / SIZE);
                }
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(sha256)) {
                throw new IOException("файл повреждён, не сошлась контрольная сумма: " + to.getFileName());
            }
            Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** Only from the thread of the voice. */
    static short[] sound(String words, String language) {
        try {
            if (tts == null) {
                tts = load(plain(folder()));
            }
            GenerationConfig config = new GenerationConfig();
            config.setSid(SPEAKER);
            config.setNumSteps(STEPS);
            config.setSpeed(SPEED / PITCH);
            config.setExtra(Map.of("lang", language));
            GeneratedAudio audio = tts.generateWithConfig(words, config);
            return Voice.sound(audio.getSamples(), Math.round(audio.getSampleRate() * PITCH));
        } catch (RuntimeException | LinkageError e) {
            state = State.FAILED;
            McFriend.LOGGER.warn("Голос: не работает на этом компьютере", e);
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

    /** The engine may not open a path with Russian letters on Windows, and the folder of the game is often the current one. */
    static String plain(Path folder) {
        Path full = folder.toAbsolutePath().normalize();
        Path here = Path.of("").toAbsolutePath();
        boolean ascii = StandardCharsets.US_ASCII.newEncoder().canEncode(full.toString());
        return (!ascii && full.startsWith(here) ? here.relativize(full) : full).toString();
    }
}
