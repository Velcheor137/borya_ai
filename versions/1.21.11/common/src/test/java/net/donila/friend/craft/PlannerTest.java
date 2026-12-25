package net.donila.friend.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.donila.friend.craft.Planner.Need;
import net.donila.friend.craft.Planner.Plan;
import net.donila.friend.craft.Planner.Station;
import net.donila.friend.craft.Planner.Way;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The whole chain from raw materials, on the recipes of the game itself. */
class PlannerTest {
    private static final Map<String, List<Way>> WAYS = new HashMap<>();
    private static final Map<String, Integer> BURNS = Map.of("coal", 1600, "charcoal", 1600, "oak_planks", 300, "stick", 100);
    private static Path data;

    @BeforeAll
    static void readTheGame() throws IOException {
        URL found = PlannerTest.class.getResource("/data/minecraft/recipe/iron_chestplate.json");
        assertNotNull(found, "the recipes of the game are on the class path");
        String[] parts = found.toString().split("!");
        try (FileSystem jar = FileSystems.newFileSystem(URI.create(parts[0]), Map.of())) {
            data = jar.getPath("/data/minecraft");
            try (Stream<Path> all = Files.list(data.resolve("recipe"))) {
                all.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> read(json(p)));
            }
        }
        WAYS.values().forEach(Recipes::sort);
    }

    private static JsonObject json(Path p) {
        try {
            return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void read(JsonObject r) {
        String type = r.get("type").getAsString().replace("minecraft:", "");
        List<Need> needs = new ArrayList<>();
        Station station;
        switch (type) {
            case "crafting_shaped" -> {
                Map<Character, Integer> cells = new LinkedHashMap<>();
                int wide = 0;
                for (JsonElement row : r.getAsJsonArray("pattern")) {
                    wide = Math.max(wide, row.getAsString().length());
                    row.getAsString().chars().filter(c -> c != ' ').forEach(c -> cells.merge((char)c, 1, Integer::sum));
                }
                station = wide <= 2 && r.getAsJsonArray("pattern").size() <= 2 ? Station.HAND : Station.TABLE;
                cells.forEach((c, n) -> needs.add(new Need(items(r.getAsJsonObject("key").get(c.toString())), n)));
            }
            case "crafting_shapeless" -> {
                JsonArray all = r.getAsJsonArray("ingredients");
                station = all.size() <= 4 ? Station.HAND : Station.TABLE;
                all.forEach(one -> needs.add(new Need(items(one), 1)));
            }
            case "smelting" -> {
                station = Station.FURNACE;
                needs.add(new Need(items(r.get("ingredient")), 1));
            }
            default -> {
                return;
            }
        }
        JsonObject result = r.getAsJsonObject("result");
        String makes = id(result.get("id").getAsString());
        WAYS.computeIfAbsent(makes, key -> new ArrayList<>()).add(new Way(makes, result.has("count") ? result.get("count").getAsInt() : 1, station, needs));
    }

    private static String id(String full) {
        return full.replace("minecraft:", "");
    }

    private static List<String> items(JsonElement one) {
        if (one.isJsonArray()) {
            List<String> all = new ArrayList<>();
            one.getAsJsonArray().forEach(part -> all.addAll(items(part)));
            return all;
        }
        String name = one.getAsString();
        if (!name.startsWith("#")) {
            return List.of(id(name));
        }
        List<String> all = new ArrayList<>();
        json(data.resolve("tags/item/" + id(name.substring(1)) + ".json")).getAsJsonArray("values")
            .forEach(value -> all.addAll(items(value.isJsonObject() ? value.getAsJsonObject().get("id") : value)));
        return all;
    }

    private static Plan plan(String what, int count, Map<String, Integer> stock) {
        return new Planner(WAYS, BURNS, "").plan(what, count, stock);
    }

    private static List<String> makes(Plan plan) {
        return plan.steps().stream().map(step -> step.way().makes()).toList();
    }

    @Test
    void aChestplateFromOre() {
        Plan plan = plan("iron_chestplate", 1, Map.of("raw_iron", 10, "coal", 3));
        assertTrue(plan.ready(), plan.toString());
        assertEquals(List.of("iron_ingot", "iron_chestplate"), makes(plan));
        assertEquals(Map.of("raw_iron", 8, "coal", 1), plan.take());
        assertEquals(Map.of("coal", 1), plan.fuel());
        assertEquals(Station.FURNACE, plan.steps().get(0).way().station());
    }

    @Test
    void torchesFromALogAndCoal() {
        Plan plan = plan("torch", 8, Map.of("oak_log", 1, "coal", 2));
        assertTrue(plan.ready(), plan.toString());
        assertEquals(List.of("oak_planks", "stick", "torch"), makes(plan));
        assertEquals(1, plan.spends("oak_log"));
        assertEquals(2, plan.spends("coal"));
    }

    @Test
    void aPickaxeFromNothingButOreAndWood() {
        Plan plan = plan("iron_pickaxe", 1, Map.of("raw_iron", 3, "spruce_log", 2, "coal", 1));
        assertTrue(plan.ready(), plan.toString());
        assertEquals("iron_pickaxe", makes(plan).getLast());
        assertTrue(makes(plan).contains("spruce_planks"), "any wood will do");
    }

    @Test
    void ingotsAndBlocksDoNotGoRound() {
        Plan plan = plan("iron_block", 1, Map.of());
        assertFalse(plan.ready());
        assertEquals(9, plan.missing().get("raw_iron"), plan.toString());
        Plan back = plan("iron_ingot", 9, Map.of("iron_block", 1));
        assertTrue(back.ready(), back.toString());
        assertEquals(1, back.spends("iron_block"));
    }

    @Test
    void namesExactlyWhatIsMissing() {
        Plan plan = plan("iron_chestplate", 1, Map.of("raw_iron", 5, "coal", 4));
        assertFalse(plan.ready());
        assertEquals(Map.of("raw_iron", 3), plan.missing());
        assertEquals(5, plan.spends("raw_iron"));
        assertEquals(Map.of("raw_iron", 8, "coal", 1), plan("iron_chestplate", 1, Map.of()).missing(), "the fire needs something too");
    }

    @Test
    void readyIngotsAreUsedFirst() {
        Plan plan = plan("iron_chestplate", 1, Map.of("iron_ingot", 6, "raw_iron", 5, "coal", 1));
        assertTrue(plan.ready(), plan.toString());
        assertEquals(6, plan.spends("iron_ingot"));
        assertEquals(2, plan.spends("raw_iron"));
    }

    @Test
    void severalThingsAtOnce() {
        Plan plan = plan("stick", 10, Map.of("oak_planks", 6));
        assertTrue(plan.ready());
        assertEquals(12, plan.steps().getLast().makes(), "three goes of four");
        assertEquals(6, plan.spends("oak_planks"));
    }

    @Test
    void woodThatBurnsInsteadOfCoal() {
        Plan plan = plan("iron_ingot", 3, Map.of("raw_iron", 3, "oak_planks", 5));
        assertTrue(plan.ready(), plan.toString());
        assertEquals(Map.of("oak_planks", 2), plan.fuel());
    }

    @Test
    void theThingItselfIsNotTakenFromTheChest() {
        assertFalse(plan("iron_chestplate", 1, Map.of("iron_chestplate", 3)).ready());
    }

    @Test
    void anyTreeWillDo() {
        for (String wood : List.of("birch", "spruce", "cherry", "dark_oak")) {
            Plan plan = plan("wooden_pickaxe", 1, Map.of(wood + "_log", 2));
            assertTrue(plan.ready(), plan.toString());
            assertEquals(Map.of(wood + "_log", 2), plan.take());
        }
    }

    @Test
    void differentTreesAreCountedTogether() {
        Plan plan = plan("chest", 1, Map.of("birch_log", 1, "spruce_log", 1));
        assertTrue(plan.ready(), plan.toString());
        assertEquals(Map.of("birch_log", 1, "spruce_log", 1), plan.take());
        assertTrue(plan("chest", 1, Map.of("birch_planks", 3, "spruce_log", 1, "oak_log", 1)).ready());
        assertEquals(1, plan("chest", 1, Map.of("birch_log", 1)).missing().values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void oakIsAskedForOnlyWhenItIsNeeded() {
        assertEquals(Map.of(Planner.ANY_LOG, 2), lacks("wooden_pickaxe", Map.of()));
        assertEquals(Map.of(Planner.ANY_LOG, 1), lacks("chest", Map.of("birch_log", 1)));
        assertEquals(Map.of("oak_log", 2), lacks("oak_door", Map.of("birch_log", 9)));
        assertEquals(Map.of(), lacks("wooden_pickaxe", Map.of("birch_log", 2)));
        assertFalse(lacks("iron_pickaxe", Map.of("birch_log", 2)).containsKey(Planner.ANY_LOG));
    }

    private static Map<String, Integer> lacks(String what, Map<String, Integer> stock) {
        Planner planner = new Planner(WAYS, BURNS, "");
        return planner.lacks(planner.plan(what, 1, stock), what, 1, stock);
    }

    @Test
    void whatNobodyMakesIsUnknown() {
        Plan plan = plan("diamond_ore", 1, Map.of());
        assertFalse(plan.known());
        assertFalse(plan("name_tag_of_nobody", 1, Map.of()).ready());
    }

    @Test
    void whatStaysIsCounted() {
        Map<String, List<Way>> ways = Map.of("cake", List.of(new Way("cake", 1, Station.TABLE, List.of(new Need(List.of("milk_bucket"), 3)), 0, Map.of("bucket", 3))),
            "gift", List.of(new Way("gift", 1, Station.HAND, List.of(new Need(List.of("cake"), 1), new Need(List.of("bucket"), 2)))));
        Plan plan = new Planner(ways, Map.of(), "").plan("gift", 1, Map.of("milk_bucket", 3));
        assertTrue(plan.ready(), plan.toString());
        assertEquals(Map.of("milk_bucket", 3), plan.take(), "the buckets come from the milk");
    }

    @Test
    void everythingInTheGameIsPlannedQuickly() {
        long began = System.nanoTime();
        for (String what : WAYS.keySet()) {
            assertTrue(plan(what, 1, Map.of("oak_log", 64, "cobblestone", 64, "raw_iron", 64, "coal", 64, "redstone", 64, "string", 64)).known(), what);
        }
        long each = (System.nanoTime() - began) / WAYS.size() / 1000L;
        assertTrue(each < 20000L, "microseconds for one plan: " + each);
    }
}
