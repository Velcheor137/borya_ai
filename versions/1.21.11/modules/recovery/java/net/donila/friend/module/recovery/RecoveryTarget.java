package net.donila.friend.module.recovery;

import net.donila.friend.platform.Mc;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;

record RecoveryTarget(String provider, UUID owner, UUID death, Identifier dimension, BlockPos pos,
                      UUID entity, boolean transferUsed) {
    RecoveryTarget used() {
        return new RecoveryTarget(provider, owner, death, dimension, pos, entity, true);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("provider", provider);
        Mc.putUUID(tag, "owner", owner);
        Mc.putUUID(tag, "death", death);
        tag.putString("dimension", dimension.toString());
        tag.putLong("pos", pos.asLong());
        if (entity != null) Mc.putUUID(tag, "entity", entity);
        tag.putBoolean("transferUsed", transferUsed);
        return tag;
    }

    static Map<UUID, RecoveryTarget> loadAll(CompoundTag tag) {
        Map<UUID, RecoveryTarget> targets = new HashMap<>();
        for (var entry : tag.getListOrEmpty("targets")) {
            if (!(entry instanceof CompoundTag saved) || !Mc.hasUUID(saved, "owner") || !Mc.hasUUID(saved, "death")) continue;
            String provider = saved.getStringOr("provider", "");
            Identifier dimension = Identifier.tryParse(saved.getStringOr("dimension", ""));
            if (dimension == null || (!provider.equals("corpse") && !provider.equals("gravestone"))) continue;
            UUID owner = Mc.getUUID(saved, "owner");
            UUID entity = Mc.hasUUID(saved, "entity") ? Mc.getUUID(saved, "entity") : null;
            if (provider.equals("corpse") && entity == null) continue;
            targets.put(owner, new RecoveryTarget(provider, owner, Mc.getUUID(saved, "death"), dimension,
                BlockPos.of(saved.getLongOr("pos", 0L)), entity, saved.getBooleanOr("transferUsed", false)));
        }
        return targets;
    }

    static CompoundTag saveAll(CompoundTag tag, Map<UUID, RecoveryTarget> targets) {
        ListTag entries = new ListTag();
        for (RecoveryTarget target : targets.values()) entries.add(target.save());
        tag.put("targets", entries);
        return tag;
    }
}
