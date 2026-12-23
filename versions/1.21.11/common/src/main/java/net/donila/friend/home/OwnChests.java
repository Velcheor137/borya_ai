package net.donila.friend.home;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.box.Box;
import net.donila.friend.platform.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Chests that belong to Borya: he keeps his finds there and remembers where each comes from. */
public final class OwnChests extends SavedData {
    public static final int MOST = 6;
    static final int STORIES = 40;
    public static final SavedDataType<OwnChests> FACTORY = Mc.saved("mcfriend_own_chests", OwnChests::new, OwnChests::load, OwnChests::save);
    private final List<One> all = new ArrayList<>();

    /** @param content what was inside when he looked there last, by the names of the items */
    public record One(BlockPos where, Map<String, Integer> content, List<Find> finds) {
    }

    /** «Пластинка, день 12, в шахте». */
    public record Find(String what, long day, String place) {
    }

    /** What has changed since he looked there. */
    public record Change(Map<String, Integer> gone, Map<String, Integer> come) {
    }

    public static OwnChests of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY);
    }

    public static boolean is(Level level, BlockPos where) {
        if (!(level instanceof ServerLevel world)) {
            return false;
        }
        OwnChests own = of(world);
        return !own.all.isEmpty() && (own.at(where) != null || Box.half(level, where).stream().anyMatch(half -> own.at(half) != null));
    }

    public List<One> all() {
        return List.copyOf(this.all);
    }

    public One at(BlockPos where) {
        return this.all.stream().filter(one -> one.where().equals(where)).findFirst().orElse(null);
    }

    public boolean add(BlockPos where) {
        if (this.all.size() >= MOST || this.at(where) != null) {
            return false;
        }
        this.all.add(new One(where.immutable(), new LinkedHashMap<>(), new ArrayList<>()));
        this.setDirty();
        return true;
    }

    public boolean remove(BlockPos where) {
        boolean was = this.all.removeIf(one -> one.where().equals(where));
        if (was) {
            this.setDirty();
        }
        return was;
    }

    public void remember(One one, String what, long day, String place) {
        one.finds().removeIf(find -> find.what().equals(what));
        one.finds().add(new Find(what, day, place));
        if (one.finds().size() > STORIES) {
            one.finds().remove(0);
        }
        this.setDirty();
    }

    /** Compares with what he left there and remembers the new state. */
    public Change look(One one, Map<String, Integer> now) {
        Map<String, Integer> gone = new LinkedHashMap<>();
        Map<String, Integer> come = new LinkedHashMap<>();
        one.content().forEach((what, n) -> {
            if (now.getOrDefault(what, 0) < n) {
                gone.put(what, n - now.getOrDefault(what, 0));
            }
        });
        now.forEach((what, n) -> {
            if (one.content().getOrDefault(what, 0) < n) {
                come.put(what, n - one.content().getOrDefault(what, 0));
            }
        });
        this.left(one, now);
        return new Change(gone, come);
    }

    public void left(One one, Map<String, Integer> now) {
        one.content().clear();
        one.content().putAll(now);
        this.setDirty();
    }

    public CompoundTag save(CompoundTag t) {
        ListTag list = new ListTag();
        for (One one : this.all) {
            CompoundTag c = new CompoundTag();
            c.putLong("where", one.where().asLong());
            CompoundTag content = new CompoundTag();
            one.content().forEach(content::putInt);
            c.put("content", content);
            ListTag finds = new ListTag();
            for (Find find : one.finds()) {
                CompoundTag f = new CompoundTag();
                f.putString("what", find.what());
                f.putLong("day", find.day());
                f.putString("place", find.place());
                finds.add(f);
            }
            c.put("finds", finds);
            list.add(c);
        }
        t.put("chests", list);
        return t;
    }

    public static OwnChests load(CompoundTag t) {
        OwnChests own = new OwnChests();
        ListTag list = t.getListOrEmpty("chests");
        for (int i = 0; i < list.size() && i < MOST; i++) {
            CompoundTag c = list.getCompoundOrEmpty(i);
            One one = new One(BlockPos.of(c.getLongOr("where", 0L)), new LinkedHashMap<>(), new ArrayList<>());
            CompoundTag content = c.getCompoundOrEmpty("content");
            content.keySet().forEach(what -> one.content().put(what, content.getIntOr(what, 0)));
            ListTag finds = c.getListOrEmpty("finds");
            for (int k = 0; k < finds.size(); k++) {
                CompoundTag f = finds.getCompoundOrEmpty(k);
                one.finds().add(new Find(f.getStringOr("what", ""), f.getLongOr("day", 0L), f.getStringOr("place", "")));
            }
            own.all.add(one);
        }
        return own;
    }
}
