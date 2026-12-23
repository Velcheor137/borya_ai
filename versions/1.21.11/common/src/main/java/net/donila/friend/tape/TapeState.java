package net.donila.friend.tape;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** How the clearing goes, for the one who holds the tape. */
public record TapeState(CompoundTag data) implements CustomPacketPayload {
    public static final Type<TapeState> TYPE = new Type<>(McFriend.id("tape_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TapeState> CODEC = StreamCodec.of(
        (buf, packet) -> buf.writeNbt(packet.data), buf -> new TapeState(buf.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
