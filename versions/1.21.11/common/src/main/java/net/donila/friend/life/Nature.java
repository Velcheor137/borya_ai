package net.donila.friend.life;

import java.util.ArrayList;
import java.util.List;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What he has become from the life together: brave, hard-working, grumpy. It changes slowly, half a point a day at most. */
public final class Nature implements Part {
    static final double MIDDLE = 5.0;
    static final double A_DAY = 0.5;
    private static final double SHIFT = 0.02;
    private static final int BUSY = 64;
    private final double[] now = {MIDDLE, MIDDLE, MIDDLE};
    private final double[] morning = {MIDDLE, MIDDLE, MIDDLE};
    private long day = -1L;
    private int work;
    private boolean fell;

    public enum Trait {
        COURAGE("смелый", "пугливый", "стал смелее", "стал пугливее"),
        WORK("трудолюбивый", "ленивый", "втянулся в работу", "обленился"),
        GRUMBLE("ворчливый", "покладистый", "разворчался", "подобрел");

        final String much;
        final String little;
        final String up;
        final String down;

        Trait(String much, String little, String up, String down) {
            this.much = much;
            this.little = little;
            this.up = up;
            this.down = down;
        }
    }

    public void moves(Trait trait, double by) {
        int i = trait.ordinal();
        this.now[i] = Math.clamp(Math.clamp(this.now[i] + by, this.morning[i] - A_DAY, this.morning[i] + A_DAY), 0.0, 10.0);
    }

    public double value(Trait trait) {
        return this.now[trait.ordinal()];
    }

    /** How much bolder he counts himself in a fight: a tenth more or less at most. */
    public double brave() {
        return 1.0 + (this.value(Trait.COURAGE) - MIDDLE) * SHIFT;
    }

    void nextDay() {
        System.arraycopy(this.now, 0, this.morning, 0, this.now.length);
    }

    /** One line for the model, empty while he is quite ordinary. */
    public String words() {
        List<String> all = new ArrayList<>();
        for (Trait trait : Trait.values()) {
            double v = this.value(trait);
            if (v >= 6.5) {
                all.add(trait.much);
            } else if (v <= 3.5) {
                all.add(trait.little);
            }
            double today = v - this.morning[trait.ordinal()];
            if (Math.abs(today) >= 0.3) {
                all.add("сегодня " + (today > 0.0 ? trait.up : trait.down));
            }
        }
        return String.join(", ", all);
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % 40 != 0) {
            return;
        }
        Tally tally = who.life().tally;
        int done = tally.logs + tally.ores + tally.laid;
        if (Life.day(world) != this.day) {
            if (this.day >= 0L) {
                this.moves(Trait.WORK, done - this.work >= BUSY ? 0.3 : -0.1);
                this.moves(Trait.GRUMBLE, -0.1);
            }
            this.day = Life.day(world);
            this.work = done;
            this.nextDay();
        }
        boolean fallen = who.inFaint() || who.perished();
        if (fallen && !this.fell) {
            this.moves(Trait.COURAGE, -0.3);
            who.life().day.add("Боря упал без сил " + net.donila.friend.diary.Where.word(world, who.blockPosition()), true);
        }
        this.fell = fallen;
        if (you != null && who.poutsOnPrep(you)) {
            this.moves(Trait.GRUMBLE, 0.02);
        }
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag n = new CompoundTag();
        for (Trait trait : Trait.values()) {
            n.putDouble(trait.name(), this.now[trait.ordinal()]);
            n.putDouble(trait.name() + "_morning", this.morning[trait.ordinal()]);
        }
        n.putLong("day", this.day);
        n.putInt("work", this.work);
        t.put("nature", n);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag n = t.getCompoundOrEmpty("nature");
        for (Trait trait : Trait.values()) {
            this.now[trait.ordinal()] = Math.clamp(n.getDoubleOr(trait.name(), MIDDLE), 0.0, 10.0);
            this.morning[trait.ordinal()] = Math.clamp(n.getDoubleOr(trait.name() + "_morning", MIDDLE), 0.0, 10.0);
        }
        this.day = n.getLongOr("day", -1L);
        this.work = n.getIntOr("work", 0);
    }
}
