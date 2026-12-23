package net.donila.friend.errand;

import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Finds the one item the player means: by its id or by its name in the language of the game. */
public final class ItemNames {
    private ItemNames() {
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
