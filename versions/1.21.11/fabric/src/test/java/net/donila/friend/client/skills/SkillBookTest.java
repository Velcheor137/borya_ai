package net.donila.friend.client.skills;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.donila.friend.fabric.FabricPlatform;
import net.donila.friend.platform.Platform;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.skills.SkillBook;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The list of skills for the talk says the same as the window. */
class SkillBookTest {
    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
    }

    @AfterEach
    void closeAll() {
        for (String branch : List.of(OpenSkills.BORYA, OpenSkills.FIGHT, OpenSkills.MINE, OpenSkills.GARDEN, OpenSkills.HERD)) {
            OpenSkills.closesBranch(branch);
        }
    }

    @Test
    void namesAndColumnsAreThoseOfTheWindow() {
        for (FightScreen.Node one : FightScreen.NODE) {
            SkillBook.Node same = SkillBook.node(OpenSkills.FIGHT, one.id());
            assertNotNull(same, one.id());
            assertEquals(one.st(), same.st(), one.id());
            assertTrue(FightScreen.NODE.stream().anyMatch(n -> n.toString().contains(same.name())), same.name());
        }
        for (MineScreen.Node one : MineScreen.NODE) {
            SkillBook.Node same = SkillBook.node(OpenSkills.MINE, one.id());
            assertNotNull(same, one.id());
            assertEquals(one.st(), same.st(), one.id());
        }
        for (SkillBook.Node one : SkillBook.ALL) {
            assertTrue(one.prev().isEmpty() || SkillBook.node(one.branch(), one.prev()) != null, one.id());
            assertFalse(one.gives().isBlank(), one.id());
        }
    }

    @Test
    void aSkillIsFoundByItsName() {
        assertEquals("к3", SkillBook.named("железную кирку").id());
        assertEquals("бой", SkillBook.named("бой").id());
        assertEquals("bag_2", SkillBook.named("мешок II").id());
        assertEquals("б2", SkillBook.named("железная броня").id());
        assertNull(SkillBook.named(""));
        assertNull(SkillBook.named("полёты в космос"));
    }

    @Test
    void theReasonNamesWhatIsMissing() {
        assertTrue(SkillBook.why(SkillBook.node(OpenSkills.FIGHT, "м2")).contains("«Бой»"));
        OpenSkills.opens2(OpenSkills.BORYA, "бой");
        assertTrue(SkillBook.why(SkillBook.node(OpenSkills.FIGHT, "м2")).contains("«Деревянный меч»"));
        OpenSkills.opens2(OpenSkills.FIGHT, "м1");
        assertTrue(SkillBook.needs(SkillBook.node(OpenSkills.FIGHT, "м2")).contains("ещё навыков"), "the wall counts too");
        assertTrue(SkillBook.why(SkillBook.node(OpenSkills.FIGHT, "м1")).contains("уже открыт"));
    }

    @Test
    void withoutPointsNothingIsBought() {
        SkillBook.Node fight = SkillBook.node(OpenSkills.BORYA, "бой");
        assertEquals(0, SkillBook.points(OpenSkills.BORYA));
        assertTrue(SkillBook.why(fight).contains("нет свободных очков"));
        assertFalse(SkillBook.buy(fight, null));
        assertFalse(SkillBook.open(fight));
    }

    @Test
    void adviceBeginsWithWhatWasRefused() {
        List<SkillBook.Node> advice = SkillBook.advice(List.of("носить это он не умеет, нужен навык «Железная и золотая броня»"));
        assertEquals("б2", advice.get(0).id());
        assertTrue(advice.size() <= 3);
        assertTrue(SkillBook.advice(List.of()).size() <= 3);
    }
}
