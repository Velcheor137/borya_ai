package net.donila.friend.nodes;

import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Tier;
import net.donila.friend.food.Food;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;

final class Rules {
    static final String EXCESS = "лишнее";
    static final String FOOD = "еда";
    static final String ATE_FOOD = "съедобная еда";
    static final String POISON = "отрава";
    static final String TOOL = "инструмент";
    static final String WHAT_SOME = "что-нибудь";

    private Rules() {
    }

    static Predicate<ItemStack> of(String name) {
        return switch (name) {
            case "лишнее" -> stack -> !mine(stack);
            case "еда" -> stack -> Food.edible(stack);
            case "съедобная еда" -> stack -> Food.edible(stack) && !poisons(stack);
            case "отрава" -> Rules::poisons;
            case "инструмент" -> Rules::tool;
            case "что-нибудь" -> stack -> !stack.isEmpty();
            default -> throw new IllegalArgumentException("правила «" + name + "» мод не знает");
        };
    }

    private static boolean poisons(ItemStack stack) {
        return stack.has(DataComponents.FOOD) && Mc.harmful(stack);
    }

    private static boolean tool(ItemStack stack) {
        return Tier.tool(stack) != null || stack.getItem() instanceof ShearsItem;
    }

    private static boolean mine(ItemStack stack) {
        return tool(stack) || Food.edible(stack);
    }
}
