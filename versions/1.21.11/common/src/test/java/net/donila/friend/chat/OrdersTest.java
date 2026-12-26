package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.donila.friend.errand.Refusals;
import org.junit.jupiter.api.Test;

/** Requests with several parts, questions with «да» and «нет», the wardrobe, refusals, and whether the words reach every button. */
class OrdersTest {
    private static final UUID YOU = new UUID(1L, 2L);
    /** He does not hear while he lies unconscious or sleeps, and the window opens with a key. */
    private static final Set<String> BY_HAND = Set.of("оживить", "разбудить", "навыки", "пассив", "актив");

    @Test
    void theRestOfTheRequestIsRead() {
        Reply reply = ChatApi.parse("{\"choices\":[{\"finish_reason\":\"tool_calls\",\"message\":{\"tool_calls\":[{\"function\":{\"name\":\"borya_act\","
            + "\"arguments\":\"{\\\"action\\\":\\\"рубить_дерево\\\",\\\"then\\\":\\\"посадить саженцы\\\",\\\"say\\\":\\\"Ладно\\\"}\"}}]}}]}");
        assertEquals("посадить саженцы", reply.call().then());
        assertEquals("", new Reply.Call("узнать", 0, "", "", "").then());
    }

    @Test
    void aLongRequestEndsAfterFourParts() {
        Steps now = Steps.next(null, YOU, "второе, третье", 100);
        assertNotNull(now);
        assertTrue(now.line().contains("второе, третье"));
        for (int i = 2; i <= Steps.MOST; i++) {
            now = Steps.next(now, YOU, "ещё", 5000);
            assertNotNull(now, "part " + i);
            assertEquals(100 + Steps.TICKS, now.until(), "the time is counted from the request");
        }
        assertNull(Steps.next(now, YOU, "ещё", 5000));
        assertNull(Steps.next(null, YOU, "  ", 0));
    }

    @Test
    void plainAnswersNeedNoModel() {
        for (String yes : new String[] {"да", "Да!", "ага", "ну давай", "Боря, да", "хорошо, делай"}) {
            assertEquals(Boolean.TRUE, Confirm.answer(yes), yes);
        }
        for (String no : new String[] {"нет", "Не надо", "да нет", "неа", "нет, нельзя"}) {
            assertEquals(Boolean.FALSE, Confirm.answer(no), no);
        }
        for (String other : new String[] {"", "надо подумать", "да, но поглубже", "не знаю", "давай лучше стену 5 на 5", "сколько уже?"}) {
            assertNull(Confirm.answer(other), other);
        }
    }

    @Test
    void agreesInOtherWordsToo() {
        for (String yes : List.of("Спорим!", "ну давай, спорим", "по рукам", "Пошли, Боря", "идёт", "погнали")) {
            assertEquals(Boolean.TRUE, Confirm.answer(yes), yes);
        }
        for (String other : List.of("не пошли", "пошли домой", "по дереву", "спорим на алмаз")) {
            assertNull(Confirm.answer(other), other);
        }
    }

    @Test
    void aQuestionDoesNotWaitForever() {
        Confirm.ask(new Confirm.Ask(YOU, "Точно?", () -> null, () -> null, 1000 + Confirm.TICKS));
        assertNotNull(Confirm.now(YOU, 1100));
        assertNull(Confirm.now(new UUID(5L, 5L), 1100), "somebody else cannot agree");
        assertNull(Confirm.now(YOU, 1001 + Confirm.TICKS));
        assertNull(Confirm.now(YOU, 1100), "it is gone for good");

        UUID friend = new UUID(6L, 6L);
        Confirm.ask(new Confirm.Ask(YOU, "Точно?", () -> null, () -> null, 1000 + Confirm.TICKS));
        Confirm.ask(new Confirm.Ask(friend, "Копать?", () -> null, () -> null, 1000 + Confirm.TICKS));
        assertEquals("Точно?", Confirm.now(YOU, 1100).question(), "the question to a friend does not push out this one");
        Confirm.clear(YOU);
        assertNull(Confirm.now(YOU, 1100));
        assertEquals("Копать?", Confirm.now(friend, 1100).question());
        Confirm.clear();
    }

    @Test
    void goByYourselfIsAThirdAnswer() {
        for (String line : new String[] {"Сходи сам", "сам", "нет, иди сам", "Боря, потренируйся сам пожалуйста", "давай сам", "иди один без меня", "go by yourself", "你自己去吧"}) {
            assertTrue(Confirm.alone(line), line);
        }
        for (String line : new String[] {"да", "нет", "не ходи сам", "я сам схожу", "сам ты кто", "сделай сам факелы", ""}) {
            assertFalse(Confirm.alone(line), line);
        }
        assertNull(Confirm.answer("давай сам"), "not a plain «да»");
        assertNull(new Confirm.Ask(YOU, "Точно?", () -> null, () -> null, 10).alone(), "to most questions it is no answer");
    }

    @Test
    void whatHeSaidFirstIsKeptForAWhile() {
        OwnWords own = new OwnWords();
        assertTrue(own.take(YOU, 0).isEmpty());
        for (int i = 0; i < 5; i++) {
            own.said(YOU, "фраза " + i, 100 * i, i == 4);
        }
        assertTrue(own.waits(YOU, 400 + OwnWords.ANSWER));
        assertFalse(own.waits(YOU, 401 + OwnWords.ANSWER), "too late for an answer without his name");
        assertFalse(own.waits(new UUID(5L, 5L), 400), "said to somebody else");
        List<OwnWords.Line> fresh = own.take(YOU, 300 + OwnWords.FRESH);
        assertEquals(List.of("фраза 3", "фраза 4"), fresh.stream().map(OwnWords.Line::text).toList(), "old ones are gone");
        assertTrue(fresh.get(1).known() && !fresh.get(0).known());
        assertTrue(own.take(YOU, 400).isEmpty(), "told once");
        own.said(YOU, "ещё", 500, false);
        own.clear(YOU);
        assertFalse(own.waits(YOU, 500));
    }

    @Test
    void theWardrobeUnderstandsWords() {
        assertEquals(Map.of(Looks.HAT, "cap", Looks.HAT_COLOR, "red"), Looks.of("красную кепку", false));
        assertEquals(Map.of(Looks.CLOTHES, "sweater", Looks.CLOTHES_COLOR, "light_blue"), Looks.of("голубой свитер", false));
        assertEquals(Map.of(Looks.SKIN, "ginger"), Looks.of("рыжий", false));
        assertEquals(Map.of(Looks.HAT, "none"), Looks.of("шапку", true));
        assertTrue(Looks.of("железный шлем", false).isEmpty());
        assertTrue(Looks.of(null, false).isEmpty());
    }

    @Test
    void refusalsAreFewAndFresh() {
        Refusals all = new Refusals();
        assertEquals("", all.words(0L));
        for (int i = 0; i < 8; i++) {
            all.add("дело " + i, "причина", 100L * i);
        }
        assertEquals(5, all.fresh(800L).size());
        assertEquals("дело 7", all.fresh(800L).get(0).what());
        all.add("дело 7", "другая причина", 900L);
        assertEquals(5, all.fresh(900L).size(), "the same deed is told once");
        assertTrue(all.words(900L).startsWith("дело 7: другая причина"));
        all.add("пусто", "", 900L);
        assertFalse(all.words(900L).contains("пусто"));
        assertEquals("", all.words(100000L));
    }

    /** A new button in the wheel must not be forgotten: either the words press it, or it is listed as one for the hand. */
    @Test
    void everyButtonOfTheWheelIsReachedByWords() throws IOException {
        String wheel = Files.readString(Path.of("../common/src/main/java/net/donila/friend/wheel/Wheel.java"));
        Set<String> ids = new TreeSet<>();
        Matcher found = Pattern.compile("(?:case|WheelShow\\.Answer\\()\\s*\"([\\p{L}_]+)[\":]").matcher(wheel);
        while (found.find()) {
            ids.add(found.group(1));
        }
        assertTrue(ids.size() > 30, "the source has been read: " + ids);
        Set<String> reached = new TreeSet<>(BY_HAND);
        Arrays.stream(Deed.values()).flatMap(deed -> Arrays.stream(deed.wheel)).forEach(reached::add);
        reached.addAll(Deeds.ANSWERS);
        ids.removeAll(reached);
        assertEquals(Set.of(), ids);
    }

    @Test
    void everyDeedIsInThePrompt() throws IOException {
        String prompt = Files.readString(Path.of("../common/src/main/resources/assets/mcfriend/prompts/borya-system.ru.txt"));
        for (Deed deed : Deed.values()) {
            assertTrue(prompt.contains(deed.id) || deed.wheel.length > 0, deed.id);
        }
    }
}
