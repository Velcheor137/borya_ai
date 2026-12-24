package net.donila.friend.life;

import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** When nobody needs him, he goes fishing: once or twice a day, to the water he remembers. */
public final class Angler implements Part {
    private static final long MORNING = 500L;
    private static final long EVENING = 10000L;
    private static final int FIRST = 2400;
    private static final int GAP = 8000;
    private static final double FAR = 96.0;
    private BlockPos water;
    private String world = "";
    private long next = -1L;

    /** Free, in the daytime, dry, and not walking with the player. */
    public boolean wants(BoryaEntity who, ServerLevel in) {
        long time = in.getDayTime() % 24000L;
        if (this.next < 0L || this.next > in.getGameTime() + 2L * GAP) {
            this.next = in.getGameTime() + FIRST + who.getRandom().nextInt(FIRST);
        }
        return in.getGameTime() >= this.next && time >= MORNING && time <= EVENING && !in.isRaining() && !who.switched(Wheel.FOLLOWS) && !who.waits() && Life.calm(who);
    }

    /** He has been there, or there is no way or no rod today: not again for a while. */
    public void rests(BoryaEntity who, ServerLevel in) {
        this.next = in.getGameTime() + GAP + who.getRandom().nextInt(GAP / 2);
    }

    public void soon(ServerLevel in) {
        this.next = in.getGameTime();
    }

    public void knows(ServerLevel in, BlockPos at) {
        this.water = at.immutable();
        this.world = in.dimension().identifier().toString();
    }

    /** @return the water he fished in last, or {@code null} when it is too far from here */
    public BlockPos water(ServerLevel in, BlockPos from) {
        return this.water != null && this.world.equals(in.dimension().identifier().toString()) && this.water.closerThan(from, FAR) ? this.water : null;
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag a = new CompoundTag();
        if (this.water != null) {
            a.putLong("water", this.water.asLong());
            a.putString("world", this.world);
        }
        a.putLong("next", this.next);
        t.put("angler", a);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag a = t.getCompoundOrEmpty("angler");
        this.water = a.contains("water") ? BlockPos.of(a.getLongOr("water", 0L)) : null;
        this.world = a.getStringOr("world", "");
        this.next = a.getLongOr("next", -1L);
    }
}
