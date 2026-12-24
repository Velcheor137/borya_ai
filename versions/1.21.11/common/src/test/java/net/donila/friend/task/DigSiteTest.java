package net.donila.friend.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DigSiteTest {
    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void goesOverEveryCellOfARingOnce() {
        Set<Long> seen = new HashSet<>();
        for (int ring = 0; ring <= 5; ring++) {
            for (int i = 0; i < Math.max(1, 8 * ring); i++) {
                int[] at = DigSite.cell(ring, i);
                assertEquals(ring, Math.max(Math.abs(at[0]), Math.abs(at[1])));
                assertTrue(seen.add(at[0] * 1000L + at[1]), "twice: " + at[0] + ", " + at[1]);
            }
        }
        assertEquals(11 * 11, seen.size());
    }

    @Test
    void knowsWhatAThingIsDugOutOf() {
        assertEquals(Set.of(Blocks.STONE), DigSite.sources(Items.COBBLESTONE));
        assertTrue(DigSite.sources(Items.DIRT).contains(Blocks.GRASS_BLOCK));
        assertEquals(Set.of(Blocks.GRAVEL), DigSite.sources(Items.FLINT));
        // Other blocks are told by their tags, and those there are only in a world: see WorldTest.
        for (Item item : new Item[] {Items.STICK, Items.IRON_SWORD, Items.DIAMOND}) {
            assertTrue(DigSite.sources(item).isEmpty(), item.toString());
        }
    }

    @Test
    void jokesOnlyAboutTheRareOnes() {
        assertTrue(DigSite.rare(Items.DIAMOND));
        assertTrue(DigSite.rare(Items.OBSIDIAN));
        assertFalse(DigSite.rare(Items.COBBLESTONE));
        assertFalse(DigSite.rare(Items.SAND));
    }
}
