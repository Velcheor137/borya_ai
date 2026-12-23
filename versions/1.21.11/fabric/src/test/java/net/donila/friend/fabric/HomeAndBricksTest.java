package net.donila.friend.fabric;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.donila.friend.entity.BoryaSack;
import net.donila.friend.home.HomeGuess;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HomeAndBricksTest {
    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
    }

    /** Outside a world the game has read no tags, and asking for one is an error. */
    private static void tags(Item item, List<TagKey<Item>> tags) throws ReflectiveOperationException {
        Method bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bind.setAccessible(true);
        bind.invoke(item.builtInRegistryHolder(), tags);
    }

    @Test
    void buildsOfPlainStoneButNotOfTreasures() throws ReflectiveOperationException {
        for (Item own : new Item[]{Items.COBBLESTONE, Items.DIRT}) {
            assertEquals(3, BoryaSack.brick(new ItemStack(own)));
        }
        for (Item plain : new Item[]{Items.TUFF, Items.COBBLED_DEEPSLATE, Items.ANDESITE, Items.NETHERRACK}) {
            assertEquals(2, BoryaSack.brick(new ItemStack(plain)));
        }
        for (Item never : new Item[]{Items.SAND, Items.GRAVEL, Items.IRON_ORE, Items.IRON_BLOCK, Items.DIAMOND_BLOCK, Items.CHEST, Items.FURNACE, Items.STICK}) {
            tags(never, List.of());
            assertEquals(0, BoryaSack.brick(new ItemStack(never)));
        }
        tags(Items.OAK_PLANKS, List.of(ItemTags.PLANKS));
        assertEquals(1, BoryaSack.brick(new ItemStack(Items.OAK_PLANKS)));
        tags(Items.AIR, List.of());
        assertEquals(0, BoryaSack.brick(ItemStack.EMPTY));
    }

    @Test
    void asksBeforeMovingAndForgetsTheQuestion() {
        HomeMemory memory = new HomeMemory();
        float[] corners = {0.0F, 1.0F, 1.0F, 0.0F};
        HomeMemory.Home home = new HomeMemory.Home(0.5, 0.5, 60, 70, corners, corners, HomeGuess.Tier.HOME, 1.0, false, 0L, new UUID(1L, 2L));
        memory.askToMove(home, 100L);
        assertEquals(HomeMemory.Question.MOVE_HOUSE, memory.question(100L));
        assertNull(memory.home());
        assertEquals(HomeMemory.Question.NO, memory.question(1300L));
    }
}
