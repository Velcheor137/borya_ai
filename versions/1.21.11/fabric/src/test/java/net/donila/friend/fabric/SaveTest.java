package net.donila.friend.fabric;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.donila.friend.chat.Memories;
import net.donila.friend.chat.MemoryTag;
import net.donila.friend.platform.Platform;
import net.donila.friend.wood.Request;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What Borya writes into the world save must come back the same. */
class SaveTest {
    private static final UUID ME = new UUID(1L, 2L);

    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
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
}
