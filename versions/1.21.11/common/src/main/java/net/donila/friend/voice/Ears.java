package net.donila.friend.voice;

import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.donila.friend.McFriend;

/** Makes words out of Russian speech on this computer: GigaAM v3. For the other languages, and until it is here, DeepSeek does it. */
public final class Ears {
    private static final String NAME = "sherpa-onnx-nemo-transducer-giga-am-v3-russian-2025-12-16";
    private static final ModelFiles FILES = new ModelFiles(NAME, "https://huggingface.co/csukuangfj/" + NAME + "/resolve/0424d62637b37d8b7b1eb0f75a04d78dec55fdcc/", Map.of(
        "encoder.int8.onnx", "0ec54e5f130a91c0f228d21795ede10b31c992a1f73e45dcd827e843a71a9b50",
        "decoder.onnx", "5d1cfef155d8e07f213bd2f3229b5f6c5c29355c7fa5c1b9eb62cb1925725254",
        "joiner.onnx", "fd1d02f45c2ad3d6b67cc149811ad794ab4b020ed49a0a9e2790a8619d1cddd8",
        "tokens.txt", "17cc514451bcceac9c280068c71502f8448f99e9fb1456b8d0761651fd0392f2"), 229343109L);
    private static final int THREADS = 4;
    private static final ExecutorService HEAD = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Borya ears");
        thread.setDaemon(true);
        return thread;
    });

    private static volatile OfflineRecognizer recognizer;
    private static volatile boolean loads;
    /** The last sound he has listened to: the same one is not worked through twice. */
    private static short[] last = new short[0];
    private static CompletableFuture<String> words;

    private Ears() {
    }

    public static boolean knows(String locale) {
        return locale.startsWith("ru");
    }

    public static ModelFiles.State state() {
        return FILES.state();
    }

    public static int percent() {
        return FILES.percent();
    }

    public static boolean ready() {
        return recognizer != null;
    }

    /** Gets them ready ahead of the first word. Called often on the server thread. */
    public static void want() {
        FILES.want();
        if (FILES.state() == ModelFiles.State.READY && !loads) {
            loads = true;
            HEAD.execute(() -> {
                try {
                    String folder = FILES.plain();
                    recognizer = new OfflineRecognizer(OfflineRecognizerConfig.builder().setOfflineModelConfig(OfflineModelConfig.builder()
                        .setTransducer(OfflineTransducerModelConfig.builder().setEncoder(folder + "/encoder.int8.onnx").setDecoder(folder + "/decoder.onnx")
                            .setJoiner(folder + "/joiner.onnx").build())
                        .setTokens(folder + "/tokens.txt").setModelType("nemo_transducer").setNumThreads(THREADS).build()).build());
                } catch (RuntimeException | LinkageError e) {
                    broken(e);
                }
            });
        }
    }

    /** After a failure they are tried once more when the voice is turned on anew. */
    public static void again() {
        if (FILES.state() == ModelFiles.State.FAILED) {
            loads = false;
            FILES.again();
        }
    }

    private static void broken(Throwable error) {
        recognizer = null;
        FILES.failed();
        McFriend.LOGGER.warn("Голос: распознавание не работает на этом компьютере", error);
    }

    /** Only on the server thread. @return the words, an empty string when there are none in the sound */
    public static CompletableFuture<String> words(short[] phrase) {
        if (words == null || words.isCompletedExceptionally() || !Arrays.equals(last, phrase)) {
            last = phrase;
            words = CompletableFuture.supplyAsync(() -> recognize(phrase), HEAD);
        }
        return words;
    }

    private static String recognize(short[] phrase) {
        OfflineRecognizer now = recognizer;
        if (now == null) {
            throw new IllegalStateException("распознавание не готово");
        }
        try {
            OfflineStream stream = now.createStream();
            try {
                stream.acceptWaveform(samples(phrase), Hearing.WAV_RATE);
                now.decode(stream);
                return now.getResult(stream).getText().strip();
            } finally {
                stream.release();
            }
        } catch (RuntimeException | LinkageError e) {
            broken(e);
            throw e;
        }
    }

    static float[] samples(short[] phrase) {
        short[] narrow = Hearing.narrow(phrase);
        float[] samples = new float[narrow.length];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = narrow[i] / 32768.0F;
        }
        return samples;
    }
}
