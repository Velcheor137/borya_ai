package net.donila.friend.chat;

import net.donila.friend.McFriend;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The server asks the client for one frame from Borya's eyes toward the given point. */
public record PhotoAsk(int number, int borya, double x, double y, double z) implements CustomPacketPayload {
    public static final Type<PhotoAsk> TYPE = new Type<>(McFriend.id("photo_ask"));
    public static final StreamCodec<FriendlyByteBuf, PhotoAsk> CODEC = CustomPacketPayload.codec(PhotoAsk::write, PhotoAsk::read);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.number);
        buf.writeVarInt(this.borya);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
    }

    private static PhotoAsk read(FriendlyByteBuf buf) {
        return new PhotoAsk(buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }
}
