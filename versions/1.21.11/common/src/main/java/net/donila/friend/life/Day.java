package net.donila.friend.life;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Gesture;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.task.Foe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

/** What has happened today, and the evening by the fire when he tells about it. */
public final class Day implements Part {
    private static final long LONG = 24000L;
    private static final int KEEPS = 40;
    private static final int TELLS = 5;
    private static final int EVENING = 12000;
    private static final int NIGHT = 15500;
    private static final double NEAR = 8.0;
    /** Both have to be still for so many looks, one look a second. */
    private static final int STILL = 10;
    private final List<Fact> facts = new ArrayList<>();
    private int[] morning = new int[4];
    private long today = -1L;
    private long told = -1L;
    private int still;
    private Vec3 stood = Vec3.ZERO;
    private long now;
    private int sits;
    private BlockPos fire;

    /** @param bright dangerous or funny: such things are told first */
    public record Fact(String text, long when, boolean bright) {
    }

    public void add(String text, boolean bright) {
        this.facts.removeIf(one -> one.text().equals(text));
        this.facts.add(new Fact(text, this.now, bright));
        if (this.facts.size() > KEEPS) {
            this.facts.stream().filter(one -> !one.bright()).findFirst().or(() -> this.facts.stream().findFirst()).ifPresent(this.facts::remove);
        }
    }

    /** Bright ones first, but told in the order in which they happened. */
    static List<Fact> pick(List<Fact> facts, int most) {
        return facts.stream().sorted(Comparator.comparing(Fact::bright, Comparator.reverseOrder()).thenComparing(Fact::when, Comparator.reverseOrder()))
            .limit(most).sorted(Comparator.comparingLong(Fact::when)).toList();
    }

    /** The story of the day in the words of the mod, or an empty string for a quiet day. */
    public String words(BoryaEntity who) {
        this.facts.removeIf(one -> this.now - one.when() > LONG || this.now < one.when());
        List<String> all = new ArrayList<>(pick(this.facts, TELLS).stream().map(Fact::text).toList());
        Tally tally = who.life().tally;
        this.count(all, "нарубил брёвен", tally.logs - this.morning[0]);
        this.count(all, "накопал руды", tally.ores - this.morning[1]);
        this.count(all, "победил врагов", tally.kills - this.morning[2]);
        this.count(all, "поставил блоков", tally.laid - this.morning[3]);
        return String.join("; ", all);
    }

    private void count(List<String> all, String what, int n) {
        if (n > 0) {
            all.add("Боря " + what + ": " + n);
        }
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        this.now = world.getGameTime();
        if (this.sits > 0) {
            this.sits--;
            if (this.fire != null) {
                who.eyes().lookHead(this.fire.getCenter(), 5);
            }
        }
        if (who.tickCount % 20 != 0) {
            return;
        }
        long day = Life.day(world);
        if (day != this.today) {
            this.today = day;
            Tally tally = who.life().tally;
            this.morning = new int[] {tally.logs, tally.ores, tally.kills, tally.laid};
        }
        long time = world.getDayTime() % LONG;
        if (this.told == day || time < EVENING || time > NIGHT || you == null || !Life.calm(who) || you.distanceTo(who) > NEAR) {
            this.still = 0;
            return;
        }
        Vec3 stands = you.position().add(who.position());
        this.still = stands.distanceTo(this.stood) < 1.0 ? this.still + 1 : 0;
        this.stood = stands;
        if (this.still < STILL) {
            return;
        }
        this.still = 0;
        this.fire = fire(world, who.blockPosition());
        HomeMemory.Home home = who.home().home();
        if (this.fire == null && (home == null || Math.hypot(home.x() - who.getX(), home.z() - who.getZ()) > NEAR)) {
            return;
        }
        this.told = day;
        String words = this.words(who);
        if (words.isEmpty()) {
            return;
        }
        who.life().closer(who, you, "вечер вместе", 2);
        who.askedGesture(Gesture.SIT);
        this.sits = 200;
        BoryaChat.tells(you, who, "Вечер, вы сидите рядом. Сегодня было: " + words + ". Вспомни этот день в двух-трёх коротких фразах, сначала самое опасное или смешное.",
            "Хороший был день. " + short_(words), () -> !Foe.nearbyDangerous(who));
    }

    private static String short_(String words) {
        String first = words.split("; ")[0];
        return Character.toUpperCase(first.charAt(0)) + first.substring(1) + ".";
    }

    private static BlockPos fire(ServerLevel world, BlockPos at) {
        return BlockPos.betweenClosedStream(at.offset(-8, -2, -8), at.offset(8, 3, 8)).filter(p -> world.isLoaded(p) && CampfireBlock.isLitCampfire(world.getBlockState(p)))
            .map(BlockPos::immutable).findFirst().orElse(null);
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (Fact one : this.facts) {
            CompoundTag f = new CompoundTag();
            f.putString("text", one.text());
            f.putLong("when", one.when());
            f.putBoolean("bright", one.bright());
            list.add(f);
        }
        t.put("facts", list);
        t.putIntArray("morning", this.morning);
        t.putLong("today", this.today);
        t.putLong("told", this.told);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.facts.clear();
        t.getListOrEmpty("facts").compoundStream().forEach(f -> this.facts.add(new Fact(f.getStringOr("text", ""), f.getLongOr("when", 0L), f.getBooleanOr("bright", false))));
        int[] n = t.getIntArray("morning").orElse(new int[0]);
        this.morning = n.length == 4 ? n : new int[4];
        this.today = t.getLongOr("today", -1L);
        this.told = t.getLongOr("told", -1L);
    }
}
