package net.donila.friend.chat;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Changes his wardrobe: it is kept on the client, so the server can only ask. */
public record LookAsk(CompoundTag data) implements CustomPacketPayload {
    public static final Type<LookAsk> TYPE = new Type<>(McFriend.id("look_ask"));
    public static final StreamCodec<FriendlyByteBuf, LookAsk> CODEC = CustomPacketPayload.codec((ask, buf) -> buf.writeNbt(ask.data()), buf -> new LookAsk(buf.readNbt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
