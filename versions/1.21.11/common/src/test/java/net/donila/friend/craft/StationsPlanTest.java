package net.donila.friend.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.donila.friend.craft.Planner.Need;
import net.donila.friend.craft.Planner.Plan;
import net.donila.friend.craft.Planner.Station;
import net.donila.friend.craft.Planner.Way;
import org.junit.jupiter.api.Test;

/** Bottles go by three into the stand, and the stonecutter is used only where there is one. */
class StationsPlanTest {
    private static final Map<String, List<Way>> WAYS = Map.of(
        "potion:water", List.of(new Way("potion:water", 1, Station.WATER, List.of(need("glass_bottle", 1)))),
        "potion:awkward", List.of(brew("potion:awkward", "potion:water", "nether_wart")),
        "potion:swiftness", List.of(brew("potion:swiftness", "potion:awkward", "sugar")),
        "stone_stairs", List.of(new Way("stone_stairs", 1, Station.STONECUTTER, List.of(need("stone", 1))), new Way("stone_stairs", 4, Station.TABLE, List.of(need("stone", 6))))
    );

    private static Need need(String what, int count) {
        return new Need(List.of(what), count);
    }

    private static Way brew(String makes, String from, String into) {
        return new Way(makes, 3, Station.BREWING, List.of(need(from, 3), need(into, 1)));
    }

    private static Plan plan(String what, int count, Map<String, Integer> stock, boolean cutter) {
        return new Planner(WAYS, Map.of(), "", cutter).plan(what, count, stock);
    }

    @Test
    void oneBottleIsEnoughForOnePotion() {
        Plan plan = plan("potion:swiftness", 1, Map.of("glass_bottle", 1, "nether_wart", 1, "sugar", 1), false);
        assertTrue(plan.ready(), plan.toString());
        assertEquals(List.of("potion:water", "potion:awkward", "potion:swiftness"), plan.steps().stream().map(step -> step.way().makes()).toList());
        assertEquals(1, plan.steps().get(2).makes());
    }

    @Test
    void threeBottlesTakeOneIngredientAndFourTakeTwo() {
        Plan three = plan("potion:swiftness", 3, Map.of("potion:awkward", 3, "sugar", 5), false);
        assertEquals(Map.of("potion:awkward", 3, "sugar", 1), three.take());
        Plan four = plan("potion:swiftness", 4, Map.of("potion:awkward", 4, "sugar", 5), false);
        assertEquals(Map.of("potion:awkward", 4, "sugar", 2), four.take());
        assertEquals(4, four.steps().get(0).makes());
    }

    @Test
    void saysWhatIsMissingForThePotion() {
        Plan plan = plan("potion:swiftness", 2, Map.of("glass_bottle", 2, "sugar", 1), false);
        assertFalse(plan.ready());
        assertEquals(Map.of("nether_wart", 1), plan.missing());
    }

    @Test
    void theStonecutterIsUsedOnlyWhenItIsThere() {
        assertEquals(Station.STONECUTTER, plan("stone_stairs", 4, Map.of("stone", 6), true).steps().get(0).way().station());
        assertEquals(Station.TABLE, plan("stone_stairs", 4, Map.of("stone", 6), false).steps().get(0).way().station());
        assertFalse(plan("stone_stairs", 4, Map.of("stone", 4), false).ready());
    }
}
