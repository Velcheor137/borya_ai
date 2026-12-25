package net.donila.friend.craft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.donila.friend.platform.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** «Сделай мне железный нагрудник»: what to make, how far it is and what of his is standing around. Kept in the world. */
public final class CraftOrder {
    public static final int WAITS = 12000;
    public static final int MOST = 256;
    /** Too dear to be spent without «да». */
    public static final Set<String> PRECIOUS = Set.of(
        "diamond", "diamond_block", "emerald", "emerald_block", "netherite_scrap", "netherite_ingot", "netherite_block", "netherite_upgrade_smithing_template", "ancient_debris", "nether_star",
        "heart_of_the_sea", "echo_shard", "totem_of_undying", "elytra", "dragon_egg", "beacon", "golden_apple", "enchanted_golden_apple"
    );

    public enum To {
        GIVE,
        KEEP,
        CHEST,
        /** For a thing he puts up for himself. */
        OWN,
        /** Blocks for the area he is working on: nothing to tell about. */
        WORK
    }

    public final UUID whose;
    public String what;
    /** The player has not said of which wood or colour: any of these will do. */
    public final List<String> kinds = new ArrayList<>();
    public final int number;
    public final To to;
    public int made;
    /** The player has agreed to spend diamonds and the like. */
    public boolean precious;
    /** Until this time he waits for what is missing; zero when nothing is. */
    public long waitTo;
    /** The table and the furnace he has put up himself and will take away. */
    public BlockPos table;
    public BlockPos oven;
    /** And whatever else: the smithing table, the brewing stand. */
    public final Set<BlockPos> stands = new HashSet<>();
    /** Where something of his is being smelted now. */
    public BlockPos furnace;
    public String hot = "";
    public int hotCount;
    public long hotTo;
    public boolean cancelled;
    /** What the last plan spends: not for bridges. Not saved. */
    public Set<String> reserved = new HashSet<>();
    /** What he has made for this order: a bow for the dispenser is a material, not his weapon. */
    public final Set<String> tools = new HashSet<>();

    public CraftOrder(UUID whose, String what, int number, To to) {
        this.whose = whose;
        this.what = what;
        this.number = Math.clamp(number, 1, MOST);
        this.to = to;
    }

    public boolean waits() {
        return this.waitTo > 0L;
    }

    /** The same words, but a door of any wood needs a log of any tree. */
    public String lacks(Map<String, Integer> missing) {
        Map<String, Integer> all = new LinkedHashMap<>();
        missing.forEach((item, n) -> all.merge(!this.kinds.isEmpty() && (item.endsWith("_log") || item.endsWith("_stem")) ? Planner.ANY_LOG : item, n, Integer::sum));
        return words(all);
    }

    /** «железный слиток ×3, палка»: in the language of the game. */
    public static String words(Map<String, Integer> things) {
        return things.entrySet().stream().map(e -> Recipes.name(e.getKey()) + (e.getValue() > 1 ? " ×" + e.getValue() : "")).collect(Collectors.joining(", "));
    }

    /** How it is made, step after step, for the player and for the model. */
    public static String words(Planner.Plan plan) {
        List<String> steps = new ArrayList<>();
        for (Planner.Step step : plan.steps()) {
            steps.add(words(step.uses()) + " → " + Recipes.name(step.way().makes()) + (step.makes() > 1 ? " ×" + step.makes() : "") + " " + step.way().station().word);
        }
        return String.join("; ", steps);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        Mc.putUUID(t, "who", this.whose);
        t.putString("what", this.what);
        t.putString("kinds", String.join(" ", this.kinds));
        t.putInt("number", this.number);
        t.putString("to", this.to.name());
        t.putInt("made", this.made);
        t.putBoolean("precious", this.precious);
        t.putLong("waitTo", this.waitTo);
        t.putBoolean("cancelled", this.cancelled);
        put(t, "table", this.table);
        put(t, "oven", this.oven);
        put(t, "furnace", this.furnace);
        t.putLongArray("stands", this.stands.stream().mapToLong(BlockPos::asLong).toArray());
        t.putString("hot", this.hot);
        t.putInt("hotCount", this.hotCount);
        t.putLong("hotTo", this.hotTo);
        t.putString("tools", String.join(" ", this.tools));
        return t;
    }

    /** @return {@code null} when there is nothing sensible in the record */
    public static CraftOrder load(CompoundTag t) {
        String what = t.getStringOr("what", "");
        To to;
        try {
            to = To.valueOf(t.getStringOr("to", ""));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
        if (what.isEmpty() || !Mc.hasUUID(t, "who")) {
            return null;
        }
        CraftOrder o = new CraftOrder(Mc.getUUID(t, "who"), what, t.getIntOr("number", 1), to);
        Arrays.stream(t.getStringOr("kinds", "").split(" ")).filter(kind -> !kind.isEmpty()).forEach(o.kinds::add);
        o.made = t.getIntOr("made", 0);
        o.precious = t.getBooleanOr("precious", false);
        o.waitTo = t.getLongOr("waitTo", 0L);
        o.cancelled = t.getBooleanOr("cancelled", false);
        o.table = get(t, "table");
        o.oven = get(t, "oven");
        o.furnace = get(t, "furnace");
        Arrays.stream(t.getLongArray("stands").orElse(new long[0])).mapToObj(BlockPos::of).forEach(o.stands::add);
        o.hot = t.getStringOr("hot", "");
        o.hotCount = t.getIntOr("hotCount", 0);
        o.hotTo = t.getLongOr("hotTo", 0L);
        o.tools.addAll(List.of(t.getStringOr("tools", "").split(" ")));
        return o;
    }

    private static void put(CompoundTag t, String key, BlockPos p) {
        if (p != null) {
            t.putLong(key, p.asLong());
        }
    }

    private static BlockPos get(CompoundTag t, String key) {
        return t.contains(key) ? BlockPos.of(t.getLongOr(key, 0L)) : null;
    }
}
