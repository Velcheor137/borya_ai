package net.donila.friend.fabric;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.donila.friend.chat.Memories;
import net.donila.friend.chat.MemoryTag;
import net.donila.friend.errand.Errand;
import net.donila.friend.errand.Reminders;
import net.donila.friend.errand.Things;
import net.donila.friend.platform.Platform;
import net.donila.friend.wood.Request;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What Borya writes into the world save must come back the same. */
class SaveTest {
    private static final UUID ME = new UUID(1L, 2L);
    private static RegistryAccess game;

    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
        game = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @Test
    void memoriesSurvive() {
        Memories memories = new Memories();
        memories.remember(ME, "Игрок любит дуб", "oak", 5L);
        memories.story("Боря упал в обморок", 6L);
        memories.ban(ME, "не рубить у дома: берёза", "birch", "minecraft:overworld", 100, -100, 32, 7L);
        CompoundTag tag = new CompoundTag();
        MemoryTag.save(memories, tag);
        Memories back = new Memories();
        MemoryTag.load(back, tag);
        assertEquals(memories.all(), back.all());

        MemoryTag.load(back, new CompoundTag());
        assertTrue(back.all().isEmpty());
    }

    @Test
    void everyStepOfChoppingSurvives() {
        for (Request.Step step : Request.Step.values()) {
            Request r = new Request(ME, new BlockPos(1, 64, -3));
            r.step2 = step;
            r.howMany = 20;
            r.chopped = 7;
            r.exact = 20;
            r.species = "birch";
            Request back = Request.load(r.save());
            assertEquals(step, back.step2);
            assertEquals(20, back.howMany);
            assertEquals(7, back.chopped);
            assertEquals(20, back.exact);
            assertEquals("birch", back.species);
        }
    }

    @Test
    void anOldSaveHasNoExactNumber() {
        CompoundTag old = new Request(ME, BlockPos.ZERO).save();
        old.remove("exact");
        old.remove("species");
        Request back = Request.load(old);
        assertEquals(0, back.exact);
        assertEquals("", back.species);
    }

    @Test
    void errandSurvivesTheSave() {
        Errand e = new Errand(Errand.Kind.GATHER, ME);
        e.what = "саженцы";
        e.number = 7;
        e.place = new BlockPos(-120, 64, 900);
        e.radius = 12;
        e.keep = true;
        e.add(new ItemStack(Items.STICK, 40));
        e.add(new ItemStack(Items.STICK, 40));
        e.spent = 55;
        e.unreached = 1;
        e.waitTo = 9000L;
        Errand same = Errand.load(e.save(game), game);
        assertNotNull(same);
        assertEquals(Errand.Kind.GATHER, same.kind);
        assertEquals(ME, same.whose);
        assertEquals("саженцы", same.what);
        assertEquals(7, same.number);
        assertEquals(e.place, same.place);
        assertEquals(12, same.radius);
        assertTrue(same.keep);
        assertFalse(same.carrying);
        assertEquals(55, same.spent);
        assertEquals(80, same.taken);
        assertEquals(1, same.got.size());
        assertEquals(80, same.got.get(0).getCount());
        assertEquals(1, same.unreached);
        assertEquals(9000L, same.waitTo);
    }

    @Test
    void unknownErrandIsDropped() {
        CompoundTag t = new Errand(Errand.Kind.COME, ME).save(game);
        t.putString("kind", "FLY");
        assertNull(Errand.load(t, game));
        assertNull(Errand.load(new CompoundTag(), game));
    }

    @Test
    void woodAreaSurvivesTheSaveAndOldOrdersHaveNone() {
        Request order = new Request(ME, BlockPos.ZERO);
        assertNull(Request.load(order.save()).area);
        assertTrue(Request.load(order.save()).inArea(new BlockPos(500, 70, 500)));

        order.area = new BlockPos(10, 70, 10);
        order.areaRadius = 5;
        order.saplings = true;
        Request same = Request.load(order.save());
        assertEquals(order.area, same.area);
        assertTrue(same.saplings);
        assertFalse(same.single);
        assertTrue(same.inArea(new BlockPos(13, 90, 14)));
        assertFalse(same.inArea(new BlockPos(14, 70, 14)));
    }

    @Test
    void remindsOnceAndInTime() {
        Reminders r = new Reminders();
        assertTrue(r.add(ME, "печка", 2, 100L));
        CompoundTag t = new CompoundTag();
        r.save(t);
        Reminders same = new Reminders();
        same.load(t);
        assertNull(same.due(ME, 100L + 2 * Reminders.MINUTE - 1));
        assertNull(same.due(new UUID(5, 5), 1_000_000L));
        assertEquals("печка", same.due(ME, 100L + 2 * Reminders.MINUTE).text());
        assertNull(same.due(ME, 1_000_000L));
    }

    @Test
    void picksThingsByTheirNames() {
        assertTrue(Things.filter("diamond pickaxe").test(new ItemStack(Items.DIAMOND_PICKAXE)));
        assertFalse(Things.filter("diamond pickaxe").test(new ItemStack(Items.IRON_PICKAXE)));
        assertTrue(Things.filter("руда").test(new ItemStack(Items.RAW_IRON)));
        assertFalse(Things.filter("руда").test(new ItemStack(Items.STICK)));
        assertTrue(Things.filter("еда").test(new ItemStack(Items.BREAD)));
        assertTrue(Things.filter("").test(new ItemStack(Items.STICK)));
        assertFalse(Things.filter("").test(ItemStack.EMPTY));
    }
}
