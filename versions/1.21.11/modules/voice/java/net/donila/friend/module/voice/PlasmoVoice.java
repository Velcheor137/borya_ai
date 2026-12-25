package net.donila.friend.module.voice;

import java.util.UUID;
import java.util.function.Predicate;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.voice.Hearing;
import net.donila.friend.voice.Voice;
import net.donila.friend.voice.VoiceBridge;
import net.minecraft.server.level.ServerPlayer;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.audio.codec.AudioDecoder;
import su.plo.voice.api.audio.codec.CodecException;
import su.plo.voice.api.encryption.EncryptionException;
import su.plo.voice.api.event.EventPriority;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.audio.line.ServerSourceLine;
import su.plo.voice.api.server.audio.provider.ArrayAudioFrameProvider;
import su.plo.voice.api.server.audio.source.AudioSender;
import su.plo.voice.api.server.audio.source.ServerEntitySource;
import su.plo.voice.api.server.event.audio.source.PlayerSpeakEvent;
import su.plo.voice.api.server.player.VoicePlayer;

/** Plasmo Voice. His voice has its own line there, with its own loudness slider. */
@Addon(id = "pv-addon-borya", name = "Borya", version = "1.0.0", authors = "DoNila")
public final class PlasmoVoice implements AddonInitializer, VoiceBridge {
    @InjectPlasmoVoice
    private PlasmoVoiceServer server;
    private volatile ServerSourceLine line;
    private AudioDecoder decoder;

    /** Only when the mod is here. */
    public static void register() {
        PlasmoVoice voice = new PlasmoVoice();
        PlasmoVoiceServer.getAddonsLoader().load(voice);
        Voice.join(voice);
    }

    @Override
    public void onAddonInitialize() {
        this.line = this.server.getSourceLineManager()
            .createBuilder(this, "mcfriend_borya", "mcfriend.voice.borya", "plasmovoice:textures/icons/speaker_priority.png", 15).build();
        this.server.getEventBus().register(this, PlayerSpeakEvent.class, EventPriority.NORMAL, this::hears);
    }

    @Override
    public synchronized void onAddonShutdown() {
        this.line = null;
        if (this.decoder != null) {
            this.decoder.close();
            this.decoder = null;
        }
    }

    /** Comes from the thread of the mod. */
    private synchronized void hears(PlayerSpeakEvent event) {
        UUID who = event.getPlayer().getInstance().getUuid();
        if (this.line == null || !Hearing.listensTo(who)) {
            return;
        }
        try {
            if (this.decoder == null) {
                this.decoder = this.server.createOpusDecoder(false);
            }
            Hearing.hears(who, this.decoder.decode(this.server.getDefaultEncryption().decrypt(event.getPacket().getData())));
        } catch (EncryptionException | CodecException | RuntimeException | LinkageError e) {
            Hearing.failed(this, e);
        }
    }

    @Override
    public String name() {
        return "Plasmo Voice";
    }

    @Override
    public boolean connected(ServerPlayer player) {
        return this.line != null && this.server.getPlayerManager().getPlayerById(player.getUUID()).filter(one -> one.hasVoiceChat() && !one.isVoiceDisabled()).isPresent();
    }

    @Override
    public void play(BoryaEntity borya, short[] sound, Predicate<UUID> hears) {
        ServerSourceLine now = this.line;
        if (now == null) {
            return;
        }
        ServerEntitySource source = now.createEntitySource(this.server.getMinecraftServer().getEntityByInstance(borya), false);
        source.addFilter((VoicePlayer player) -> hears.test(player.getInstance().getUuid()));
        ArrayAudioFrameProvider frames = new ArrayAudioFrameProvider(this.server, false);
        frames.addSamples(sound);
        AudioSender sender = source.createAudioSender(frames, (short)Voice.DISTANCE);
        sender.onStop(() -> {
            frames.close();
            source.remove();
        });
        sender.start();
    }
}
