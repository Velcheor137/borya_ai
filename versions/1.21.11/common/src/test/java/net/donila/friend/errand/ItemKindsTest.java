package net.donila.friend.errand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** «Дверь» is a door of any wood, «берёзовая дверь» is only one. */
class ItemKindsTest {
    @BeforeAll
    static void readTheGame() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<Item> kinds(String words) {
        return ItemNames.kinds(words, item -> true);
    }

    @Test
    void woodAndColourAreLeftOpen() {
        assertTrue(kinds("door").containsAll(List.of(Items.OAK_DOOR, Items.BIRCH_DOOR, Items.DARK_OAK_DOOR)));
        assertFalse(kinds("door").contains(Items.IRON_DOOR));
        assertTrue(kinds("planks").contains(Items.BIRCH_PLANKS));
        assertFalse(kinds("boat").contains(Items.BIRCH_CHEST_BOAT));
        assertTrue(kinds("bed").containsAll(List.of(Items.WHITE_BED, Items.RED_BED)));
    }

    @Test
    void aNamedKindIsKept() {
        assertEquals(List.of(), kinds("birch_door"));
        assertEquals(List.of(), kinds("birch door"));
        assertEquals(List.of(), kinds("wooden_pickaxe"));
        assertEquals(List.of(), kinds("terracotta"));
    }

    @Test
    void nothingFitsNothing() {
        assertEquals(List.of(), kinds(""));
        assertEquals(List.of(), kinds(null));
        assertEquals(List.of(), kinds("чепуха"));
        assertEquals(List.of(), ItemNames.kinds("door", item -> false));
    }
}
