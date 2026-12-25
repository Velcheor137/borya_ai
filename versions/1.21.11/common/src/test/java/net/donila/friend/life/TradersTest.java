package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class TradersTest {
    private static final String WORLD = "minecraft:overworld";

    /** The rule of the game: demand += uses - (most - uses) at every restock. */
    private static int demand(int demand, int uses, int most) {
        return demand + uses - (most - uses);
    }

    @Test
    void sellsAsMuchAsLeavesThePriceAlone() {
        assertEquals(8, Bargain.times(0, 16, 0, false));
        assertEquals(5, Bargain.times(3, 16, 0, false));
        assertEquals(0, Bargain.times(8, 16, 0, false));
        assertEquals(16, Bargain.times(0, 16, -16, false), "nobody has sold him anything for a day");
        assertEquals(0, Bargain.times(0, 16, 5, false), "the price is up already");
        for (int demand = -40; demand <= 0; demand++) {
            for (int uses = 0; uses <= 16; uses++) {
                int times = Bargain.times(uses, 16, demand, false);
                assertTrue(times == 0 || demand(demand, uses + times, 16) <= 0, "the price goes up: " + demand + ", " + uses);
            }
        }
    }

    @Test
    void sellsAllHeTakesWhenThePlayerWantsIt() {
        assertEquals(16, Bargain.times(0, 16, 9, true));
        assertEquals(1, Bargain.times(15, 16, 0, true));
        assertEquals(0, Bargain.times(16, 16, 0, true), "nothing left");
        assertEquals(0, Bargain.times(20, 16, 0, true));
    }

    @Test
    void thePriceDependsOnThePlayer() {
        assertEquals(0, Bargain.change(0, 0.05F, 20, -1));
        assertEquals(-5, Bargain.change(100, 0.05F, 20, -1));
        assertEquals(5, Bargain.change(-100, 0.05F, 20, -1), "he has hurt somebody");
        assertEquals(-6, Bargain.change(0, 0.05F, 20, 0), "a hero of the village");
        assertEquals(-1, Bargain.change(0, 0.05F, 1, 0), "at least one");
    }

    @Test
    void knowsAThingByIdAndByName() {
        assertTrue(Traders.is("enchanted_book:mending", "enchanted_book:mending", "Зачарованная книга (Починка)"));
        assertTrue(Traders.is("minecraft:enchanted_book_silk_touch", "enchanted_book:silk_touch", ""));
        assertTrue(Traders.is("mending", "enchanted_book:mending", ""));
        assertTrue(Traders.is("починку", "enchanted_book:mending", "Зачарованная книга (Починка)"));
        assertTrue(Traders.is("enchanted_book", "enchanted_book:mending", ""));
        assertTrue(Traders.is("хлеб", "bread", "Хлеб ×6"));
        assertFalse(Traders.is("enchanted_book:mending", "enchanted_book:unbreaking", "Зачарованная книга (Прочность III)"));
        assertFalse(Traders.is("arrow", "tipped_arrow", "Tipped Arrow"), "a thing of the game is only itself");
        assertFalse(Traders.is("", "bread", "Хлеб"));
    }

    private static CompoundTag trader(UUID id, int x, String thing) {
        CompoundTag p = new CompoundTag();
        p.putString("id", id.toString());
        p.putString("job", "Библиотекарь");
        p.putInt("level", 2);
        p.putString("world", WORLD);
        p.putLong("at", new BlockPos(x, 64, 0).asLong());
        ListTag deals = new ListTag();
        CompoundTag d = new CompoundTag();
        d.putBoolean("sells", true);
        d.putString("id", thing);
        d.putString("pays", "Изумруд ×12");
        d.putString("gets", thing);
        deals.add(d);
        p.put("deals", deals);
        return p;
    }

    @Test
    void remembersWhoSellsWhat() {
        CompoundTag t = new CompoundTag();
        ListTag list = new ListTag();
        list.add(trader(new UUID(1L, 1L), 200, "bread"));
        list.add(trader(new UUID(1L, 2L), 50, "bread"));
        list.add(trader(new UUID(1L, 3L), 10, "enchanted_book:mending"));
        CompoundTag broken = trader(new UUID(1L, 4L), 1, "bread");
        broken.putString("id", "не id");
        list.add(broken);
        t.put("traders", list);
        Traders traders = new Traders();
        traders.load(t, null);
        CompoundTag again = new CompoundTag();
        traders.save(again, null);
        Traders read = new Traders();
        read.load(again, null);
        assertEquals(traders.all(), read.all());
        assertEquals(3, read.all().size());
        assertEquals(50, read.seller("bread", WORLD, BlockPos.ZERO).at().getX(), "the nearest one");
        assertNull(read.seller("bread", "minecraft:the_nether", BlockPos.ZERO));
        assertNull(read.seller("cake", WORLD, BlockPos.ZERO));
        assertTrue(read.about("mending", WORLD, BlockPos.ZERO).contains("Изумруд ×12"));
        assertFalse(read.about("mending", WORLD, BlockPos.ZERO).contains("bread"));
        assertTrue(new Traders().about("", WORLD, BlockPos.ZERO).contains("пока не знает"));
    }

    @Test
    void theOrderIsKeptAndGrowsOld() {
        TradeOrder order = new TradeOrder(new UUID(5L, 6L), true, "wheat", 40, false, 7L);
        order.fetched = true;
        order.done = 20;
        order.emeralds = 1;
        TradeOrder read = TradeOrder.load(order.save());
        assertEquals(order.whose, read.whose);
        assertEquals("wheat", read.what);
        assertEquals(20, read.left());
        assertEquals(1, read.emeralds);
        assertTrue(read.sells && read.fetched && !read.all);
        assertFalse(read.old(9L));
        assertTrue(read.old(10L));
        assertEquals(Integer.MAX_VALUE, new TradeOrder(order.whose, true, "", 0, false, 0L).left());
        assertNull(TradeOrder.load(new CompoundTag()));
    }
}
