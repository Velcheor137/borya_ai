package net.donila.friend.task;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Things;
import net.donila.friend.platform.Tier;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.skills.SkillBook;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Puts on, takes off and holds what the player names. The same skills are needed as when he does it himself. */
public final class Dresses {
    private static final List<EquipmentSlot> WORN = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** @param why the reason when nothing has changed, otherwise empty */
    public record Result(List<ItemStack> what, String why) {
    }

    private Dresses() {
    }

    /** «Броню» and the like mean everything he has. */
    private static Predicate<ItemStack> named(String words) {
        String clean = words.toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
        return clean.isBlank() || clean.startsWith("брон") || clean.startsWith("все") || clean.startsWith("доспех") ? stack -> !stack.isEmpty() : Things.filter(words);
    }

    public static Result wear(BoryaEntity who, String words) {
        Predicate<ItemStack> fits = named(words);
        Container bag = who.bag();
        List<ItemStack> worn = new ArrayList<>();
        String why = "такой брони у него в мешке нет";
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack stack = bag.getItem(i);
            int tier = Gear.tierArmor(stack);
            if (tier == 0 || !fits.test(stack) || !(Tier.slot(stack) instanceof EquipmentSlot slot)) {
                continue;
            }
            if (!Gear.canArmor(tier)) {
                why = "носить это он не умеет, нужен навык «" + SkillBook.node(OpenSkills.FIGHT, "б" + tier).name() + "»";
                continue;
            }
            ItemStack before = who.getItemBySlot(slot);
            if (worn.stream().anyMatch(one -> Tier.slot(one) == slot) && Gear.pointsArmor(stack) <= Gear.pointsArmor(before)) {
                continue;
            }
            worn.removeIf(one -> Tier.slot(one) == slot);
            worn.add(stack.copy());
            bag.setItem(i, before);
            who.setItemSlot(slot, stack);
            who.setDropChance(slot, 2.0F);
        }
        return new Result(worn, worn.isEmpty() ? why : "");
    }

    public static Result takeOff(BoryaEntity who, String words) {
        Predicate<ItemStack> fits = named(words);
        List<ItemStack> off = new ArrayList<>();
        for (EquipmentSlot slot : WORN) {
            ItemStack stack = who.getItemBySlot(slot);
            if (!stack.isEmpty() && fits.test(stack)) {
                off.add(stack.copy());
                who.setItemSlot(slot, ItemStack.EMPTY);
                stow(who, stack);
            }
        }
        return new Result(off, off.isEmpty() ? "на нём такого не надето" : "");
    }

    public static Result hold(BoryaEntity who, String words) {
        Predicate<ItemStack> fits = Things.filter(words);
        if (words.isBlank()) {
            return new Result(List.of(), "непонятно, что взять");
        }
        if (fits.test(who.getMainHandItem())) {
            return new Result(List.of(who.getMainHandItem().copy()), "");
        }
        Container bag = who.bag();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack stack = bag.getItem(i);
            if (fits.test(stack)) {
                ItemStack before = who.getMainHandItem();
                bag.setItem(i, ItemStack.EMPTY);
                who.setItemInHand(InteractionHand.MAIN_HAND, stack);
                who.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
                stow(who, before);
                return new Result(List.of(stack.copy()), "");
            }
        }
        return new Result(List.of(), "такого у него в мешке нет");
    }

    public static Result free(BoryaEntity who) {
        ItemStack held = who.getMainHandItem();
        if (held.isEmpty()) {
            return new Result(List.of(), "в лапе и так ничего нет");
        }
        List<ItemStack> what = List.of(held.copy());
        who.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        stow(who, held);
        return new Result(what, "");
    }

    /** What does not fit into the bag falls at his feet: nothing may vanish. */
    static void stow(BoryaEntity who, ItemStack stack) {
        ItemStack left = stack.isEmpty() ? stack : who.stow(stack);
        if (!left.isEmpty()) {
            who.spawnAtLocation((ServerLevel)who.level(), left);
        }
        who.bag().setChanged();
    }
}
