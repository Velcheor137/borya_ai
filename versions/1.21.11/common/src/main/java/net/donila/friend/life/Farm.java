package net.donila.friend.life;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Marks;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.skills.BranchPerks;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.tape.Area;
import net.donila.friend.task.FarmSite;
import net.donila.friend.task.Farming;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * His own farm: a lane with water under a trapdoor in the middle, four beds to a side of it, a fence with a gate around.
 * It grows in three steps, always from the same water.
 */
public final class Farm implements Part {
    public static final int STAGES = 3;
    public static final int BEDS = 4;
    public static final String AND = "; ";
    private static final int OFTEN = 100;
    private static final int SHOWN = 1200;
    private static final int REFUSED = 12;
    private static final int SHOWN_WORKS = 3;
    private static final double NEAR = 24.0;

    /**
     * @param water the block of the ground in the middle of the lane, all the beds lie on its level
     * @param gate where the lane leads out
     */
    public record Plot(BlockPos water, Direction gate, int stage) {
        /** The first step has beds only on the right, the lane runs along the fence. */
        int left() {
            return this.stage >= 2 ? -BEDS - 1 : -1;
        }

        int right() {
            return BEDS + 1;
        }

        /** The fence across the lane; one water is enough for four rows on both sides of it. */
        public int end() {
            return this.stage >= 3 ? BEDS + 1 : 3;
        }

        public BlockPos at(int x, int z) {
            return this.water.relative(this.gate.getClockWise(), x).relative(this.gate.getOpposite(), z);
        }

        public int x(BlockPos p) {
            Direction way = this.gate.getClockWise();
            return (p.getX() - this.water.getX()) * way.getStepX() + (p.getZ() - this.water.getZ()) * way.getStepZ();
        }

        public int z(BlockPos p) {
            Direction way = this.gate.getOpposite();
            return (p.getX() - this.water.getX()) * way.getStepX() + (p.getZ() - this.water.getZ()) * way.getStepZ();
        }

        public boolean covers(BlockPos p, int margin) {
            int x = this.x(p);
            int z = this.z(p);
            return x >= this.left() - margin && x <= this.right() + margin && Math.abs(z) <= this.end() + margin && Math.abs(p.getY() - this.water.getY()) <= 3;
        }

        public boolean bed(int x, int z) {
            return x != 0 && x > this.left() && x < this.right() && Math.abs(z) < this.end();
        }

        public boolean lane(int x, int z) {
            return x == 0 && Math.abs(z) < this.end();
        }

        public boolean fence(int x, int z) {
            return x >= this.left() && x <= this.right() && Math.abs(z) <= this.end() && (x == this.left() || x == this.right() || Math.abs(z) == this.end());
        }

        public boolean gate(int x, int z) {
            return x == 0 && z == -this.end();
        }

        public boolean corner(int x, int z) {
            return (x == this.left() || x == this.right()) && Math.abs(z) == this.end();
        }

        /** Every cell of the ground, the fence included. */
        public List<BlockPos> cells() {
            List<BlockPos> all = new ArrayList<>();
            for (int z = -this.end(); z <= this.end(); z++) {
                for (int x = this.left(); x <= this.right(); x++) {
                    all.add(this.at(x, z));
                }
            }
            return all;
        }

        public Plot grown() {
            return new Plot(this.water, this.gate, Math.min(STAGES, this.stage + 1));
        }

        /** Whether it lies within the area, whatever the height. */
        public boolean inside(Area.Part room) {
            Area.Part frame = this.frame();
            return frame.x1() >= room.x1() && frame.x2() <= room.x2() && frame.z1() >= room.z1() && frame.z2() <= room.z2();
        }

        public Area.Part frame() {
            return Area.Part.of(this.at(this.left(), -this.end()).above(), this.at(this.right(), this.end()).above());
        }
    }

    /** Pumpkins and melons need a free place beside the stem: the stems stand at the edges of the row, the fruit between them. */
    public static boolean fruitPlace(int x) {
        return Math.abs(x) == 2 || Math.abs(x) == 3;
    }

    /**
     * What to sow in every row: one kind to a row. An empty row gets the kind there is least of, and a new kind takes over a row
     * of the most common one when there is no empty row left.
     *
     * @param rows how many cells of every kind grow in the row now
     * @param seeds what he has
     * @return the kind for each row, {@code null} for a row he has nothing for
     */
    public static <T> List<T> sow(List<Map<T, Integer>> rows, Map<T, Integer> seeds) {
        Map<T, Integer> wide = new HashMap<>();
        rows.forEach(row -> row.keySet().forEach(kind -> wide.merge(kind, 1, Integer::sum)));
        List<T> all = new ArrayList<>();
        Map<T, Integer> count = new HashMap<>();
        for (Map<T, Integer> row : rows) {
            // In a row that changes hands the rare kind is the new one.
            T own = null;
            for (T kind : row.keySet()) {
                if (own == null || wide.get(kind) < wide.get(own) || wide.get(kind).equals(wide.get(own)) && row.get(kind) < row.get(own)) {
                    own = kind;
                }
            }
            all.add(own);
            if (own != null) {
                count.merge(own, 1, Integer::sum);
            }
        }
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i) == null) {
                T best = null;
                for (T kind : seeds.keySet()) {
                    int few = best == null ? 0 : Integer.compare(count.getOrDefault(kind, 0), count.getOrDefault(best, 0));
                    if (best == null || few < 0 || few == 0 && seeds.get(kind) > seeds.get(best)) {
                        best = kind;
                    }
                }
                if (best != null) {
                    all.set(i, best);
                    count.merge(best, 1, Integer::sum);
                }
            }
        }
        for (T fresh : seeds.keySet()) {
            if (count.getOrDefault(fresh, 0) == 0) {
                int most = -1;
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i) != null && count.get(all.get(i)) > 1 && (most < 0 || count.get(all.get(i)) > count.get(all.get(most)))) {
                        most = i;
                    }
                }
                if (most >= 0) {
                    count.merge(all.get(most), -1, Integer::sum);
                    all.set(most, fresh);
                    count.put(fresh, 1);
                }
            }
        }
        return all;
    }

    /** One kind of work he has done there, and how many times in a row. */
    public record Did(String what, int times) {
    }

    private Plot plot;
    private String world = "";
    /** Where the player has let it grow, {@code null} when he was not asked about that. */
    private Area.Part room;
    public boolean paused;
    /** The last works for the window, the newest first; not saved. */
    public final ArrayDeque<Did> did = new ArrayDeque<>();
    /** The day it became bigger last. */
    public long grownDay;
    /** What keeps the work back, in Russian, with {@link #AND} between; not saved. */
    public String lacks = "";
    private final Set<String> known = new HashSet<>();
    private final List<BlockPos> refused = new ArrayList<>();
    private FarmSite search;

    public static boolean able() {
        return OpenSkills.garden() && BranchPerks.exists(OpenSkills.GARDEN, BranchPerks.HOE_STONE);
    }

    /** @return {@code null} when he has no farm in this world */
    public Plot plot(ServerLevel in) {
        return this.plot != null && this.world.equals(in.dimension().identifier().toString()) ? this.plot : null;
    }

    public boolean exists() {
        return this.plot != null;
    }

    /** His own beds: the usual garden work leaves them to him. */
    public boolean has(ServerLevel in, BlockPos p) {
        Plot now = this.plot(in);
        return now != null && (this.room == null ? now : this.last()).covers(p, 0);
    }

    /** As big as it may get here. */
    public Plot last() {
        Plot now = this.plot;
        while (now.stage() < STAGES && (this.room == null || now.grown().inside(this.room))) {
            now = now.grown();
        }
        return now;
    }

    public void begin(ServerLevel in, Plot at) {
        this.begin(in, at, null);
    }

    public void begin(ServerLevel in, Plot at, Area.Part room) {
        this.plot = at;
        this.room = room;
        this.paused = false;
        this.did.clear();
        this.world = in.dimension().identifier().toString();
        this.grownDay = Life.day(in);
        this.lacks = "";
        this.search = null;
        this.refused.remove(at.water());
    }

    public void grows(ServerLevel in) {
        this.plot = this.plot.grown();
        this.grownDay = Life.day(in);
    }

    public void gone() {
        this.plot = null;
        this.room = null;
        this.lacks = "";
    }

    public Area.Part room() {
        return this.room;
    }

    public void did(String what) {
        Did last = this.did.peekFirst();
        boolean same = last != null && last.what().equals(what);
        if (same) {
            this.did.removeFirst();
        }
        this.did.addFirst(new Did(what, same ? last.times() + 1 : 1));
        if (this.did.size() > SHOWN_WORKS) {
            this.did.removeLast();
        }
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || you == null || you.distanceTo(who) > NEAR || !Life.calm(who)) {
            return;
        }
        if (this.plot == null) {
            this.offers(who, in, you);
        } else if (this.plot(in) != null) {
            this.rejoices(who, you);
            this.asksForSeeds(who, in, you);
        }
    }

    /** Looks for a place a little at a time and asks before he touches anything. */
    private void offers(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        HomeMemory.Home home = who.home().home();
        if (!able() || home == null || who.resting() || !who.life().may(Life.day(in), "ферма", 3)) {
            this.search = null;
            return;
        }
        if (this.search == null) {
            this.search = new FarmSite(home, this.refused);
        }
        Plot found = this.search.next(in);
        if (found == null) {
            return;
        }
        boolean asked = who.life().proposes(who, you, "ферма", 3, "Можно я вот тут свою ферму сделаю? Твоё не трону.", () -> {
            this.begin(in, found);
            return "Ура! Пойду грядки размечать.";
        });
        if (asked) {
            Marks.frame(you, List.of(found.frame()), SHOWN);
            // After a «no» he asks about another place.
            this.refused.add(found.water());
            if (this.refused.size() > REFUSED) {
                this.refused.remove(0);
            }
            this.search = null;
        }
    }

    private static List<String> kinds(Container bag) {
        List<String> all = new ArrayList<>();
        for (int slot = 0; slot < bag.getContainerSize(); slot++) {
            ItemStack one = bag.getItem(slot);
            if (Farming.seed(one) && !all.contains(Recipes.id(one))) {
                all.add(Recipes.id(one));
            }
        }
        return all;
    }

    private void rejoices(BoryaEntity who, ServerPlayer you) {
        List<String> fresh = kinds(who.bag()).stream().filter(this.known::add).toList();
        if (!fresh.isEmpty()) {
            String words = String.join(", ", fresh.stream().map(Recipes::name).toList());
            who.life().day.add("новое на ферме Бори: " + words, false);
            BoryaChat.tells(you, who, "У Бори появилось новое для его фермы, такого он ещё не сажал: " + words + ". Порадуйся этому одной короткой фразой.",
                "Ого, " + words + "! Такого у меня ещё не росло!", () -> true);
        }
    }

    private void asksForSeeds(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        long day = Life.day(in);
        String fresh = kinds(you.getInventory()).stream().filter(one -> !this.known.contains(one) && who.life().may(day, "семена:" + one, 3)).findFirst().orElse("");
        if (!fresh.isEmpty() && who.life().offers(day, "семена:" + fresh, 3)) {
            String name = Recipes.name(fresh);
            BoryaChat.tells(you, who, "Боря заметил у игрока «" + name + "», а на его ферме такое не растёт. Попроси одну штуку, чтобы посадить.",
                "О, у тебя есть " + name + "! Дай одну, я на своей ферме посажу.", () -> true);
        } else if (fresh.isEmpty() && this.known.size() < 6 && who.life().offers(day, "семена", 5)) {
            BoryaChat.tells(you, who, "Боря хочет развести на своей ферме что-нибудь новое. Растёт у него: " + this.grown() + ". Попроси игрока принести другие семена, если найдёт.",
                "Найдёшь какие-нибудь новые семена — принеси мне, а? На ферму.", () -> true);
        }
    }

    private String grown() {
        return this.known.isEmpty() ? "пока ничего" : String.join(", ", this.known.stream().sorted().map(Recipes::name).toList());
    }

    public String words(ServerLevel in) {
        Plot now = this.plot(in);
        return now == null ? "" : "У Бори своя ферма за забором, ступень " + now.stage() + " из " + STAGES + ", сажал: " + this.grown() + (this.paused ? ". Работа на ней на паузе" : "") + (this.lacks.isEmpty() ? "" : ". Не хватает для неё: " + this.lacks);
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag f = new CompoundTag();
        if (this.plot != null) {
            f.putLong("water", this.plot.water().asLong());
            f.putInt("gate", this.plot.gate().get2DDataValue());
            f.putInt("stage", this.plot.stage());
            f.putString("world", this.world);
            f.putLong("grownDay", this.grownDay);
            f.putBoolean("paused", this.paused);
            if (this.room != null) {
                f.putIntArray("room", new Area(List.of(this.room)).save());
            }
        }
        f.putString("known", String.join(" ", this.known));
        f.putLongArray("refused", this.refused.stream().mapToLong(BlockPos::asLong).toArray());
        t.put("farm", f);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag f = t.getCompoundOrEmpty("farm");
        this.plot = f.contains("water")
            ? new Plot(BlockPos.of(f.getLongOr("water", 0L)), Direction.from2DDataValue(f.getIntOr("gate", 0)), Math.clamp(f.getIntOr("stage", 1), 1, STAGES)) : null;
        this.world = f.getStringOr("world", "");
        this.paused = f.getBooleanOr("paused", false);
        this.room = Area.load(f.getIntArray("room").orElse(new int[0])).stream().findFirst().orElse(null);
        this.grownDay = f.getLongOr("grownDay", 0L);
        this.known.clear();
        for (String one : f.getStringOr("known", "").split(" ")) {
            if (!one.isEmpty()) {
                this.known.add(one);
            }
        }
        this.refused.clear();
        for (long one : f.getLongArray("refused").orElse(new long[0])) {
            this.refused.add(BlockPos.of(one));
        }
    }
}
