package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PlacesTest {
    private static final String WORLD = "minecraft:overworld";

    private static Places.Place place(String name, int x, String by) {
        return new Places.Place(name, name, WORLD, new BlockPos(x, 64, 0), x, by);
    }

    @Test
    void findsByNameWithAnyEnding() {
        Places places = new Places();
        places.remember(place("склад", 10, "я"));
        assertEquals(10, places.find("на склад", WORLD, BlockPos.ZERO).at().getX());
        assertEquals(10, places.find("к складу", WORLD, BlockPos.ZERO).at().getX());
        assertNull(places.find("склад", "minecraft:the_nether", BlockPos.ZERO));
        assertNull(places.find("", WORLD, BlockPos.ZERO));
        assertNull(places.find("маяк", WORLD, BlockPos.ZERO));
    }

    @Test
    void aNewPlaceWithTheSameNameTakesTheOldOne() {
        Places places = new Places();
        places.remember(place("шахта", 10, "я"));
        places.remember(place("шахта", 90, "я"));
        assertEquals(1, places.all().size());
        assertEquals(90, places.find("шахта", WORLD, BlockPos.ZERO).at().getX());
    }

    @Test
    void forgetsHisOwnFindsBeforeThePlacesOfThePlayer() {
        Places places = new Places();
        places.remember(place("озеро", 1, ""));
        for (int i = 2; i <= Places.MOST; i++) {
            assertTrue(places.remember(place("место " + i, i, "я")));
        }
        assertTrue(places.remember(place("новое", 500, "я")));
        assertNull(places.find("озеро", WORLD, BlockPos.ZERO));
        assertFalse(places.remember(place("лишнее", 600, "я")));
        assertEquals(Places.MOST, places.all().size());
    }

    @Test
    void theSameVillageIsNotFoundTwice() {
        Places places = new Places();
        places.remember(place("деревня", 10, ""));
        assertTrue(places.near("деревня", WORLD, new BlockPos(60, 70, 20), 100.0));
        assertFalse(places.near("деревня", WORLD, new BlockPos(300, 70, 20), 100.0));
        assertFalse(places.near("озеро", WORLD, new BlockPos(10, 64, 0), 100.0));
    }

    @Test
    void remembersAfterLoading() {
        Places places = new Places();
        places.remember(place("склад", -10, "я"));
        CompoundTag t = new CompoundTag();
        places.save(t, null);
        Places again = new Places();
        again.load(t, null);
        assertEquals(places.all(), again.all());
    }
}
