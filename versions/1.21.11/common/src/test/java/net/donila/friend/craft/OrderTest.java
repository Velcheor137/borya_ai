package net.donila.friend.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.UUID;
import net.donila.friend.home.OwnChests;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** What is kept in the world: the order for a thing and his own chests. */
class OrderTest {
    @Test
    void theOrderSurvivesTheExit() {
        CraftOrder o = new CraftOrder(new UUID(1, 2), "iron_chestplate", 2, CraftOrder.To.CHEST);
        o.made = 1;
        o.precious = true;
        o.waitTo = 500L;
        o.oven = new BlockPos(1, 64, -3);
        o.furnace = o.oven;
        o.hot = "iron_ingot";
        o.hotCount = 8;
        o.hotTo = 900L;
        o.tools.add("bow");
        CraftOrder back = CraftOrder.load(o.save());
        assertNotNull(back);
        assertEquals("iron_chestplate", back.what);
        assertEquals(CraftOrder.To.CHEST, back.to);
        assertEquals(1, back.made);
        assertTrue(back.precious);
        assertTrue(back.waits());
        assertEquals(o.oven, back.furnace);
        assertNull(back.table);
        assertEquals(8, back.hotCount);
        assertEquals(900L, back.hotTo);
        assertTrue(back.tools.contains("bow"));
    }

    @Test
    void theOpenKindSurvivesTheExit() {
        CraftOrder o = new CraftOrder(new UUID(1, 2), "oak_door", 1, CraftOrder.To.GIVE);
        assertTrue(CraftOrder.load(o.save()).kinds.isEmpty());
        o.kinds.addAll(java.util.List.of("oak_door", "birch_door"));
        assertEquals(o.kinds, CraftOrder.load(o.save()).kinds);
    }

    @Test
    void aSpoiltOrderIsForgotten() {
        assertNull(CraftOrder.load(new CompoundTag()));
        CompoundTag t = new CraftOrder(new UUID(1, 2), "torch", 1, CraftOrder.To.GIVE).save();
        t.putString("to", "MOON");
        assertNull(CraftOrder.load(t));
    }

    @Test
    void theNumberHasABound() {
        assertEquals(CraftOrder.MOST, new CraftOrder(new UUID(0, 1), "torch", 100000, CraftOrder.To.GIVE).number);
        assertEquals(1, new CraftOrder(new UUID(0, 1), "torch", -5, CraftOrder.To.GIVE).number);
    }

    @Test
    void ownChestsRememberTheirFinds() {
        OwnChests own = new OwnChests();
        BlockPos where = new BlockPos(5, 70, 5);
        assertTrue(own.add(where));
        assertFalse(own.add(where), "the same chest twice");
        OwnChests.One one = own.at(where);
        own.remember(one, "Пластинка", 11L, "в шахте");
        own.left(one, Map.of("Пластинка", 1));
        OwnChests back = OwnChests.load(own.save(new CompoundTag()));
        assertEquals(1, back.all().size());
        assertEquals("в шахте", back.at(where).finds().get(0).place());
        assertEquals(1, back.at(where).content().get("Пластинка"));
    }

    @Test
    void whatWasTakenAndGivenIsNoticedOnce() {
        OwnChests own = new OwnChests();
        own.add(BlockPos.ZERO);
        OwnChests.One one = own.at(BlockPos.ZERO);
        own.left(one, Map.of("Изумруд", 3, "Мак", 1));
        OwnChests.Change change = own.look(one, Map.of("Изумруд", 1, "Ракушка", 2, "Мак", 1));
        assertEquals(Map.of("Изумруд", 2), change.gone());
        assertEquals(Map.of("Ракушка", 2), change.come());
        assertTrue(own.look(one, Map.of("Изумруд", 1, "Ракушка", 2, "Мак", 1)).gone().isEmpty());
    }

    @Test
    void sixChestsAreEnough() {
        OwnChests own = new OwnChests();
        for (int i = 0; i < OwnChests.MOST; i++) {
            assertTrue(own.add(new BlockPos(i, 0, 0)));
        }
        assertFalse(own.add(new BlockPos(99, 0, 0)));
        assertTrue(own.remove(BlockPos.ZERO));
        assertFalse(own.remove(BlockPos.ZERO));
    }
}
