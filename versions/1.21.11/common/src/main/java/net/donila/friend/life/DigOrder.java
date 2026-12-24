package net.donila.friend.life;

import java.util.UUID;
import net.donila.friend.platform.Mc;
import net.minecraft.nbt.CompoundTag;

/** «Накопай стак булыжника»: what to bring and how far it is. Kept in the world. */
public final class DigOrder {
    public static final int MOST = 256;

    public enum Step {
        TOOL, SEARCH, DIG, BACK
    }

    public final UUID whose;
    /** The id of the thing the player wants, not of the block it comes from. */
    public final String item;
    public final int number;
    /** How many of them he had before: those are his. */
    public final int had;
    public Step step = Step.TOOL;
    /** Places he has dug at already. */
    public int places;

    public DigOrder(UUID whose, String item, int number, int had) {
        this.whose = whose;
        this.item = item;
        this.number = Math.clamp(number, 1, MOST);
        this.had = had;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        Mc.putUUID(t, "who", this.whose);
        t.putString("item", this.item);
        t.putInt("number", this.number);
        t.putInt("had", this.had);
        t.putString("step", this.step.name());
        t.putInt("places", this.places);
        return t;
    }

    /** @return {@code null} when there is nothing sensible in the record */
    static DigOrder load(CompoundTag t) {
        if (!Mc.hasUUID(t, "who") || t.getStringOr("item", "").isEmpty()) {
            return null;
        }
        DigOrder o = new DigOrder(Mc.getUUID(t, "who"), t.getStringOr("item", ""), t.getIntOr("number", 1), t.getIntOr("had", 0));
        try {
            o.step = Step.valueOf(t.getStringOr("step", ""));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
        o.places = t.getIntOr("places", 0);
        return o;
    }
}
