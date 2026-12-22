package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatWordsTest {
    @Test
    void hearsHisNameOnlyAsAWord() {
        assertTrue(Addressee.named("Боря, привет", ""));
        assertTrue(Addressee.named("ну ты и БОРЬКА!", ""));
        assertTrue(Addressee.named("Рыжий, иди сюда", "Рыжий"));
        assertFalse(Addressee.named("идёт борьба", ""));
        assertFalse(Addressee.named("привет всем", ""));
        assertFalse(Addressee.named(null, null));
    }

    @Test
    void stopIsAWholeOrder() {
        assertTrue(Addressee.stop("Борь, хватит!", ""));
        assertTrue(Addressee.stop("ну всё, стоп", ""));
        assertFalse(Addressee.stop("хватит рубить", ""));
        assertFalse(Addressee.stop("не останавливайся", ""));
        assertFalse(Addressee.stop("Боря", ""));
    }

    @Test
    void noticesARequestToLook() {
        assertTrue(Addressee.look("Боря, смотри, сколько коров"));
        assertFalse(Addressee.look("Боря, пойдём"));
    }

    @Test
    void namesWood() {
        assertEquals("birch", ChatText.wood("берёзы"));
        assertEquals("dark_oak", ChatText.wood("Тёмный дуб"));
        assertEquals("dark_oak", ChatText.wood("dark_oak"));
        assertEquals("oak", ChatText.wood("дубовые"));
        assertEquals("spruce", ChatText.wood("ёлки"));
        assertEquals("", ChatText.wood("если сделали"));
        assertEquals("", ChatText.wood(null));
    }

    @Test
    void shortensLongText() {
        assertEquals("а б", ChatText.shorten("  а \n б ", 10));
        assertEquals(5, ChatText.shorten("абвгдежз", 5).length());
        assertEquals("", ChatText.shorten(null, 5));
    }

    @Test
    void agreesToCountOnlyWithTheSkillAndTheAxe() {
        assertTrue(WoodOrder.objection(3, 5, 10).contains("не умею"));
        assertTrue(WoodOrder.objection(4, 3, 10).contains("топор"));
        assertEquals("", WoodOrder.objection(4, 4, 64));
        assertTrue(WoodOrder.objection(4, 4, 65).contains("64"));
        assertEquals("", WoodOrder.objection(5, 5, 128));
        assertTrue(WoodOrder.objection(5, 5, 129).contains("128"));
    }

    @Test
    void historyDropsTheOlderHalf() {
        History history = new History();
        for (int i = 0; i <= History.PAIRS; i++) {
            history.add("вопрос " + i, "ответ " + i, "");
        }
        List<ChatApi.Message> messages = new ArrayList<>();
        history.into(messages);
        assertTrue(messages.size() <= History.PAIRS * 2);
        assertEquals("ответ " + History.PAIRS, messages.get(messages.size() - 1).text());
        assertFalse(messages.stream().anyMatch(m -> m.text().equals("вопрос 0")));
    }

    @Test
    void historyKeepsTheLastLineHoweverLong() {
        History history = new History();
        history.add("а", "б", "");
        history.add("в".repeat(History.TOKENS * 4), "", "дело");
        List<ChatApi.Message> messages = new ArrayList<>();
        history.into(messages);
        assertEquals(List.of("user", "system"), messages.stream().map(ChatApi.Message::role).toList());
    }
}
