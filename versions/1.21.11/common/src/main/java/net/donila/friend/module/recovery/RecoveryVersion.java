package net.donila.friend.module.recovery;

import net.minecraft.world.level.saveddata.SavedDataType;
import net.donila.friend.platform.Mc;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

final class RecoveryVersion extends SavedData {
    final Map<UUID, RecoveryTarget> targets = new HashMap<>();

    private static final SavedDataType<RecoveryVersion> TYPE = Mc.saved("mcfriend_recovery", RecoveryVersion::new, RecoveryVersion::load, RecoveryVersion::save);

    static RecoveryVersion get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            TYPE);
    }

    private static RecoveryVersion load(CompoundTag tag) {
        RecoveryVersion data = new RecoveryVersion();
        data.targets.putAll(RecoveryTarget.loadAll(tag));
        return data;
    }

    private CompoundTag save(CompoundTag tag) {
        return RecoveryTarget.saveAll(tag, targets);
    }

    static boolean sameStack(ItemStack first, ItemStack second) {
        return ItemStack.isSameItemSameComponents(first, second);
    }
}
