package net.donila.friend.okno;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the player has pressed in the window; the server checks everything again. */
public record OrderPacket(CompoundTag data) implements CustomPacketPayload {
    public static final Type<OrderPacket> TYPE = new Type<>(McFriend.id("borya_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OrderPacket> CODEC = StreamCodec.of(
        (buf, packet) -> buf.writeNbt(packet.data), buf -> new OrderPacket(buf.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
