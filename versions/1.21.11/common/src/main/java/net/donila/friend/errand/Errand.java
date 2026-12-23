package net.donila.friend.errand;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.donila.friend.platform.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** One small thing the player has asked for. It is kept in the world and goes on after danger or a restart. */
public final class Errand {
    public static final int RADIUS = 16;
    public static final int FAR = 32;
    /** Thrown so long ago still counts for «держи», in ticks. */
    static final int THROWN = 600;

    public enum Kind {
        GATHER("собирает вещи", 3600),
        GIFT("идёт за тем, что ты бросил", 1800),
        COME("подходит к тебе", 1800),
        GO("идёт, куда показали", 1800),
        GIVE("несёт тебе вещи", 1800),
        CHEST("несёт вещи в сундук", 1800),
        PLANT("сажает саженцы", 3600);

        public final String word;
        public final int longest;

        Kind(String word, int longest) {
            this.word = word;
            this.longest = longest;
        }
    }

    public final Kind kind;
    public final UUID whose;
    public String what = "";
    public int number;
    public BlockPos place = BlockPos.ZERO;
    public int radius = RADIUS;
    public boolean keep;
    /** The gathering is over, and he brings it to the player. */
    public boolean carrying;
    public int spent;
    public int taken;
    public int unreached;
    public long waitTo;
    /** What he answers when the road is found; not saved, like the scares. */
    public String say = "";
    /** How many times lava or fire has driven him away from it. */
    public int scares;
    /** What he has taken for the player and has not handed over yet. */
    public final List<ItemStack> got = new ArrayList<>();

    public Errand(Kind kind, UUID whose) {
        this.kind = kind;
        this.whose = whose;
    }

    /** Lying things this errand is about: he counts them himself, so the usual pickup must leave them alone. */
    public boolean about(ItemEntity lying) {
        if (this.carrying || !lying.isAlive()) {
            return false;
        }
        if (this.kind == Kind.GIFT) {
            Entity owner = lying.getOwner();
            return owner != null && owner.getUUID().equals(this.whose) && lying.getAge() <= THROWN + this.spent;
        }
        return this.kind == Kind.GATHER && lying.position().distanceTo(this.place.getCenter()) <= this.radius + 1.0 && Things.filter(this.what).test(lying.getItem());
    }

    public boolean enough() {
        return this.number > 0 && this.taken >= this.number;
    }

    public void add(ItemStack more) {
        this.taken += more.getCount();
        for (ItemStack one : this.got) {
            if (ItemStack.isSameItemSameComponents(one, more)) {
                one.grow(more.getCount());
                return;
            }
        }
        this.got.add(more.copy());
    }

    /** «Саженец дуба ×5, Палка ×2». */
    public static String words(List<ItemStack> stacks) {
        Map<String, Integer> all = new LinkedHashMap<>();
        stacks.forEach(s -> all.merge(s.getHoverName().getString(), s.getCount(), Integer::sum));
        return all.entrySet().stream().map(e -> e.getKey() + (e.getValue() > 1 ? " ×" + e.getValue() : "")).collect(Collectors.joining(", "));
    }

    public CompoundTag save(HolderLookup.Provider lookup) {
        CompoundTag t = new CompoundTag();
        t.putString("kind", this.kind.name());
        Mc.putUUID(t, "who", this.whose);
        t.putString("what", this.what);
        t.putInt("number", this.number);
        t.putLong("place", this.place.asLong());
        t.putInt("radius", this.radius);
        t.putBoolean("keep", this.keep);
        t.putBoolean("carrying", this.carrying);
        t.putInt("spent", this.spent);
        t.putInt("taken", this.taken);
        t.putInt("unreached", this.unreached);
        t.putLong("waitTo", this.waitTo);
        ListTag things = new ListTag();
        for (ItemStack one : this.got) {
            CompoundTag thing = new CompoundTag();
            thing.put("item", Mc.save(one.copyWithCount(1), lookup));
            thing.putInt("count", one.getCount());
            things.add(thing);
        }
        t.put("got", things);
        return t;
    }

    /** @return {@code null} when the record is of a kind this version does not know */
    public static Errand load(CompoundTag t, HolderLookup.Provider lookup) {
        Kind kind;
        try {
            kind = Kind.valueOf(t.getStringOr("kind", ""));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
        Errand e = new Errand(kind, Mc.getUUID(t, "who"));
        e.what = t.getStringOr("what", "");
        e.number = t.getIntOr("number", 0);
        e.place = BlockPos.of(t.getLongOr("place", 0L));
        e.radius = t.getIntOr("radius", RADIUS);
        e.keep = t.getBooleanOr("keep", false);
        e.carrying = t.getBooleanOr("carrying", false);
        e.spent = t.getIntOr("spent", 0);
        e.taken = t.getIntOr("taken", 0);
        e.unreached = t.getIntOr("unreached", 0);
        e.waitTo = t.getLongOr("waitTo", 0L);
        ListTag things = t.getListOrEmpty("got");
        for (int i = 0; i < things.size(); i++) {
            CompoundTag thing = things.getCompoundOrEmpty(i);
            Mc.parse(lookup, thing.get("item")).ifPresent(one -> e.got.add(one.copyWithCount(thing.getIntOr("count", 1))));
        }
        return e;
    }
}
