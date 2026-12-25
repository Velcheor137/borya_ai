package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QuestTest {
    private static final Map<String, Integer> IRON = Map.of("iron_pickaxe", 1, "iron_sword", 1, "iron_helmet", 1, "iron_chestplate", 1, "iron_leggings", 1, "iron_boots", 1);

    private static Map<String, Integer> with(Map<String, Integer> base, Object... more) {
        Map<String, Integer> all = new HashMap<>(base);
        for (int i = 0; i < more.length; i += 2) {
            all.put((String)more[i], (Integer)more[i + 1]);
        }
        return all;
    }

    @Test
    void theIronIsCountedForEverythingThatIsMissing() {
        Quest.Next bare = Quest.next(Set.of(), Map.of());
        assertEquals(Quest.Goal.IRON, bare.goal());
        assertEquals(List.of("каменная кирка", "железо — 29"), bare.lacks());
        Quest.Next some = Quest.next(Set.of(), Map.of("stone_pickaxe", 1, "iron_pickaxe", 1, "iron_ingot", 4, "raw_iron", 2, "iron_block", 1));
        assertEquals(List.of("железо — 11"), some.lacks());
        Quest.Next enough = Quest.next(Set.of(), Map.of("stone_pickaxe", 1, "iron_block", 4));
        assertTrue(enough.lacks().isEmpty());
        assertEquals(6, enough.makes().size());
        assertEquals(Quest.Goal.IRON, Quest.next(Set.of(), with(IRON, "iron_boots", 0)).goal());
    }

    @Test
    void thePortalNeedsObsidianAndFire() {
        assertEquals(List.of("алмазы — 2"), Quest.next(Set.of(), with(IRON, "diamond", 1)).lacks());
        assertEquals(List.of("алмазная кирка"), Quest.next(Set.of(), with(IRON, "diamond", 3)).makes());
        Quest.Next portal = Quest.next(Set.of(), with(IRON, "diamond_pickaxe", 1, "obsidian", 6));
        assertEquals(Quest.Goal.NETHER, portal.goal());
        assertEquals(List.of("обсидиан — 4", "огниво"), portal.lacks());
        Quest.Next ready = Quest.next(Set.of(), with(IRON, "diamond_pickaxe", 1, "obsidian", 14, "flint", 1, "iron_ingot", 1, "golden_boots", 1, Quest.FOOD, 20));
        assertTrue(ready.lacks().isEmpty() && ready.better().isEmpty());
        assertEquals(List.of("огниво"), ready.makes());
    }

    @Test
    void twelveEyesAreCountedThroughRodsAndPowder() {
        Set<String> nether = Set.of("story/enter_the_nether");
        assertEquals("стержни ифритов — 6", Quest.next(nether, Map.of()).lacks().getFirst());
        assertEquals("стержни ифритов — 3", Quest.next(nether, Map.of("blaze_rod", 2, "blaze_powder", 1, "ender_eye", 2)).lacks().getFirst());
        Quest.Next pearls = Quest.next(nether, Map.of("blaze_rod", 5, "ender_eye", 2, "ender_pearl", 3));
        assertEquals(Quest.Goal.PEARLS, pearls.goal());
        assertEquals(List.of("жемчуг Края — 7"), pearls.lacks());
        Quest.Next eyes = Quest.next(nether, Map.of("blaze_rod", 5, "ender_eye", 2, "ender_pearl", 10));
        assertEquals(Quest.Goal.STRONGHOLD, eyes.goal());
        assertEquals(List.of("очи Края — 10"), eyes.makes());
    }

    @Test
    void theWayDoesNotTurnBackWhenThingsAreLostOrSpent() {
        assertEquals(Quest.Goal.RODS, Quest.next(Set.of("story/enter_the_nether"), Map.of()).goal());
        assertEquals(Quest.Goal.DIAMONDS, Quest.next(Set.of("story/mine_diamond"), Map.of()).goal());
        assertEquals(Quest.Goal.DRAGON, Quest.next(Set.of("story/follow_ender_eye"), Map.of()).goal());
        assertEquals(Quest.Goal.DRAGON, Quest.next(Set.of("story/enter_the_end", "nether/summon_wither"), Map.of()).goal());
        assertEquals(Quest.Goal.ELYTRA, Quest.next(Set.of("story/enter_the_end", "end/kill_dragon"), Map.of()).goal());
        assertEquals(Quest.Goal.WITHER, Quest.next(Set.of("story/enter_the_end", "end/kill_dragon", "end/elytra"), Map.of()).goal());
        assertEquals(Quest.Goal.DONE, Quest.next(Set.of("story/enter_the_end", "end/kill_dragon", "end/elytra", "nether/summon_wither"), Map.of()).goal());
    }

    @Test
    void heNamesWhatIsMissingAndPromisesNothingHeCannotDo() {
        String words = Quest.says(Quest.next(Set.of(), with(IRON, "diamond_pickaxe", 1, "obsidian", 6)), true, false);
        assertTrue(words.contains("портал в Ад") && words.contains("обсидиан — 4") && words.contains("Позовёшь в Ад") && words.contains("отсюда не вижу"), words);
        assertTrue(Quest.says(Quest.next(Set.of(), Map.of()), false, true).contains("навык шахты"));
        assertFalse(Quest.says(Quest.next(Set.of(), Map.of()), true, true).contains("отсюда не вижу"));
    }
}
