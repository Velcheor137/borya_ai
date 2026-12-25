package net.donila.friend.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.box.Box;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Puts the things in several chests into the order of the creative inventory. */
public final class Sorting {
    /** @param tab the page of the creative inventory; @param place its place on the page */
    private record Rank(int tab, int place) {
    }

    private static final Rank LAST = new Rank(Integer.MAX_VALUE, 0);

    private Sorting() {
    }

    /**
     * Every page begins a new chest as long as the rest still fits.
     *
     * @param tabs the page of every stack, in order; @param rooms how many slots each chest has, enough for all together
     * @return the chest for each stack
     */
    static int[] spread(int[] tabs, int[] rooms) {
        int[] where = new int[tabs.length];
        int after = 0;
        for (int room : rooms) {
            after += room;
        }
        int chest = 0;
        int used = 0;
        after -= rooms.length == 0 ? 0 : rooms[0];
        for (int i = 0; i < tabs.length; i++) {
            boolean next = i > 0 && tabs[i] != tabs[i - 1] && used > 0 && tabs.length - i <= after;
            while (next || used == rooms[chest]) {
                next = false;
                used = 0;
                after -= rooms[++chest];
            }
            where[i] = chest;
            used++;
        }
        return where;
    }

    private static Map<Item, Rank> ranks(ServerLevel world) {
        List<CreativeModeTab> tabs = CreativeModeTabs.allTabs().stream().filter(tab -> tab.getType() == CreativeModeTab.Type.CATEGORY).toList();
        if (tabs.stream().noneMatch(CreativeModeTab::hasAnyItems)) {
            // The pages are filled when somebody opens them, on a server nobody does.
            CreativeModeTabs.tryRebuildTabContents(world.enabledFeatures(), false, world.registryAccess());
        }
        Map<Item, Rank> ranks = new HashMap<>();
        for (int tab = 0; tab < tabs.size(); tab++) {
            int place = 0;
            for (ItemStack one : tabs.get(tab).getDisplayItems()) {
                ranks.putIfAbsent(one.getItem(), new Rank(tab, place++));
            }
        }
        return ranks;
    }

    /** All at once, so that nothing is lost when he is called away. @param chests in the order they are filled in */
    static void sort(ServerLevel world, List<BlockPos> chests) {
        List<Container> boxes = chests.stream().map(p -> Box.at(world, p)).filter(box -> box != null).toList();
        List<ItemStack> all = new ArrayList<>();
        for (Container box : boxes) {
            for (int slot = 0; slot < box.getContainerSize(); slot++) {
                ItemStack left = box.getItem(slot).copy();
                for (ItemStack one : all) {
                    if (!left.isEmpty() && one.getCount() < one.getMaxStackSize() && ItemStack.isSameItemSameComponents(one, left)) {
                        int more = Math.min(left.getCount(), one.getMaxStackSize() - one.getCount());
                        one.grow(more);
                        left.shrink(more);
                    }
                }
                if (!left.isEmpty()) {
                    all.add(left);
                }
            }
        }
        Map<Item, Rank> ranks = ranks(world);
        all.sort(Comparator.<ItemStack>comparingInt(s -> ranks.getOrDefault(s.getItem(), LAST).tab()).thenComparingInt(s -> ranks.getOrDefault(s.getItem(), LAST).place())
            .thenComparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).thenComparing(s -> s.getHoverName().getString()).thenComparingInt(s -> -s.getCount()));
        int[] where = spread(all.stream().mapToInt(s -> ranks.getOrDefault(s.getItem(), LAST).tab()).toArray(), boxes.stream().mapToInt(Container::getContainerSize).toArray());
        int i = 0;
        for (int chest = 0; chest < boxes.size(); chest++) {
            Container box = boxes.get(chest);
            for (int slot = 0; slot < box.getContainerSize(); slot++) {
                box.setItem(slot, i < all.size() && where[i] == chest ? all.get(i++) : ItemStack.EMPTY);
            }
            box.setChanged();
        }
    }
}
