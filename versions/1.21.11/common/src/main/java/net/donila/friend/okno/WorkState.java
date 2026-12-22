package net.donila.friend.okno;

import net.donila.friend.McFriend;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * The line of the order in progress for the screen of the player.
 *
 * @param work what he does, empty when there is no order
 * @param goal zero when the end is not a number
 */
public record WorkState(String work, ItemStack icon, int have, int goal) implements CustomPacketPayload {
    public static final WorkState NONE = new WorkState("", ItemStack.EMPTY, 0, 0);
    public static final Type<WorkState> TYPE = new Type<>(McFriend.id("borya_work"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkState> CODEC = StreamCodec.of(WorkState::writePacket, WorkState::readPacket);

    private static void writePacket(RegistryFriendlyByteBuf buf, WorkState state) {
        buf.writeUtf(state.work);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, state.icon);
        buf.writeVarInt(state.have);
        buf.writeVarInt(state.goal);
    }

    private static WorkState readPacket(RegistryFriendlyByteBuf buf) {
        return new WorkState(buf.readUtf(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt());
    }

    boolean same(WorkState other) {
        return other != null && this.work.equals(other.work) && this.have == other.have && this.goal == other.goal && ItemStack.matches(this.icon, other.icon);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
