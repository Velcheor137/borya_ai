package net.donila.friend.tablet;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** How the search for the book goes, for the one who holds the tablet. */
public record TabletState(CompoundTag data) implements CustomPacketPayload {
    public static final Type<TabletState> TYPE = new Type<>(McFriend.id("tablet_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TabletState> CODEC = StreamCodec.of(
        (buf, packet) -> buf.writeNbt(packet.data), buf -> new TabletState(buf.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
