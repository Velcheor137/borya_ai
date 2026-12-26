package net.donila.friend.voice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.mind.Settings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Says aloud what he answers to a voice, through the voice chat mod that the player has. */
public final class Voice {
    public static final int RATE = 48000;
    public static final float DISTANCE = 32.0F;
    private static final int LONGEST = 300;
    private static final float LOUD = 0.8F;
    private static final float GAIN_MOST = 4.0F;
    /** The sound reaches the speakers a little later than it is sent, in milliseconds. */
    private static final long TAIL = 500L;
    private static final List<VoiceBridge> BRIDGES = new CopyOnWriteArrayList<>();
    /** One line after another; when he cannot keep up, the oldest one stays in the chat only. */
    private static final ThreadPoolExecutor MOUTH = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(3), task -> {
        Thread thread = new Thread(task, "Borya voice");
        thread.setDaemon(true);
        return thread;
    }, new ThreadPoolExecutor.DiscardOldestPolicy());

    /** A shorter piece is said together with the next one, a longer one is cut at a comma. */
    private static final int SHORT = 15;
    private static final int LONG = 80;
    /** The first piece is waited for, so it is cut sooner. */
    private static final int FIRST = 45;
    /** Between two pieces, in milliseconds. */
    private static final long BREATH = 120L;

    private static volatile long speaksTo;
    private static boolean loads;

    private Voice() {
    }

    public static void join(VoiceBridge bridge) {
        BRIDGES.add(bridge);
        McFriend.LOGGER.info("Голос: нашёл {}", bridge.name());
    }

    public static boolean possible() {
        return !BRIDGES.isEmpty();
    }

    /** His voice is sounding right now. */
    static boolean speaking() {
        return System.currentTimeMillis() < speaksTo;
    }

    public static void say(BoryaEntity borya, String text, String locale) {
        String words = words(text);
        String language = VoiceModel.language(locale);
        if (!Settings.get().voice || words.isEmpty() || language.isEmpty() || !(borya.level() instanceof ServerLevel world) || listeners(borya, world).isEmpty()) {
            return;
        }
        VoiceModel.want();
        if (!VoiceModel.ready()) {
            return;
        }
        MOUTH.execute(() -> {
            try {
                long began = System.currentTimeMillis();
                long until = 0L;
                for (String piece : pieces(words)) {
                    short[] sound = VoiceModel.sound(piece, language, until - System.currentTimeMillis());
                    if (sound.length == 0) {
                        return;
                    }
                    if (until == 0L) {
                        McFriend.LOGGER.info("Голос: заговорил через {} мс", System.currentTimeMillis() - began);
                    }
                    Thread.sleep(Math.max(until - System.currentTimeMillis(), 0L));
                    world.getServer().execute(() -> play(borya, sound));
                    until = System.currentTimeMillis() + sound.length * 1000L / RATE + BREATH;
                }
                Thread.sleep(Math.max(until - System.currentTimeMillis(), 0L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    /** Gets the voice ready ahead of the first line. Called often. */
    public static void want() {
        VoiceModel.want();
        if (VoiceModel.ready() && !loads) {
            loads = true;
            MOUTH.execute(VoiceModel::load);
        }
    }

    /** The line by sentences: the first one sounds while the next ones are being made. */
    static List<String> pieces(String words) {
        List<String> pieces = new ArrayList<>();
        String waits = "";
        for (String sentence : words.split("(?<=[.!?…])\\s+")) {
            String rest = waits.isEmpty() ? sentence : waits + " " + sentence;
            waits = "";
            for (int most = pieces.isEmpty() ? FIRST : LONG; rest.length() > most; most = LONG) {
                int comma = Math.max(rest.lastIndexOf(", ", most), rest.lastIndexOf(" — ", most));
                if (comma < SHORT) {
                    if (most == LONG) {
                        break;
                    }
                    continue;
                }
                pieces.add(rest.substring(0, comma + 1).strip());
                rest = rest.substring(comma + 1).strip();
            }
            if (rest.length() < SHORT) {
                waits = rest;
            } else {
                pieces.add(rest);
            }
        }
        if (!waits.isEmpty()) {
            pieces.add(waits);
        }
        return pieces;
    }

    private static void play(BoryaEntity borya, short[] sound) {
        if (borya.isRemoved() || !(borya.level() instanceof ServerLevel world)) {
            return;
        }
        speaksTo = System.currentTimeMillis() + sound.length * 1000L / RATE + TAIL;
        listeners(borya, world).forEach((bridge, who) -> {
            try {
                bridge.play(borya, sound, who::contains);
            } catch (RuntimeException | LinkageError e) {
                McFriend.LOGGER.warn("Голос: {} не сыграл фразу", bridge.name(), e);
            }
        });
    }

    /** Those near him. Whoever has both mods hears him through one of them only. */
    private static Map<VoiceBridge, Set<UUID>> listeners(BoryaEntity borya, ServerLevel world) {
        Map<VoiceBridge, Set<UUID>> all = new HashMap<>();
        for (ServerPlayer player : world.players()) {
            if (player.distanceTo(borya) > DISTANCE) {
                continue;
            }
            BRIDGES.stream().filter(bridge -> bridge.connected(player)).findFirst()
                .ifPresent(bridge -> all.computeIfAbsent(bridge, one -> new HashSet<>()).add(player.getUUID()));
        }
        return all;
    }

    /** Without the signs that are only for the eyes. */
    static String words(String text) {
        String words = text.replaceAll("[*_`~#<>\\[\\]|]|\\p{So}|\\p{Cs}|\\p{Cn}", " ").replaceAll("\\s+", " ").strip();
        if (words.codePoints().noneMatch(Character::isLetterOrDigit)) {
            return "";
        }
        if (words.length() <= LONGEST) {
            return words;
        }
        int end = Math.max(words.lastIndexOf(' ', LONGEST), 0);
        return words.substring(0, end == 0 ? LONGEST : end);
    }

    /** To the rate of the voice chats and to the same loudness. */
    static short[] sound(float[] samples, int rate) {
        float peak = 0.0F;
        for (float one : samples) {
            peak = Math.max(peak, Math.abs(one));
        }
        if (peak == 0.0F) {
            return new short[0];
        }
        float gain = Math.min(LOUD / peak, GAIN_MOST) * Short.MAX_VALUE;
        short[] sound = new short[(int)((long)samples.length * RATE / rate)];
        for (int i = 0; i < sound.length; i++) {
            double at = (double)i * rate / RATE;
            int left = (int)at;
            float right = samples[Math.min(left + 1, samples.length - 1)];
            sound[i] = (short)Math.round((samples[left] + (right - samples[left]) * (at - left)) * gain);
        }
        return sound;
    }
}
