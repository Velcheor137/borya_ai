package net.donila.friend.tape;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.donila.friend.platform.Mc;
import net.donila.friend.move.Moves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A big work of Borya: to clear what the player has measured off. It is kept in the world and goes on between other works. */
public final class Clearing {
    public final UUID whose;
    public final String dimension;
    public final Area area;
    /** Blocks there were at the beginning. */
    public int total;
    public int dug;
    /** Blocks he leaves alone: with things inside, or beside water and lava. */
    public int kept;
    /** The time he has spent on it, in ticks. */
    public int spent;
    public boolean paused;
    /** A part of another request: nothing is said about it, and what has been dug out stays in the bag. */
    public boolean quiet;
    /** The block the area is filled with; without it he digs. */
    public Item fill;
    /** The filling is given up, only the temporary stairs are left to take away. */
    public boolean tidy;
    /** Temporary stairs beside the area, {@code null} while they are not planned, and those of them that stand. */
    public Set<BlockPos> tower;
    public Set<BlockPos> steps = Set.of();
    public final Set<BlockPos> laid = new HashSet<>();
    /** What stood there before, for «верни как было»; empty when there is too much of it. */
    public final Map<BlockPos, BlockState> was = new LinkedHashMap<>();
    /** Blocks he could not get to. */
    public final Set<BlockPos> left = new HashSet<>();
    /** Why he does not dig now, in Russian for the translation; not saved. */
    public String waits = "";
    private Area.Plan plan;

    public Clearing(UUID whose, String dimension, Area area) {
        this.whose = whose;
        this.dimension = dimension;
        this.area = area;
    }

    public void was(BlockPos at, BlockState state) {
        if (this.area.cells() <= Blueprint.MOST) {
            this.was.putIfAbsent(at.immutable(), state);
        }
    }

    public Area.Plan plan() {
        return this.plan;
    }

    public void plan(Area.Plan plan) {
        this.plan = plan;
    }

    /** Whole blocks without anything inside; sand and gravel would run away. */
    public static boolean fits(ItemStack stack) {
        return Moves.canLayWith(stack) && !(((BlockItem)stack.getItem()).getBlock() instanceof EntityBlock);
    }

    private static long[] pack(Set<BlockPos> cells) {
        return cells.stream().mapToLong(BlockPos::asLong).toArray();
    }

    private static Set<BlockPos> unpack(CompoundTag t, String key) {
        Set<BlockPos> cells = new HashSet<>();
        for (long one : t.getLongArray(key).orElse(new long[0])) {
            cells.add(BlockPos.of(one));
        }
        return cells;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        Mc.putUUID(t, "who", this.whose);
        t.putString("dimension", this.dimension);
        t.putIntArray("parts", this.area.save());
        t.putInt("total", this.total);
        t.putInt("dug", this.dug);
        t.putInt("kept", this.kept);
        t.putInt("spent", this.spent);
        t.putBoolean("paused", this.paused);
        t.putBoolean("quiet", this.quiet);
        t.putLongArray("left", pack(this.left));
        t.put("was", Blueprint.pack(this.was));
        if (this.fill != null) {
            t.putString("fill", BuiltInRegistries.ITEM.getKey(this.fill).toString());
            t.putBoolean("tidy", this.tidy);
            t.putLongArray("laid", pack(this.laid));
            if (this.tower != null) {
                t.putLongArray("tower", pack(this.tower));
                t.putLongArray("inside", pack(this.steps));
            }
        }
        if (this.plan != null) {
            // The stairs are half dug: another plan would leave him without a way out.
            t.putLongArray("steps", pack(this.plan.steps()));
        }
        return t;
    }

    /** @return {@code null} when there is nothing sensible in the record */
    public static Clearing load(CompoundTag t) {
        List<Area.Part> parts = Area.load(t.getIntArray("parts").orElse(new int[0]));
        if (!Area.wrong(parts).isEmpty() || !Mc.hasUUID(t, "who")) {
            return null;
        }
        Clearing c = new Clearing(Mc.getUUID(t, "who"), t.getStringOr("dimension", ""), new Area(parts));
        c.total = t.getIntOr("total", 0);
        c.dug = t.getIntOr("dug", 0);
        c.kept = t.getIntOr("kept", 0);
        c.spent = t.getIntOr("spent", 0);
        c.paused = t.getBooleanOr("paused", false);
        c.quiet = t.getBooleanOr("quiet", false);
        c.left.addAll(unpack(t, "left"));
        c.was.putAll(Blueprint.unpack(t.getListOrEmpty("was")));
        if (t.contains("fill")) {
            Identifier id = Identifier.tryParse(t.getStringOr("fill", ""));
            c.fill = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
            if (!fits(new ItemStack(c.fill))) {
                // The block has gone together with its mod: digging instead would be a nasty surprise.
                return null;
            }
            c.tidy = t.getBooleanOr("tidy", false);
            c.laid.addAll(unpack(t, "laid"));
            if (t.contains("tower")) {
                c.tower = unpack(t, "tower");
                c.steps = unpack(t, "inside");
            }
        }
        if (t.contains("steps")) {
            c.plan = c.area.plan(unpack(t, "steps"));
        }
        return c;
    }
}
