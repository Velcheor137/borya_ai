package net.donila.friend.errand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ErrandTest {
    private static final UUID WHO = UUID.fromString("00000000-0000-0001-0000-000000000002");

    @Test
    void knowsGroupsOfThings() {
        assertEquals("саженцы", Things.group("саженцы дуба"));
        assertEquals("брёвна", Things.group("все дрова"));
        assertEquals("еда", Things.group("Еду"));
        assertEquals(Things.ALL, Things.group("всё"));
        assertEquals(Things.ALL, Things.group(""));
        assertEquals(Things.ALL, Things.group(null));
        assertEquals("", Things.group("алмазная кирка"));
        assertEquals("", Things.group("едкая слизь"));
    }

    @Test
    void namesDoNotDependOnTheEnding() {
        assertTrue(Things.named("алмазную кирку", "Алмазная кирка"));
        assertTrue(Things.named("берёзы", "Саженец березы"));
        assertTrue(Things.named("палку", "Палка"));
        assertTrue(Things.named("oak", "Oak Sapling"));
        assertFalse(Things.named("кирка", "Кирпич"));
        assertFalse(Things.named("железная кирка", "Алмазная кирка"));
        assertFalse(Things.named("", "Палка"));
    }

    @Test
    void remindersAreLimited() {
        Reminders r = new Reminders();
        for (int i = 0; i < Reminders.MOST; i++) {
            assertTrue(r.add(WHO, "дело " + i, 1, 0L));
        }
        assertFalse(r.add(WHO, "лишнее", 1, 0L));
    }

    @Test
    void playsFair() {
        assertEquals("Орёл!", Lot.play("монетка", 0, most -> 0));
        assertEquals("Выпало 6.", Lot.play("Кубик", 0, most -> most - 1));
        assertEquals("Выпало 20.", Lot.play("кубик", 20, most -> most - 1));
        assertTrue(Lot.play("ножницы", 0, most -> 0).contains("Я выиграл"));
        assertTrue(Lot.play("бумага", 0, most -> 0).contains("Ты выиграл"));
        assertTrue(Lot.play("камень", 0, most -> 0).contains("Ничья"));
        assertEquals("", Lot.play("рулетка", 0, most -> 0));
    }
}
