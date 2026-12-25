package net.donila.friend.voice;

import java.util.UUID;
import java.util.function.Predicate;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.server.level.ServerPlayer;

/** A voice chat mod that is installed. Called on the server thread. */
public interface VoiceBridge {
    String name();

    /** The player hears through this mod right now. */
    boolean connected(ServerPlayer player);

    /** Plays the sound from Borya himself: {@link Voice#RATE}, one channel. */
    void play(BoryaEntity borya, short[] sound, Predicate<UUID> hears);
}
