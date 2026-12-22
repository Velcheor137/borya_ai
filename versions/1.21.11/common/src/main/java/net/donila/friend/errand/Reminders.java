package net.donila.friend.errand;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.donila.friend.platform.Mc;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** «Напомни через десять минут про печку». */
public final class Reminders {
    public static final int MOST = 10;
    public static final int MINUTE = 1200;
    public static final int LONGEST = 180;
    private static final String KEY = "Reminders";
    private final List<One> all = new ArrayList<>();

    public record One(UUID player, String text, long at) {
    }

    public boolean add(UUID player, String text, int minutes, long now) {
        if (this.all.size() >= MOST) {
            return false;
        }
        this.all.add(new One(player, text, now + (long)minutes * MINUTE));
        return true;
    }

    /** Takes out one reminder that is due, or returns {@code null}. */
    public One due(UUID player, long now) {
        for (Iterator<One> it = this.all.iterator(); it.hasNext();) {
            One one = it.next();
            if (one.at() <= now && one.player().equals(player)) {
                it.remove();
                return one;
            }
        }
        return null;
    }

    public void save(CompoundTag to) {
        ListTag list = new ListTag();
        for (One one : this.all) {
            CompoundTag t = new CompoundTag();
            Mc.putUUID(t, "who", one.player());
            t.putString("text", one.text());
            t.putLong("at", one.at());
            list.add(t);
        }
        to.put(KEY, list);
    }

    public void load(CompoundTag from) {
        this.all.clear();
        ListTag list = from.getListOrEmpty(KEY);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompoundOrEmpty(i);
            this.all.add(new One(Mc.getUUID(t, "who"), t.getStringOr("text", ""), t.getLongOr("at", 0L)));
        }
    }
}
