package net.donila.friend.craft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.McFriend;
import net.donila.friend.craft.Planner.Need;
import net.donila.friend.craft.Planner.Station;
import net.donila.friend.craft.Planner.Way;
import net.donila.friend.errand.Things;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/** All the recipes of this world, those of other mods included, in the form the planner reads. */
public final class Recipes {
    private static final String OWN = "minecraft:";
    /** «potion:swiftness», «splash_potion:long_poison»: what is in the bottle is a part of the name. */
    private static final List<Item> BOTTLES = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);
    private static final String WATER = "potion:water";
    private static Object from;
    private static Map<String, List<Way>> ways = Map.of();
    private static Map<String, Integer> burns = Map.of();

    private Recipes() {
    }

    public static Planner planner(ServerLevel world, String favourite, boolean cutter) {
        read(world);
        return new Planner(ways, burns, favourite, cutter);
    }

    public static boolean makes(ServerLevel world, Item item) {
        return makes(world, id(item));
    }

    public static boolean makes(ServerLevel world, String id) {
        read(world);
        return ways.containsKey(id);
    }

    /** The potion by its name in the language of the game, the plain one before the long and the strong; an empty string when there is none. */
    public static String potion(ServerLevel world, String words) {
        read(world);
        return ways.keySet().stream().filter(id -> bottle(id) != null && Things.named(words, name(id)))
            .min(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder())).orElse("");
    }

    public static List<Way> ways(ServerLevel world, Item item) {
        read(world);
        return ways.getOrDefault(id(item), List.of());
    }

    /** Short ids of the game itself, full ones of the mods. */
    public static String id(Item item) {
        String full = BuiltInRegistries.ITEM.getKey(item).toString();
        return full.startsWith(OWN) ? full.substring(OWN.length()) : full;
    }

    public static String id(ItemStack stack) {
        return brew(stack) ? id(stack.getItem()) + ":" + stack.get(DataComponents.POTION_CONTENTS).potion().get().getRegisteredName().replaceFirst("^" + OWN, "") : id(stack.getItem());
    }

    /** An ordinary bottle with a potion, not one with effects of its own. */
    public static boolean brew(ItemStack stack) {
        PotionContents inside = BOTTLES.contains(stack.getItem()) && stack.getComponentsPatch().size() == 1 ? stack.get(DataComponents.POTION_CONTENTS) : null;
        return inside != null && inside.potion().isPresent() && inside.equals(new PotionContents(inside.potion().get()));
    }

    private static Item bottle(String id) {
        int cut = id.indexOf(':');
        Item item = cut < 0 ? Items.AIR : BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id.substring(0, cut)));
        return BOTTLES.contains(item) ? item : null;
    }

    public static ItemStack stack(String id) {
        Item bottle = bottle(id);
        Identifier inside = bottle == null ? null : Identifier.tryParse(id.substring(id.indexOf(':') + 1));
        return inside == null ? new ItemStack(item(id))
            : BuiltInRegistries.POTION.get(inside).map(potion -> PotionContents.createItemStack(bottle, potion)).orElse(ItemStack.EMPTY);
    }

    public static String name(String id) {
        if (id.equals(Planner.ANY_LOG)) {
            return "бревно любого дерева";
        }
        return stack(id).getHoverName().getString();
    }

    public static Item item(String id) {
        Identifier full = Identifier.tryParse(id);
        return full == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(full).orElse(Items.AIR);
    }

    public static int burns(ServerLevel world, Item item) {
        read(world);
        return burns.getOrDefault(id(item), 0);
    }

    /** The collection is a new one after every reload of the data packs. */
    private static void read(ServerLevel world) {
        Object now = world.recipeAccess().getRecipes();
        if (from == now) {
            return;
        }
        long began = System.nanoTime();
        ContextMap context = SlotDisplayContext.fromLevel(world);
        Map<String, List<Way>> all = new HashMap<>();
        for (RecipeHolder<?> holder : world.recipeAccess().getRecipes()) {
            try {
                Way way = way(holder.value(), context);
                if (way != null) {
                    all.computeIfAbsent(way.makes(), key -> new ArrayList<>()).add(way);
                }
            } catch (RuntimeException e) {
                // A recipe of another mod may be anything; one that cannot be read is simply not known to him.
                McFriend.LOGGER.debug("Крафт: рецепт {} не прочитан — {}", holder.id(), e.getClass().getSimpleName());
            }
        }
        brews(world.potionBrewing(), all);
        all.values().forEach(Recipes::sort);
        Map<String, Integer> fires = new HashMap<>();
        for (Item item : List.of(Items.COAL, Items.CHARCOAL, Items.STICK)) {
            fires.put(id(item), world.fuelValues().burnDuration(new ItemStack(item)));
        }
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack one = new ItemStack(item);
            if (one.is(net.minecraft.tags.ItemTags.PLANKS) || one.is(net.minecraft.tags.ItemTags.LOGS_THAT_BURN)) {
                int ticks = world.fuelValues().burnDuration(one);
                if (ticks > 0) {
                    fires.put(id(item), ticks);
                }
            }
        }
        from = now;
        ways = all;
        burns = fires;
        McFriend.LOGGER.info("Крафт: знаю, как сделать {} вещей, прочитано за {} мс", all.size(), (System.nanoTime() - began) / 1000000L);
    }

    private static void brews(PotionBrewing brewing, Map<String, List<Way>> all) {
        all.computeIfAbsent(WATER, key -> new ArrayList<>()).add(new Way(WATER, 1, Station.WATER, List.of(new Need(List.of(id(Items.GLASS_BOTTLE)), 1))));
        List<ItemStack> into = BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(brewing::isIngredient).toList();
        for (Item bottle : BOTTLES) {
            BuiltInRegistries.POTION.listElements().map(potion -> PotionContents.createItemStack(bottle, potion)).forEach(was -> into.stream()
                .filter(one -> brewing.hasMix(was, one)).forEach(one -> {
                    String made = id(brewing.mix(one, was));
                    all.computeIfAbsent(made, key -> new ArrayList<>())
                        .add(new Way(made, 3, Station.BREWING, List.of(new Need(List.of(id(was)), 3), new Need(List.of(id(one)), 1))));
                }));
        }
    }

    /** The stonecutter first, it wastes nothing. Raw metal before its ore: ore is what one meets with a silk touch. */
    static void sort(List<Way> list) {
        list.sort(Comparator.comparingInt(way -> way.station() == Station.STONECUTTER ? -1 : way.needs().size() == 1 && way.needs().get(0).any().stream().noneMatch(id -> id.startsWith("raw_"))
            && way.station() == Station.FURNACE ? 1 : 0));
    }

    private static Way way(Recipe<?> recipe, ContextMap context) {
        Station station = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() <= 2 && shaped.getHeight() <= 2 ? Station.HAND : Station.TABLE
            : recipe instanceof ShapelessRecipe ? Station.HAND
            : recipe instanceof SmeltingRecipe ? Station.FURNACE
            : recipe instanceof StonecutterRecipe ? Station.STONECUTTER
            : recipe instanceof SmithingTransformRecipe ? Station.SMITHING : null;
        if (station == null || recipe.isSpecial()) {
            return null;
        }
        PlacementInfo placement = recipe.placementInfo();
        List<RecipeDisplay> shown = recipe.display();
        if (placement.isImpossibleToPlace() || shown.isEmpty()) {
            return null;
        }
        ItemStack result = shown.get(0).result().resolveForFirstStack(context);
        if (result.isEmpty() || !result.getComponentsPatch().isEmpty()) {
            return null;
        }

        Map<List<String>, Integer> needs = new LinkedHashMap<>();
        Map<String, Integer> leaves = new LinkedHashMap<>();
        int cells = 0;
        for (int index : placement.slotsToIngredientIndex()) {
            if (index < 0) {
                continue;
            }
            Ingredient one = placement.ingredients().get(index);
            List<Item> items = one.items().map(holder -> holder.value()).toList();
            // His own and the player's tools are never melted down.
            List<String> any = items.stream().filter(item -> !(station == Station.FURNACE && new ItemStack(item).isDamageableItem())).map(Recipes::id).toList();
            if (any.isEmpty()) {
                return null;
            }
            needs.merge(any, 1, Integer::sum);
            cells++;
            ItemStack stays = items.get(0).getCraftingRemainder();
            if (items.size() == 1 && !stays.isEmpty()) {
                leaves.merge(id(stays.getItem()), stays.getCount(), Integer::sum);
            }
        }
        Station where = recipe instanceof ShapelessRecipe && cells > 4 ? Station.TABLE : station;
        List<Need> list = needs.entrySet().stream().map(e -> new Need(e.getKey(), e.getValue())).toList();
        return list.isEmpty() ? null : new Way(id(result.getItem()), result.getCount(), where, list, recipe instanceof SmeltingRecipe hot ? hot.cookingTime() : 0, leaves);
    }
}
