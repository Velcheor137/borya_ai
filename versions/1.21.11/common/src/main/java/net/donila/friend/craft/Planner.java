package net.donila.friend.craft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds out how to make a thing from what there is: the steps from raw materials to the thing itself, what to take
 * and what is missing. Knows nothing about Minecraft, items are ids such as {@code iron_ingot}.
 */
public final class Planner {
    static final int DEEP = 8;
    private static final int TRIALS = 3000;
    private static final int CHOICES = 4;
    /** One coal burns for eight things. */
    public static final int COAL = 1600;
    /** Among what is missing: a log of any tree will do. */
    public static final String ANY_LOG = "#logs";

    public enum Station {
        HAND("в лапах"),
        TABLE("на верстаке"),
        FURNACE("в печке"),
        STONECUTTER("на камнерезе"),
        SMITHING("на кузнечном столе"),
        /** Three bottles at once for one ingredient. */
        BREWING("в зельеварке"),
        /** Bottles are filled where there is water. */
        WATER("у воды");

        public final String word;

        Station(String word) {
            this.word = word;
        }
    }

    /** Any of these items will do, {@code count} of them for one go. */
    public record Need(List<String> any, int count) {
    }

    /** @param leaves what stays after the work, like the bucket from the milk */
    public record Way(String makes, int count, Station station, List<Need> needs, int ticks, Map<String, Integer> leaves) {
        public Way(String makes, int count, Station station, List<Need> needs) {
            this(makes, count, station, needs, station == Station.FURNACE ? 200 : 0, Map.of());
        }
    }

    /** @param uses the items chosen for all the goes together */
    public record Step(Way way, int times, Map<String, Integer> uses) {
        public int makes() {
            // A stand may be not full: what is not an ingredient is a bottle.
            return this.way.station() == Station.BREWING ? this.uses.values().stream().mapToInt(Integer::intValue).sum() - this.times : this.times * this.way.count();
        }
    }

    /**
     * @param take what is spent of the stock, fuel included
     * @param fuel how much of it is fuel
     * @param missing what there is no way to get from the stock
     */
    public record Plan(List<Step> steps, Map<String, Integer> take, Map<String, Integer> fuel, Map<String, Integer> missing, boolean known) {
        public boolean ready() {
            return this.known && this.missing.isEmpty();
        }

        public int spends(String item) {
            return this.take.getOrDefault(item, 0);
        }
    }

    private final Map<String, List<Way>> ways;
    /** How long one piece burns, in ticks. */
    private final Map<String, Integer> burns;
    /** Items that come first when any will do, like the favourite wood. */
    private final String favourite;
    /** Nothing needs a stonecutter, so nobody makes one: it is used when it is there. */
    private final boolean cutter;
    private int trials;

    public Planner(Map<String, List<Way>> ways, Map<String, Integer> burns, String favourite) {
        this(ways, burns, favourite, false);
    }

    public Planner(Map<String, List<Way>> ways, Map<String, Integer> burns, String favourite, boolean cutter) {
        this.cutter = cutter;
        this.ways = ways;
        this.burns = burns;
        this.favourite = favourite == null ? "" : favourite;
    }

    private static final class State {
        final Map<String, Integer> left;
        final Map<String, Integer> missing;
        final List<Step> steps;

        State(Map<String, Integer> left, Map<String, Integer> missing, List<Step> steps) {
            this.left = left;
            this.missing = missing;
            this.steps = steps;
        }

        State copy() {
            return new State(new HashMap<>(this.left), new LinkedHashMap<>(this.missing), new ArrayList<>(this.steps));
        }

        int lacks() {
            return this.missing.values().stream().mapToInt(Integer::intValue).sum();
        }

        int take(String item, int most) {
            int n = Math.min(most, this.left.getOrDefault(item, 0));
            if (n > 0) {
                this.left.merge(item, -n, Integer::sum);
            }
            return n;
        }
    }

    /** The thing itself is not taken from the stock: the player wants a new one. */
    public Plan plan(String goal, int count, Map<String, Integer> stock) {
        this.trials = 0;
        if (this.ways.getOrDefault(goal, List.of()).isEmpty()) {
            return new Plan(List.of(), Map.of(), Map.of(), Map.of(), false);
        }
        Map<String, Integer> without = new HashMap<>(stock);
        without.remove(goal);
        State end = this.make(new State(without, new LinkedHashMap<>(), new ArrayList<>()), goal, count, 0, new HashSet<>());

        Map<String, Integer> fuel = new LinkedHashMap<>();
        int ticks = end.steps.stream().filter(s -> s.way().station() == Station.FURNACE).mapToInt(s -> s.way().ticks() * s.times()).sum();
        if (ticks > 0) {
            ticks = this.heat(end, ticks, fuel);
            if (ticks > 0) {
                end.missing.merge("coal", (ticks + COAL - 1) / COAL, Integer::sum);
            }
        }

        // Spent of the stock is what the steps use and the steps before them have not made.
        Map<String, Integer> take = new LinkedHashMap<>();
        Map<String, Integer> made = new HashMap<>();
        for (Step step : end.steps) {
            step.uses().forEach((item, n) -> {
                int own = Math.min(n, made.getOrDefault(item, 0));
                made.merge(item, -own, Integer::sum);
                if (n > own) {
                    take.merge(item, n - own, Integer::sum);
                }
            });
            made.merge(step.way().makes(), step.makes(), Integer::sum);
            step.way().leaves().forEach((item, n) -> made.merge(item, n * step.times(), Integer::sum));
        }
        fuel.forEach((item, n) -> {
            int own = Math.min(n, made.getOrDefault(item, 0));
            if (n > own) {
                take.merge(item, n - own, Integer::sum);
            }
        });
        end.missing.forEach((item, n) -> take.computeIfPresent(item, (key, all) -> all > n ? all - n : null));
        return new Plan(List.copyOf(end.steps), take, fuel, end.missing, true);
    }

    /** The same for the player: with «any log» in place of «oak log» when another tree would do as well. */
    public Map<String, Integer> lacks(Plan plan, String goal, int count, Map<String, Integer> stock) {
        List<String> logs = this.ways.keySet().stream().filter(id -> id.endsWith("_planks")).sorted().map(id -> this.ways.get(id).get(0).needs().get(0).any().get(0)).toList();
        Map<String, Integer> all = new LinkedHashMap<>();
        plan.missing().forEach((item, n) -> {
            String other = logs.contains(item) ? logs.stream().filter(log -> !log.equals(item)).findFirst().orElse("") : "";
            Map<String, Integer> with = new HashMap<>(stock);
            with.merge(other, n, Integer::sum);
            boolean any = !other.isEmpty() && !this.plan(goal, count, with).missing().containsKey(item);
            all.merge(any ? ANY_LOG : item, n, Integer::sum);
        });
        return all;
    }

    /** @return the ticks there is no fuel for; coal goes first, then what is worth the least */
    private int heat(State state, int ticks, Map<String, Integer> fuel) {
        List<String> all = new ArrayList<>(this.burns.keySet().stream().filter(item -> state.left.getOrDefault(item, 0) > 0).toList());
        all.sort(Comparator.comparing((String item) -> !item.equals("coal")).thenComparing(item -> !item.equals("charcoal"))
            .thenComparing(item -> this.burns.get(item)).thenComparing(Comparator.naturalOrder()));
        int left = ticks;
        for (String item : all) {
            if (left <= 0) {
                break;
            }
            int n = state.take(item, (left + this.burns.get(item) - 1) / this.burns.get(item));
            fuel.merge(item, n, Integer::sum);
            left -= n * this.burns.get(item);
        }
        return Math.max(0, left);
    }

    private State make(State state, String item, int count, int depth, Set<String> path) {
        int need = count - (depth == 0 ? 0 : state.take(item, count));
        if (need <= 0) {
            return state;
        }
        State best = null;
        if (depth < DEEP && !path.contains(item) && ++this.trials < TRIALS) {
            path.add(item);
            for (Way way : this.ways.getOrDefault(item, List.of())) {
                if (best != null && best.lacks() == state.lacks() || this.unpacks(way, state) || way.station() == Station.STONECUTTER && !this.cutter) {
                    continue;
                }
                State one = this.go(state.copy(), way, (need + way.count() - 1) / way.count(), need, depth, path);
                if (best == null || one.lacks() < best.lacks() || one.lacks() == best.lacks() && one.steps.size() < best.steps.size()) {
                    best = one;
                }
            }
            path.remove(item);
        }
        if (best == null) {
            state.missing.merge(item, need, Integer::sum);
            return state;
        }
        return best;
    }

    /** Blocks and nuggets of iron are only another form of the ingot: they count when they are there, but nobody is sent for them. */
    private boolean unpacks(Way way, State state) {
        if (way.needs().size() != 1) {
            return false;
        }
        for (String from : way.needs().get(0).any()) {
            if (state.left.getOrDefault(from, 0) > 0) {
                return false;
            }
        }
        for (String from : way.needs().get(0).any()) {
            List<Way> own = this.ways.getOrDefault(from, List.of());
            if (own.isEmpty() || !own.stream().allMatch(w -> w.needs().size() == 1 && w.needs().get(0).any().contains(way.makes()))) {
                return false;
            }
        }
        return true;
    }

    private State go(State state, Way way, int times, int need, int depth, Set<String> path) {
        State now = state;
        Map<String, Integer> uses = new LinkedHashMap<>();
        boolean brews = way.station() == Station.BREWING;
        for (Need one : way.needs()) {
            int left = brews && one == way.needs().get(0) ? need : one.count() * times;
            for (String item : this.order(one.any(), now)) {
                int n = now.take(item, left);
                if (n > 0) {
                    uses.merge(item, n, Integer::sum);
                    left -= n;
                }
                if (left == 0) {
                    break;
                }
            }
            while (left > 0) {
                State best = null;
                String chosen = "";
                for (String item : this.order(one.any(), now).stream().limit(CHOICES).toList()) {
                    State tried = this.make(now.copy(), item, left, depth + 1, path);
                    if (best == null || tried.lacks() < best.lacks()) {
                        best = tried;
                        chosen = item;
                    }
                    if (best.lacks() == now.lacks()) {
                        break;
                    }
                }
                int part = left;
                if (best.lacks() > now.lacks() && one.any().size() > 1) {
                    // One kind is not enough: a log of birch and a log of spruce make a chest together.
                    for (String item : this.order(one.any(), now)) {
                        int some = this.atHand(item, now);
                        if (some > 0 && some < left) {
                            State tried = this.make(now.copy(), item, some, depth + 1, path);
                            if (tried.lacks() == now.lacks()) {
                                best = tried;
                                chosen = item;
                                part = some;
                                break;
                            }
                        }
                    }
                }
                now = best;
                uses.merge(chosen, part, Integer::sum);
                left -= part;
            }
        }
        now.steps.add(new Step(way, times, uses));
        int more = brews ? 0 : way.count() * times - need;
        if (more > 0) {
            now.left.merge(way.makes(), more, Integer::sum);
        }
        for (Map.Entry<String, Integer> one : way.leaves().entrySet()) {
            now.left.merge(one.getKey(), one.getValue() * times, Integer::sum);
        }
        return now;
    }

    /** How many of it can be made in one go of what is there. */
    private int atHand(String item, State state) {
        return this.ways.getOrDefault(item, List.of()).stream().filter(way -> way.station() == Station.HAND || way.station() == Station.TABLE)
            .mapToInt(way -> way.count() * way.needs().stream().mapToInt(need -> need.any().stream().mapToInt(from -> state.left.getOrDefault(from, 0)).sum() / need.count()).min().orElse(0))
            .max().orElse(0);
    }

    /** What is at hand, then what can be made of it in one go, then the favourite. */
    private List<String> order(List<String> any, State state) {
        if (any.size() < 2) {
            return any;
        }
        Map<String, Integer> rank = new HashMap<>();
        for (String item : any) {
            boolean near = this.ways.getOrDefault(item, List.of()).stream().anyMatch(way ->
                way.needs().stream().allMatch(need -> need.any().stream().anyMatch(from -> state.left.getOrDefault(from, 0) > 0)));
            rank.put(item, state.left.getOrDefault(item, 0) > 0 ? 0 : near ? 1 : !this.favourite.isEmpty() && item.startsWith(this.favourite) ? 2 : 3);
        }
        return any.stream().sorted(Comparator.comparing((String item) -> rank.get(item)).thenComparing(item -> -state.left.getOrDefault(item, 0))).toList();
    }
}
