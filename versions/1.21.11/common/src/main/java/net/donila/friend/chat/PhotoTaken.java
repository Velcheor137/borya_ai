package net.donila.friend.chat;

import net.donila.friend.McFriend;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The frame itself, a JPEG. An empty one means the client could not take it. */
public record PhotoTaken(int number, byte[] jpeg) implements CustomPacketPayload {
    public static final int LARGEST = 512 * 1024;
    public static final Type<PhotoTaken> TYPE = new Type<>(McFriend.id("photo_taken"));
    public static final StreamCodec<FriendlyByteBuf, PhotoTaken> CODEC = CustomPacketPayload.codec(PhotoTaken::write, PhotoTaken::read);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.number);
        buf.writeByteArray(this.jpeg);
    }

    private static PhotoTaken read(FriendlyByteBuf buf) {
        return new PhotoTaken(buf.readVarInt(), buf.readByteArray(LARGEST));
    }
}
