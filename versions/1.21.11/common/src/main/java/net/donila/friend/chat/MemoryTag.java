package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.List;
import net.donila.friend.platform.Mc;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Memories in Borya's save data. An old save without them reads as an empty list. */
public final class MemoryTag {
    private static final String KEY = "Память";

    private MemoryTag() {
    }

    public static void save(Memories memories, CompoundTag tag) {
        ListTag list = new ListTag();
        for (Memories.Memory m : memories.all()) {
            CompoundTag one = new CompoundTag();
            one.putInt("id", m.id());
            if (m.player() != null) {
                Mc.putUUID(one, "who", m.player());
            }
            one.putString("kind", m.kind().name());
            one.putString("text", m.text());
            one.putLong("when", m.when());
            one.putString("wood", m.wood());
            one.putString("world", m.world());
            one.putInt("x", m.x());
            one.putInt("z", m.z());
            one.putInt("radius", m.radius());
            list.add(one);
        }
        tag.put(KEY, list);
    }

    public static void load(Memories memories, CompoundTag tag) {
        List<Memories.Memory> saved = new ArrayList<>();
        ListTag list = tag.getListOrEmpty(KEY);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompoundOrEmpty(i);
            for (Memories.Kind kind : Memories.Kind.values()) {
                if (kind.name().equals(one.getStringOr("kind", ""))) {
                    saved.add(new Memories.Memory(
                        one.getIntOr("id", i + 1),
                        Mc.hasUUID(one, "who") ? Mc.getUUID(one, "who") : null,
                        kind,
                        one.getStringOr("text", ""),
                        one.getLongOr("when", 0L),
                        one.getStringOr("wood", ""),
                        one.getStringOr("world", ""),
                        one.getIntOr("x", 0),
                        one.getIntOr("z", 0),
                        one.getIntOr("radius", 0)
                    ));
                }
            }
        }
        memories.load(saved);
    }
}
