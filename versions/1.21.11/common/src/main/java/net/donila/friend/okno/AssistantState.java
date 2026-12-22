package net.donila.friend.okno;

import net.donila.friend.McFriend;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Orders with their reasons, the bag, the memories: everything the tabs of the window show. */
public record AssistantState(CompoundTag data) implements CustomPacketPayload {
    public static final Type<AssistantState> TYPE = new Type<>(McFriend.id("borya_assistant"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AssistantState> CODEC = StreamCodec.of(
        (buf, packet) -> buf.writeNbt(packet.data), buf -> new AssistantState(buf.readNbt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
