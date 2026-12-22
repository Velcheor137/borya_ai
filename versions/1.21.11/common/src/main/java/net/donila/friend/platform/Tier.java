package net.donila.friend.platform;

import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Материал инструмента или доспеха.
 *
 * <p>В 1.21.11 у предметов нет классов SwordItem и ArmorItem и нет поля с материалом, поэтому он
 * узнаётся по тегу, которым вещь чинят.
 */
public enum Tier {
    WOOD(0.0F),
    STONE(1.0F),
    COPPER(1.0F),
    IRON(2.0F),
    GOLD(0.0F),
    DIAMOND(3.0F),
    NETHERITE(4.0F),
    LEATHER(0.0F),
    CHAIN(0.0F),
    TURTLE(0.0F),
    OTHER(0.0F);

    private static final Map<TagKey<Item>, Tier> TOOLS = Map.of(
        ItemTags.WOODEN_TOOL_MATERIALS, WOOD,
        ItemTags.STONE_TOOL_MATERIALS, STONE,
        ItemTags.COPPER_TOOL_MATERIALS, COPPER,
        ItemTags.IRON_TOOL_MATERIALS, IRON,
        ItemTags.GOLD_TOOL_MATERIALS, GOLD,
        ItemTags.DIAMOND_TOOL_MATERIALS, DIAMOND,
        ItemTags.NETHERITE_TOOL_MATERIALS, NETHERITE
    );
    private static final Map<TagKey<Item>, Tier> ARMOR = Map.of(
        ItemTags.REPAIRS_LEATHER_ARMOR, LEATHER,
        ItemTags.REPAIRS_CHAIN_ARMOR, CHAIN,
        ItemTags.REPAIRS_TURTLE_HELMET, TURTLE,
        ItemTags.REPAIRS_COPPER_ARMOR, COPPER,
        ItemTags.REPAIRS_IRON_ARMOR, IRON,
        ItemTags.REPAIRS_GOLD_ARMOR, GOLD,
        ItemTags.REPAIRS_DIAMOND_ARMOR, DIAMOND,
        ItemTags.REPAIRS_NETHERITE_ARMOR, NETHERITE
    );
    public final float attackBonus;

    Tier(float attackBonus) {
        this.attackBonus = attackBonus;
    }

    /** Меч, топор, кирка, лопата или мотыга; иначе null. */
    public static Tier tool(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || digger(stack) ? find(stack, TOOLS) : null;
    }

    public static boolean digger(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES);
    }

    /** Шлем, нагрудник, поножи или ботинки; иначе null. Элитры сюда не входят. */
    public static Tier armor(ItemStack stack) {
        return stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR)
            ? find(stack, ARMOR)
            : null;
    }

    /** Куда вещь надевают, или null. */
    public static EquipmentSlot slot(ItemStack stack) {
        Equippable worn = stack.get(DataComponents.EQUIPPABLE);
        return worn == null ? null : worn.slot();
    }

    private static Tier find(ItemStack stack, Map<TagKey<Item>, Tier> known) {
        Repairable repairs = stack.get(DataComponents.REPAIRABLE);
        return repairs == null ? OTHER : repairs.items().unwrapKey().map(tag -> known.getOrDefault(tag, OTHER)).orElse(OTHER);
    }
}
