package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MemoriesTest {
    private static final UUID ME = new UUID(1L, 2L);
    private static final String WORLD = "minecraft:overworld";
    private final Memories memories = new Memories();

    @Test
    void latestFavouriteWoodCounts() {
        this.memories.remember(ME, "Игрок любит дуб", "oak", 1L);
        this.memories.remember(ME, "Игрок любит берёзу", "birch", 2L);
        assertEquals("birch", this.memories.favouriteWood(ME));
        assertEquals("", this.memories.favouriteWood(new UUID(3L, 4L)));
        assertEquals(1, this.memories.all().size());
    }

    @Test
    void theSameIsNotWrittenTwice() {
        assertEquals(Memories.Saved.YES, this.memories.remember(ME, "Любит рыбу", "", 1L));
        assertEquals(Memories.Saved.ALREADY, this.memories.remember(ME, "любит рыбу", "", 2L));
    }

    @Test
    void fullMemoryGivesUpSharedStoriesOnly() {
        this.memories.story("Первый дом", 0L);
        for (int i = 1; i < Memories.LIMIT; i++) {
            this.memories.remember(ME, "факт " + i, "", i);
        }
        assertEquals(Memories.Saved.YES, this.memories.remember(ME, "последний", "", 99L));
        assertFalse(this.memories.all().stream().anyMatch(m -> m.kind() == Memories.Kind.SHARED));
        assertEquals(Memories.Saved.FULL, this.memories.remember(ME, "лишний", "", 100L));
    }

    @Test
    void banHoldsInItsPlaceForItsWood() {
        this.memories.ban(ME, "не рубить у дома: берёза", "birch", WORLD, 100, 100, 32, 1L);
        assertTrue(this.memories.banned("birch", WORLD, 110, 110));
        assertFalse(this.memories.banned("oak", WORLD, 110, 110));
        assertFalse(this.memories.banned("birch", WORLD, 200, 100));
        assertFalse(this.memories.banned("birch", "minecraft:the_nether", 110, 110));
        this.memories.ban(ME, "не рубить нигде: любое дерево", "", WORLD, 0, 0, 0, 2L);
        assertTrue(this.memories.banned("oak", "minecraft:the_nether", 9999, 9999));
    }

    @Test
    void forgetsOnlyWhatIsClear() {
        this.memories.remember(ME, "Любит рыбалку утром", "", 1L);
        this.memories.remember(ME, "Любит рыбалку вечером", "", 2L);
        assertNull(this.memories.forget(0, "рыбалку"));
        assertNull(this.memories.forget(77, ""));
        assertNotNull(this.memories.forget(0, "вечером"));
        assertEquals(1, this.memories.all().size());
    }
}
