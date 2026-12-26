package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.donila.friend.fabric.FabricPlatform;
import net.donila.friend.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TalksTest {
    @BeforeAll
    static void begin() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
    }

    private static final UUID ANN = new UUID(0L, 1L);
    private static final UUID BEN = new UUID(0L, 2L);

    private static List<String> words(History history) {
        List<ChatApi.Message> messages = new ArrayList<>();
        history.into(messages);
        return messages.stream().map(ChatApi.Message::text).toList();
    }

    @Test
    void theOlderHalfIsGivenBackWithItsPlayers() {
        History history = new History();
        List<History.Pair> gone = List.of();
        for (int i = 0; i <= History.PAIRS; i++) {
            assertTrue(gone.isEmpty());
            gone = history.add(i % 2 == 0 ? ANN : BEN, "вопрос " + i, "ответ " + i, "");
        }
        assertEquals("вопрос 0", gone.get(0).player());
        assertEquals(History.PAIRS + 1, gone.size() + history.of(ANN).size() + history.of(BEN).size());
        history.forget(ANN);
        assertTrue(history.of(ANN).isEmpty());
        assertFalse(history.of(BEN).isEmpty());
    }

    @Test
    void theHighestPriceIsReadFromTheWords() {
        assertEquals(30, HomeDeeds.most("30"));
        assertEquals(30, HomeDeeds.most("не дороже 30 изумрудов"));
        assertEquals(0, HomeDeeds.most(""));
        assertEquals(0, HomeDeeds.most("подешевле"));
        assertEquals(0, HomeDeeds.most("99999999999"));
    }

    @Test
    void theEndOfTheTalkOutlivesTheWorld() {
        Talks talks = new Talks();
        History history = new History();
        for (int i = 0; i < 8; i++) {
            history.add(ANN, "вопрос " + i, "ответ " + i, "");
        }
        talks.keeps(ANN, history.of(ANN));
        talks.of(ANN).summary = "Любит лошадей.";
        talks.of(ANN).left = "посадить саженцы";
        talks.of(ANN).seen = 5L;
        CompoundTag tag = new CompoundTag();
        talks.save(tag);
        Talks again = new Talks();
        again.load(tag);
        Talks.Talk talk = again.of(ANN);
        assertEquals("Любит лошадей.", talk.summary);
        assertEquals("посадить саженцы", talk.left);
        assertEquals(5L, talk.seen);
        assertEquals(Talks.TAIL, talk.tail.size());
        assertTrue(again.of(BEN).tail.isEmpty(), "what one has said is not for another");

        History next = new History();
        next.restore(ANN, talk.tail, "дней назад: 2");
        next.restore(BEN, List.of(), "дней назад: 2");
        next.add(ANN, "привет", "привет", "");
        assertEquals(Talks.TAIL + 1, next.of(ANN).size(), "the marks around the old talk are not kept");
        assertTrue(words(next).get(0).contains("дней назад: 2") && words(next).contains("вопрос 7"));
        assertFalse(words(next).contains("вопрос 1"));
        List<ChatApi.Message> forBen = new ArrayList<>();
        next.into(forBen, BEN);
        assertEquals(List.of("привет", "привет"), forBen.stream().map(ChatApi.Message::text).toList(), "a friend does not learn what was said before");
    }

    @Test
    void anOldSaveHasNoTalks() {
        Talks talks = new Talks();
        talks.load(new CompoundTag());
        assertEquals("", talks.of(ANN).summary);
        assertEquals(0L, talks.of(ANN).seen);
    }

    @Test
    void theForgottenDoesNotComeBack() {
        Talks talks = new Talks();
        Talks.Talk before = talks.of(ANN);
        before.summary = "Любит лошадей. Завтра экзамен.";
        before.seen = 7L;
        assertFalse(talks.forget(ANN, "рыба"));
        assertFalse(talks.forget(ANN, ""));
        assertTrue(talks.forget(ANN, "Экзамен"));
        assertEquals("Любит лошадей.", talks.of(ANN).summary);
        talks.forget(ANN);
        assertEquals("", talks.of(ANN).summary);
        assertEquals(7L, talks.of(ANN).seen);
        assertNotSame(before, talks.of(ANN), "a summary still on its way must miss it");

        History history = new History();
        history.add(ANN, "у меня экзамен", "Ого.", "");
        history.add(ANN, "пойдём", "Иду.", "");
        assertFalse(history.forget(BEN, "экзамен"));
        assertTrue(history.forget(ANN, "экзамен"));
        assertEquals(List.of("пойдём", "Иду."), words(history));
    }

    @Test
    void withoutAModelTheLatestWordsAreKept() {
        List<History.Pair> gone = List.of(new History.Pair(ANN, "да", "Ага.", ""), new History.Pair(ANN, "мы вчера с братом замок строили", "Ого!", ""));
        String plain = Talks.plain("", gone);
        assertEquals("«мы вчера с братом замок строили».", plain);
        for (int i = 0; i < 40; i++) {
            plain = Talks.plain(plain, List.of(new History.Pair(ANN, "длинная история номер " + i, "", "")));
        }
        assertTrue(plain.length() <= Talks.SUMMARY && plain.startsWith("«") && plain.endsWith("номер 39»."), plain);
    }

    @Test
    void tellsHowLongAgoItWas() {
        assertEquals("меньше часа назад", Talks.ago(1000L));
        assertEquals("часов назад: 5", Talks.ago(5L * 3_600_000L));
        assertEquals("дней назад: 3", Talks.ago(80L * 3_600_000L));
    }

    @Test
    void onlyRussianLinesForAnotherLanguageArePutIntoWords() {
        assertTrue(Interpreter.needed("en_us", "Уже иду."));
        assertFalse(Interpreter.needed("en_us", "Coming!"));
        assertFalse(Interpreter.needed("ru_ru", "Уже иду."));
    }

    @Test
    void knowsHisNameAndPlainWordsInOtherLanguages() {
        assertTrue(Addressee.named("Borya, come here", ""));
        assertTrue(Addressee.named("Hey BORJA!", ""));
        assertTrue(Addressee.named("ボリャ、おいで", "") && Addressee.named("鲍里亚过来", ""));
        assertFalse(Addressee.named("boring game", ""));
        assertTrue(Addressee.stop("Borya, stop!", "") && Addressee.stop("ボリャ、やめて", ""));
        assertFalse(Addressee.stop("stop digging", ""));
        assertTrue(Addressee.look("Borya, look at this"));
        assertEquals(Boolean.TRUE, Confirm.answer("Yes, please"));
        assertEquals(Boolean.FALSE, Confirm.answer("nein"));
        assertEquals(null, Confirm.answer("ok but later"));
    }

    @Test
    void thePromptKeepsToTheLanguageOfThePlayer() throws IOException {
        String persona;
        try (InputStream in = Persona.class.getResourceAsStream("/assets/mcfriend/prompts/borya-system.ru.txt")) {
            persona = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(persona.contains("На языке игрока"));
        assertFalse(persona.contains("Ты не программа"), "he does not lie about it");
    }
}
