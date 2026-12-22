package net.donila.friend.errand;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

/** Which items the player means: a group such as «саженцы», a name from the game, or both. */
public final class Things {
    public static final String ALL = "всё";
    /** The group and the beginnings of the words that name it. */
    private static final String[][] GROUPS = {
        {"саженцы", "сажен"},
        {"брёвна", "брев", "дров", "древесин", "дерево", "дерева"},
        {"еда", "еда", "еду", "еды", "продукт"},
        {"семена", "семен", "семечк"},
        {"руда", "руда", "руду", "руды"},
        {"инструменты", "инструмент"},
        {ALL, "все", "вещи", "вещей", "предмет", "лут"}
    };

    private Things() {
    }

    /** The named group, or an empty string when the words are a name of one item. */
    public static String group(String words) {
        List<String> all = split(words);
        for (String[] group : GROUPS) {
            if (all.stream().anyMatch(word -> begins(word, group))) {
                return group[0];
            }
        }
        return all.isEmpty() ? ALL : "";
    }

    public static boolean named(String words, String name) {
        List<String> all = split(words);
        return !all.isEmpty() && named(all, name);
    }

    /** True when every word names this item: endings do not matter, «мотыгу» is «Мотыга». */
    public static boolean named(List<String> words, String name) {
        List<String> parts = split(name);
        return words.stream().allMatch(word -> parts.stream().anyMatch(part -> same(word, part)));
    }

    public static Predicate<ItemStack> filter(String words) {
        String group = group(words);
        List<String> rest = new ArrayList<>(split(words));
        for (String[] one : GROUPS) {
            // «Все дрова» is firewood: the word for everything adds nothing to it.
            if (one[0].equals(group) || one[0].equals(ALL)) {
                rest.removeIf(word -> begins(word, one));
            }
        }
        return stack -> !stack.isEmpty()
            && in(group, stack)
            && named(rest, stack.getHoverName().getString() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().replace('_', ' '));
    }

    private static boolean in(String group, ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return switch (group) {
            case "саженцы" -> stack.is(ItemTags.SAPLINGS) || id.equals("mangrove_propagule");
            case "брёвна" -> stack.is(ItemTags.LOGS);
            case "еда" -> stack.has(DataComponents.FOOD);
            case "семена" -> id.endsWith("_seeds") || stack.is(ItemTags.VILLAGER_PLANTABLE_SEEDS);
            case "руда" -> id.startsWith("raw_") || id.endsWith("_ore");
            case "инструменты" -> stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES) || stack.is(ItemTags.SWORDS);
            default -> true;
        };
    }

    private static boolean begins(String word, String[] group) {
        for (int i = 1; i < group.length; i++) {
            if (group[i].length() <= 3 ? word.equals(group[i]) : word.startsWith(group[i])) {
                return true;
            }
        }
        return false;
    }

    private static boolean same(String a, String b) {
        int shorter = Math.min(a.length(), b.length());
        int alike = 0;
        while (alike < shorter && a.charAt(alike) == b.charAt(alike)) {
            alike++;
        }
        return alike >= Math.max(Math.min(3, a.length()), shorter <= 5 ? shorter - 1 : shorter - 2);
    }

    private static List<String> split(String words) {
        String clean = words == null ? "" : words.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
        return clean.isEmpty() ? List.of() : List.of(clean.split(" "));
    }
}
