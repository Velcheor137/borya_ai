package net.donila.friend.tape;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the player has pressed in the window of the tape; the server checks everything again. */
public record TapeOrder(CompoundTag data) implements CustomPacketPayload {
    public static final Type<TapeOrder> TYPE = new Type<>(McFriend.id("tape_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TapeOrder> CODEC = StreamCodec.of(
        (buf, packet) -> buf.writeNbt(packet.data), buf -> new TapeOrder(buf.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
