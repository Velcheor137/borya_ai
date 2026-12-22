package net.donila.friend.talk;

import net.donila.friend.McFriend;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CarrySpeech(String mood) implements CustomPacketPayload {
    public static final Type<CarrySpeech> TYPE = new Type(McFriend.id("carry_speech"));
    public static final StreamCodec<FriendlyByteBuf, CarrySpeech> CODEC = CustomPacketPayload.codec(CarrySpeech::write, CarrySpeech::read);

    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(mood);
    }

    private static CarrySpeech read(FriendlyByteBuf buf) {
        return new CarrySpeech(buf.readUtf(32767));
    }
}
