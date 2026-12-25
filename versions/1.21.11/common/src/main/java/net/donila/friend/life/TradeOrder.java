package net.donila.friend.life;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** «Продай урожай», «купи хлеба»: waits until there are villagers around. */
public final class TradeOrder {
    /** So many days he remembers it. */
    public static final int LASTS = 3;
    public final UUID whose;
    public final boolean sells;
    /** What to sell or to buy; empty for the spare harvest. */
    public final String what;
    /** How many things, 0 for as many as it comes to. */
    public final int number;
    /** Sell even when the price is going to rise. */
    public final boolean all;
    public final long day;
    /** He has been at the chest of the farm. */
    public boolean fetched;
    /** Things sold or bought, and emeralds earned or spent. */
    public int done;
    public int emeralds;
    /** Nobody to trade with here: he goes on with his life. Not saved. */
    public boolean waits;
    /** What he has bought. Not saved. */
    public final List<ItemStack> got = new ArrayList<>();

    public TradeOrder(UUID whose, boolean sells, String what, int number, boolean all, long day) {
        this.whose = whose;
        this.sells = sells;
        this.what = what;
        this.number = number;
        this.all = all;
        this.day = day;
    }

    /** How many things are still to be sold or bought. */
    public int left() {
        return this.number <= 0 ? Integer.MAX_VALUE : Math.max(0, this.number - this.done);
    }

    public boolean old(long today) {
        return today - this.day >= LASTS || today < this.day;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("whose", UUIDUtil.uuidToIntArray(this.whose));
        t.putBoolean("sells", this.sells);
        t.putString("what", this.what);
        t.putInt("number", this.number);
        t.putBoolean("all", this.all);
        t.putLong("day", this.day);
        t.putBoolean("fetched", this.fetched);
        t.putInt("done", this.done);
        t.putInt("emeralds", this.emeralds);
        return t;
    }

    /** @return {@code null} when it cannot be read */
    public static TradeOrder load(CompoundTag t) {
        int[] whose = t.getIntArray("whose").orElse(new int[0]);
        if (whose.length != 4) {
            return null;
        }
        TradeOrder order = new TradeOrder(UUIDUtil.uuidFromIntArray(whose), t.getBooleanOr("sells", true), t.getStringOr("what", ""), t.getIntOr("number", 0),
            t.getBooleanOr("all", false), t.getLongOr("day", 0L));
        order.fetched = t.getBooleanOr("fetched", false);
        order.done = t.getIntOr("done", 0);
        order.emeralds = t.getIntOr("emeralds", 0);
        return order;
    }
}
