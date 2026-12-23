package net.donila.friend.life;

import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** One habit of Borya: it looks around every tick, itself decides how often, and keeps its memory in his save data. */
interface Part {
    /** @param you the nearest player within 32 blocks, or {@code null} */
    default void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
    }

    default void save(CompoundTag t, HolderLookup.Provider lookup) {
    }

    default void load(CompoundTag t, HolderLookup.Provider lookup) {
    }
}
