package net.donila.friend.voice;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import net.donila.friend.McFriend;

/**
 * Collects what the host of the world says near Borya, phrase by phrase. The voice chat mods bring the sound from their own
 * threads; the voices of the others are not even decoded.
 */
public final class Hearing {
    /** So long a silence ends a phrase, in milliseconds. */
    static final long PAUSE = 700L;
    /** After such a silence the words are already made out: most often nothing more is said. */
    static final long LULL = 250L;
    static final int LONGEST = Voice.RATE * 30;
    /** Anything shorter is a click or a cough. */
    static final int SHORTEST = Voice.RATE * 2 / 5;
    static final int WAV_RATE = 16000;
    private static final int HEADER = 44;

    private static short[] phrase = new short[0];
    private static int length;
    private static int guessed;
    private static long lastAt;
    private static volatile UUID speaker;
    private static volatile boolean broken;

    private Hearing() {
    }

    /** @param player whose voice is let through from now on, or {@code null} */
    public static synchronized void open(UUID player) {
        if (player == null || !player.equals(speaker)) {
            length = 0;
        }
        speaker = player;
    }

    /** Asked before the sound is decoded. */
    public static boolean listensTo(UUID player) {
        return player.equals(speaker);
    }

    /** One more piece of the sound: {@link Voice#RATE}, one channel. */
    public static void hears(UUID player, short[] sound) {
        hears(player, sound, System.currentTimeMillis(), Voice.speaking());
    }

    /** @param speaks he is speaking himself: the microphone catches his own voice from the speakers */
    static synchronized void hears(UUID player, short[] sound, long now, boolean speaks) {
        if (speaks || !listensTo(player)) {
            return;
        }
        int taken = Math.min(sound.length, LONGEST - length);
        if (length + taken > phrase.length) {
            phrase = Arrays.copyOf(phrase, Math.min(Math.max(length + taken, phrase.length * 2), LONGEST));
        }
        System.arraycopy(sound, 0, phrase, length, taken);
        length += taken;
        lastAt = now;
    }

    /** The player is speaking. */
    public static synchronized boolean sounds() {
        return length > 0;
    }

    /** @return the phrase as it is so far, when he seems to have finished it, or {@code null}; the same one only once */
    public static synchronized short[] guess(long now) {
        if (length < SHORTEST || length == guessed || now - lastAt < LULL) {
            return null;
        }
        guessed = length;
        return Arrays.copyOf(phrase, length);
    }

    /** @return a finished phrase, or {@code null} */
    public static synchronized short[] take(long now) {
        if (length == 0 || length < LONGEST && now - lastAt < PAUSE) {
            return null;
        }
        short[] whole = length < SHORTEST ? null : Arrays.copyOf(phrase, length);
        length = 0;
        guessed = 0;
        return whole;
    }

    /** The sound of a voice chat mod could not be read: told once, it comes fifty times a second. */
    public static void failed(VoiceBridge bridge, Throwable error) {
        if (!broken) {
            broken = true;
            McFriend.LOGGER.warn("Голос: не разобрал звук из {}", bridge.name(), error);
        }
    }

    /** One channel of sixteen bits, as small as speech allows. */
    public static byte[] wav(short[] sound) {
        short[] narrow = narrow(sound);
        int samples = narrow.length;
        ByteBuffer file = ByteBuffer.allocate(HEADER + samples * 2).order(ByteOrder.LITTLE_ENDIAN);
        file.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(HEADER - 8 + samples * 2).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII))
            .putInt(16).putShort((short)1).putShort((short)1).putInt(WAV_RATE).putInt(WAV_RATE * 2).putShort((short)2).putShort((short)16)
            .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(samples * 2);
        for (short one : narrow) {
            file.putShort(one);
        }
        return file.array();
    }

    /** From {@link Voice#RATE} to {@link #WAV_RATE}. */
    static short[] narrow(short[] sound) {
        int step = Voice.RATE / WAV_RATE;
        short[] narrow = new short[sound.length / step];
        for (int i = 0; i < narrow.length; i++) {
            int sum = 0;
            for (int j = 0; j < step; j++) {
                sum += sound[i * step + j];
            }
            narrow[i] = (short)(sum / step);
        }
        return narrow;
    }
}
