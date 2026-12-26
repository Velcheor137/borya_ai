package net.donila.friend.life;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.state.BlockState;

/** The book a librarian is to sell: Borya breaks the lectern and puts it back until the villager has it. */
public final class BookOrder {
    private static final int SEEN = 6;
    /** A novice shows two of three goods, and only one of them is a book. */
    private static final double SHOWN = 2.0 / 3.0;
    public final UUID whose;
    public final String world;
    public final BlockPos lectern;
    /** The id of the enchantment and the lowest level that will do. */
    public final String spell;
    public final int level;
    /** The highest price that will do, in emeralds, this one included; 0 for any. */
    public int most;
    public int tries;
    /** So many times running nobody has taken the lectern. */
    public int stuck;
    /** The lectern as it stood, while he has it in his bag. */
    public BlockState taken;
    /** Whose lectern it was last. */
    public UUID villager;
    /** Given up: he only puts the lectern back. */
    public boolean ends;
    /** The player does not want what the villager sells now, although it fits. */
    public boolean skips;
    public boolean paused;
    /** Why it does not go on, in Russian for the translation. */
    public String trouble = "";
    /** What he does now, in Russian for the translation. Not saved. */
    public String step = "";
    public Offer found;
    /** What has been offered, the newest first. */
    public final Deque<Offer> seen = new ArrayDeque<>();

    public record Offer(String spell, int level, int price) {
        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("spell", this.spell);
            t.putInt("level", this.level);
            t.putInt("price", this.price);
            return t;
        }

        public static Offer load(CompoundTag t) {
            return new Offer(t.getStringOr("spell", ""), t.getIntOr("level", 1), t.getIntOr("price", 0));
        }
    }

    public BookOrder(UUID whose, String world, BlockPos lectern, String spell, int level) {
        this.whose = whose;
        this.world = world;
        this.lectern = lectern.immutable();
        this.spell = spell;
        this.level = level;
    }

    public boolean works() {
        return !this.paused && this.found == null;
    }

    public boolean fits(Offer offer) {
        return offer.spell().equals(this.spell) && offer.level() >= this.level && (this.most == 0 || offer.price() <= this.most);
    }

    /** One more villager with a book that is not the right one, or with none ({@code null}). */
    public void missed(Offer offer) {
        this.tries++;
        if (offer != null) {
            this.seen.addFirst(offer);
            if (this.seen.size() > SEEN) {
                this.seen.removeLast();
            }
        }
    }

    /** How often the book comes, from 0 to 1. @param all so many enchantments are on sale */
    public static double chance(int all, int min, int max, int level) {
        return all <= 0 || level > max ? 0.0 : SHOWN / all * (max - Math.max(level, min) + 1) / (max - min + 1);
    }

    /** The lowest and the highest price of such a book. */
    public static int[] price(int level, boolean dear) {
        int times = dear ? 2 : 1;
        return new int[] {Math.min(64, (2 + 3 * level) * times), Math.min(64, (6 + 13 * level) * times)};
    }

    /** Which part of the books from this level up costs no more than that, from 0 to 1. */
    public static double share(int level, int max, int most, boolean dear) {
        double sum = 0.0;
        for (int n = level; n <= max; n++) {
            // The game throws 2 + 3n and up to 4 + 10n more, doubles it for the dear ones and cuts it at 64.
            sum += most >= 64 ? 1.0 : Math.clamp((double)(most / (dear ? 2 : 1) - 1 - 3 * n) / (5 + 10 * n), 0.0, 1.0);
        }
        return sum / (max - level + 1);
    }

    public String words() {
        return "По просьбе игрока Боря выбивает у библиотекаря книгу " + this.spell + " " + this.level + (this.most > 0 ? " не дороже " + this.most + " изумр." : "") + ", попыток " + this.tries
            + (this.found != null ? ", нашёл за " + this.found.price() + " изумр." : this.paused ? ", остановился: " + this.trouble : "");
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("whose", UUIDUtil.uuidToIntArray(this.whose));
        t.putString("world", this.world);
        t.putLong("lectern", this.lectern.asLong());
        t.putString("spell", this.spell);
        t.putInt("level", this.level);
        t.putInt("most", this.most);
        t.putInt("tries", this.tries);
        t.putBoolean("ends", this.ends);
        t.putBoolean("skips", this.skips);
        t.putBoolean("paused", this.paused);
        t.putString("trouble", this.trouble);
        if (this.taken != null) {
            t.put("taken", NbtUtils.writeBlockState(this.taken));
        }
        if (this.found != null) {
            t.put("found", this.found.save());
        }
        ListTag seen = new ListTag();
        this.seen.forEach(one -> seen.add(one.save()));
        t.put("seen", seen);
        return t;
    }

    /** @return {@code null} when it cannot be read */
    public static BookOrder load(CompoundTag t) {
        int[] whose = t.getIntArray("whose").orElse(new int[0]);
        if (whose.length != 4) {
            return null;
        }
        BookOrder order = new BookOrder(UUIDUtil.uuidFromIntArray(whose), t.getStringOr("world", ""), BlockPos.of(t.getLongOr("lectern", 0L)), t.getStringOr("spell", ""), t.getIntOr("level", 1));
        order.most = t.getIntOr("most", 0);
        order.tries = t.getIntOr("tries", 0);
        order.ends = t.getBooleanOr("ends", false);
        order.skips = t.getBooleanOr("skips", false);
        order.paused = t.getBooleanOr("paused", false);
        order.trouble = t.getStringOr("trouble", "");
        order.taken = t.contains("taken") ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK, t.getCompoundOrEmpty("taken")) : null;
        order.found = t.contains("found") ? Offer.load(t.getCompoundOrEmpty("found")) : null;
        t.getListOrEmpty("seen").compoundStream().limit(SEEN).forEach(one -> order.seen.add(Offer.load(one)));
        return order;
    }
}
