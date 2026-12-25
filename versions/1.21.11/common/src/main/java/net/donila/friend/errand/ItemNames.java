package net.donila.friend.errand;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Finds the one item the player means: by its id or by its name in the language of the game. */
public final class ItemNames {
    /** The trees and the dyes: «дверь» is a door of any wood, «кровать» is a bed of any colour. */
    private static final List<String> KINDS = Stream.concat(
        Stream.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped"),
        Arrays.stream(DyeColor.values()).map(DyeColor::getName)).toList();

    private ItemNames() {
    }

    /** @return the kinds of the thing when the player has not said which one, or an empty list when the words name one certain thing */
    public static List<Item> kinds(String words, Predicate<Item> fits) {
        String clean = words == null ? "" : words.strip().toLowerCase(Locale.ROOT);
        Identifier id = Identifier.tryParse(clean.replace(' ', '_'));
        if (clean.isEmpty() || id != null && BuiltInRegistries.ITEM.containsKey(id)) {
            return List.of();
        }
        int size = clean.split("[ _]+").length;
        Map<String, List<Item>> all = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            String name = name(item);
            if (!Things.named(clean, name) && !Things.named(clean, path.replace('_', ' ')) || !fits.test(item)) {
                continue;
            }
            String kind = KINDS.stream().filter(one -> path.startsWith(one + "_")).max(Comparator.comparingInt(String::length)).orElse("");
            if (!kind.isEmpty()) {
                all.computeIfAbsent(path.substring(kind.length()), key -> new ArrayList<>()).add(item);
            } else if (Stream.of(name, path).anyMatch(one -> one.split("[^\\p{L}\\p{N}]+").length == size && Math.abs(one.length() - clean.length()) <= 2)) {
                // «Терракота» is a thing of its own, though there are coloured ones too; bedrock is not a bed.
                return List.of();
            }
        }
        return all.entrySet().stream().filter(e -> e.getValue().size() > 1).min(Comparator.comparingInt((Map.Entry<String, List<Item>> e) -> e.getKey().length()).thenComparing(Map.Entry::getKey))
            .map(Map.Entry::getValue).orElse(List.of());
    }

    /** @return {@code null} when nothing fits; of several the shortest name wins, «меч» is not «меч с узором» */
    public static Item find(String words, Predicate<Item> fits) {
        String clean = words == null ? "" : words.strip().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return null;
        }
        Identifier id = Identifier.tryParse(clean.replace(' ', '_'));
        Item exact = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (exact != null && exact != Items.AIR && fits.test(exact)) {
            return exact;
        }
        Item best = null;
        int shortest = Integer.MAX_VALUE;
        for (Item item : BuiltInRegistries.ITEM) {
            String name = new ItemStack(item).getHoverName().getString();
            boolean same = Things.named(clean, name) || Things.named(clean, BuiltInRegistries.ITEM.getKey(item).getPath().replace('_', ' '));
            if (item != Items.AIR && same && name.length() < shortest && fits.test(item)) {
                shortest = name.length();
                best = item;
            }
        }
        return best;
    }

    public static String name(Item item) {
        return new ItemStack(item).getHoverName().getString();
    }
}
