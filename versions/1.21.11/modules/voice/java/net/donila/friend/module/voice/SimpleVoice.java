package net.donila.friend.module.voice;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.EntityAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import java.util.UUID;
import java.util.function.Predicate;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.voice.Voice;
import net.donila.friend.voice.VoiceBridge;
import net.minecraft.server.level.ServerPlayer;

/** Simple Voice Chat. The mod itself makes this object, so without it the class is never touched. */
public final class SimpleVoice implements VoicechatPlugin, VoiceBridge {
    private static final String CATEGORY = "mcfriend_borya";
    private volatile VoicechatServerApi api;

    @Override
    public String getPluginId() {
        return "mcfriend";
    }

    @Override
    public void registerEvents(EventRegistration events) {
        events.registerEvent(VoicechatServerStartedEvent.class, event -> this.started(event.getVoicechat()));
        events.registerEvent(VoicechatServerStoppedEvent.class, event -> this.api = null);
        Voice.join(this);
    }

    /** His own loudness slider in the window of the mod. */
    private void started(VoicechatServerApi now) {
        now.registerVolumeCategory(now.volumeCategoryBuilder().setId(CATEGORY).setName("Borya").setDescription("Borya's voice").build());
        this.api = now;
    }

    @Override
    public String name() {
        return "Simple Voice Chat";
    }

    @Override
    public boolean connected(ServerPlayer player) {
        VoicechatServerApi now = this.api;
        VoicechatConnection connection = now == null ? null : now.getConnectionOf(player.getUUID());
        return connection != null && connection.isInstalled() && connection.isConnected() && !connection.isDisabled();
    }

    @Override
    public void play(BoryaEntity borya, short[] sound, Predicate<UUID> hears) {
        VoicechatServerApi now = this.api;
        EntityAudioChannel channel = now == null ? null : now.createEntityAudioChannel(UUID.randomUUID(), now.fromEntity(borya));
        if (channel != null) {
            channel.setCategory(CATEGORY);
            channel.setDistance(Voice.DISTANCE);
            channel.setFilter(player -> hears.test(player.getUuid()));
            OpusEncoder encoder = now.createEncoder();
            AudioPlayer player = now.createAudioPlayer(channel, encoder, sound);
            player.setOnStopped(encoder::close);
            player.startPlaying();
        }
    }
}
