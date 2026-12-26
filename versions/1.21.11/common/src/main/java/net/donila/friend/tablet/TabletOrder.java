package net.donila.friend.tablet;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the player has pressed in the window of the tablet; the server checks everything again. */
public record TabletOrder(CompoundTag data) implements CustomPacketPayload {
    public static final Type<TabletOrder> TYPE = new Type<>(McFriend.id("tablet_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TabletOrder> CODEC = StreamCodec.of(
        (buf, packet) -> buf.writeNbt(packet.data), buf -> new TabletOrder(buf.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
