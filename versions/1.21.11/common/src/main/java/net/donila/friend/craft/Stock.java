package net.donila.friend.craft;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.donila.friend.box.Box;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.BoryaSack;
import net.donila.friend.errand.Errands;
import net.donila.friend.task.WoodenThings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What he may make things of: plain materials in his bag and in the chests of the home and beside the player. His own chests are not touched. */
public final class Stock {
    private Stock() {
    }

    /** A named, enchanted or worn thing is somebody's treasure, not a material. */
    public static boolean plain(ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty();
    }

    /** His tools and arrows stay with him, except for those he has just made as a part of the order. */
    private static boolean free(BoryaEntity who, ItemStack stack) {
        return plain(stack) && (BoryaSack.own2(stack) < 0 || BoryaSack.block(stack) || who.life().craft != null && who.life().craft.tools.contains(Recipes.id(stack.getItem())));
    }

    public static Map<String, Integer> bag(BoryaEntity who) {
        Map<String, Integer> all = new HashMap<>();
        Container bag = who.bag();
        for (int slot = 0; slot < bag.getContainerSize(); slot++) {
            if (free(who, bag.getItem(slot))) {
                all.merge(Recipes.id(bag.getItem(slot).getItem()), bag.getItem(slot).getCount(), Integer::sum);
            }
        }
        return all;
    }

    public static Map<String, Integer> box(Container box) {
        Map<String, Integer> all = new HashMap<>();
        for (int slot = 0; box != null && slot < box.getContainerSize(); slot++) {
            if (plain(box.getItem(slot))) {
                all.merge(Recipes.id(box.getItem(slot).getItem()), box.getItem(slot).getCount(), Integer::sum);
            }
        }
        return all;
    }

    /** Chests he takes from; of a double one only one half. */
    public static Set<BlockPos> chests(BoryaEntity who, ServerPlayer you) {
        ServerLevel world = (ServerLevel)who.level();
        Set<BlockPos> all = new LinkedHashSet<>();
        for (BlockPos p : WoodenThings.chestHome(who, world)) {
            add(world, all, p);
        }
        BlockPos near = you == null ? null : Errands.chest(world, you.blockPosition());
        if (near != null) {
            add(world, all, near);
        }
        BlockPos beside = Errands.chest(world, who.blockPosition());
        if (beside != null) {
            add(world, all, beside);
        }
        return all;
    }

    private static void add(ServerLevel world, Set<BlockPos> all, BlockPos p) {
        if (Box.at(world, p) != null && !all.contains(p) && Box.half(world, p).stream().noneMatch(all::contains)) {
            all.add(p);
        }
    }

    public static Map<String, Integer> all(BoryaEntity who, ServerPlayer you, boolean precious) {
        Map<String, Integer> all = bag(who);
        for (BlockPos p : chests(who, you)) {
            box(Box.at(who.level(), p)).forEach((item, n) -> all.merge(item, n, Integer::sum));
        }
        if (!precious) {
            all.keySet().removeAll(CraftOrder.PRECIOUS);
        }
        return all;
    }

    /** @return {@code false}, and nothing is spent, when there is not enough in the bag */
    public static boolean spend(BoryaEntity who, Map<String, Integer> uses) {
        Map<String, Integer> has = bag(who);
        if (uses.entrySet().stream().anyMatch(e -> has.getOrDefault(e.getKey(), 0) < e.getValue())) {
            return false;
        }
        Container bag = who.bag();
        uses.forEach((item, n) -> {
            int left = n;
            for (int slot = 0; slot < bag.getContainerSize() && left > 0; slot++) {
                ItemStack stack = bag.getItem(slot);
                if (free(who, stack) && Recipes.id(stack.getItem()).equals(item)) {
                    int part = Math.min(left, stack.getCount());
                    stack.shrink(part);
                    left -= part;
                }
            }
        });
        bag.setChanged();
        return true;
    }

    public static void gain(BoryaEntity who, String item, int count) {
        ItemStack one = new ItemStack(Recipes.item(item));
        if (one.is(Items.AIR)) {
            return;
        }
        for (int left = count; left > 0; left -= one.getMaxStackSize()) {
            ItemStack rest = who.stow(one.copyWithCount(Math.min(left, one.getMaxStackSize())));
            if (!rest.isEmpty()) {
                who.spawnAtLocation((ServerLevel)who.level(), rest);
            }
        }
        who.bag().setChanged();
    }
}
