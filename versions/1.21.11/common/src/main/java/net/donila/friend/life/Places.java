package net.donila.friend.life;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.donila.friend.chat.ChatText;
import net.donila.friend.errand.Things;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Places with names: «это склад», and what Borya has found himself. */
public final class Places implements Part {
    static final int MOST = 40;
    static final int LONGEST = 32;
    private static final int TOLD = 8;
    private final List<Place> all = new ArrayList<>();

    /** @param by the player who has named it, empty when he has found it himself */
    public record Place(String name, String kind, String world, BlockPos at, long day, String by) {
    }

    /** @return {@code false} when the memory is full of places named by the player */
    public boolean remember(Place place) {
        this.all.removeIf(one -> one.world().equals(place.world()) && one.name().equalsIgnoreCase(place.name()));
        if (this.all.size() >= MOST) {
            Place old = this.all.stream().filter(one -> one.by().isEmpty()).min(Comparator.comparingLong(Place::day)).orElse(null);
            if (old == null) {
                return false;
            }
            this.all.remove(old);
        }
        return this.all.add(place);
    }

    /** The nearest one with such a name; endings do not matter: «на склад» is «склад». */
    public Place find(String words, String world, BlockPos near) {
        String clean = words == null ? "" : words.toLowerCase(Locale.ROOT).strip().replaceFirst("^(на|в|во|к|ко|у|до|за)\\s+", "");
        if (clean.isEmpty()) {
            return null;
        }
        Comparator<Place> close = Comparator.comparingDouble(one -> one.at().distSqr(near));
        return this.all.stream().filter(one -> one.world().equals(world) && one.name().equalsIgnoreCase(clean)).min(close)
            .or(() -> this.all.stream().filter(one -> one.world().equals(world) && Things.named(clean, one.name() + " " + one.kind())).min(close)).orElse(null);
    }

    public boolean forget(Place place) {
        return this.all.remove(place);
    }

    public boolean near(String kind, String world, BlockPos at, double far) {
        return this.all.stream().anyMatch(one -> one.kind().equals(kind) && one.world().equals(world) && one.at().closerThan(at, far));
    }

    public List<Place> all() {
        return List.copyOf(this.all);
    }

    /** The nearest ones, seen from the player. */
    public String words(String world, BlockPos from) {
        return String.join("; ", this.all.stream().filter(one -> one.world().equals(world)).sorted(Comparator.comparingDouble(one -> one.at().distSqr(from))).limit(TOLD)
            .map(one -> one.name() + " — " + ChatText.way(one.at().getX() - from.getX(), one.at().getY() - from.getY(), one.at().getZ() - from.getZ())).toList());
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (Place one : this.all) {
            CompoundTag p = new CompoundTag();
            p.putString("name", one.name());
            p.putString("kind", one.kind());
            p.putString("world", one.world());
            p.putLong("at", one.at().asLong());
            p.putLong("day", one.day());
            p.putString("by", one.by());
            list.add(p);
        }
        t.put("places", list);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.all.clear();
        t.getListOrEmpty("places").compoundStream().limit(MOST).forEach(p -> this.all.add(new Place(p.getStringOr("name", ""), p.getStringOr("kind", ""),
            p.getStringOr("world", ""), BlockPos.of(p.getLongOr("at", 0L)), p.getLongOr("day", 0L), p.getStringOr("by", ""))));
    }
}
