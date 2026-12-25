package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HabitsTest {
    @BeforeAll
    static void begin() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theStoryKeepsBrightThingsAndTheOrderOfTheDay() {
        List<Day.Fact> facts = List.of(new Day.Fact("рубили", 1, false), new Day.Fact("лава", 2, true), new Day.Fact("грядки", 3, false), new Day.Fact("бой", 4, true));
        assertEquals(List.of("лава", "грядки", "бой"), Day.pick(facts, 3).stream().map(Day.Fact::text).toList());
        assertTrue(Day.pick(List.of(), 3).isEmpty());
    }

    @Test
    void aWishForNowIsNotADream() {
        Dreams dreams = new Dreams();
        assertFalse(dreams.remember("хочу есть", 0).isEmpty());
        assertFalse(dreams.remember("хочу домой", 0).isEmpty());
        assertEquals("", dreams.remember("большой дом у озера", 0));
        assertFalse(dreams.remember("Большой дом у озера", 0).isEmpty());
    }

    @Test
    void fiveDreamsAtMostAndAClosedOneIsGone() {
        Dreams dreams = new Dreams();
        for (String one : List.of("дом у озера", "сад за домом", "мост через реку", "маяк на горе", "корабль в море")) {
            assertEquals("", dreams.remember(one, 0));
        }
        assertFalse(dreams.remember("замок в облаках", 0).isEmpty());
        assertEquals("сад за домом", dreams.close("сад"));
        assertEquals("", dreams.close("вертолёт"));
        assertEquals(4, dreams.words().size());
        assertEquals("рубить_дерево", Dreams.help("большой дом у озера"));
        assertEquals("посадить_саженцы", Dreams.help("вишнёвый сад"));
        assertEquals("", Dreams.help("увидеть море"));
    }

    @Test
    void hisNatureChangesSlowlyAndStartsInTheMiddle() {
        Nature nature = new Nature();
        nature.load(new CompoundTag(), null);
        assertEquals("", nature.words());
        assertEquals(1.0, nature.brave());
        for (int i = 0; i < 100; i++) {
            nature.moves(Nature.Trait.COURAGE, 0.2);
        }
        assertEquals(5.5, nature.value(Nature.Trait.COURAGE), 1.0E-6);
        for (int day = 0; day < 30; day++) {
            nature.nextDay();
            nature.moves(Nature.Trait.COURAGE, 1.0);
        }
        assertEquals(10.0, nature.value(Nature.Trait.COURAGE), 1.0E-6);
        assertEquals(1.1, nature.brave(), 1.0E-6);
        CompoundTag t = new CompoundTag();
        nature.save(t, null);
        Nature again = new Nature();
        again.load(t, null);
        assertEquals(10.0, again.value(Nature.Trait.COURAGE), 1.0E-6);
    }

    @Test
    void thePactTellsWhomToFight() {
        Pact pact = new Pact();
        assertTrue(pact.allows("Крипер creeper", false, () -> false));
        assertTrue(pact.agree("не_трогать", "крипера", 1));
        assertFalse(pact.allows("Крипер creeper", true, () -> true));
        assertTrue(pact.allows("Зомби zombie", false, () -> false));
        assertTrue(pact.agree("рядом", "", 1));
        assertFalse(pact.allows("Зомби zombie", false, () -> false));
        assertTrue(pact.allows("Зомби zombie", false, () -> true));
        assertTrue(pact.agree("не лезть", "", 1));
        assertFalse(pact.allows("Зомби zombie", false, () -> true));
        assertTrue(pact.allows("Зомби zombie", true, () -> false));
        assertFalse(pact.agree("не_трогать", "", 1));
        assertFalse(pact.agree("танцевать", "", 1));
        assertTrue(pact.agree("как_обычно", "", 1));
        assertEquals("", pact.words());
    }

    @Test
    void thePactMaySendHimToAttack() {
        Pact pact = new Pact();
        assertFalse(pact.attack());
        assertTrue(pact.agree("не_лезть", "", 1) && pact.agree("нападать", "", 1));
        assertTrue(pact.attack() && pact.allows("Зомби zombie", false, () -> false), "the last word counts");
        CompoundTag t = new CompoundTag();
        pact.save(t, null);
        Pact again = new Pact();
        again.load(t, null);
        assertTrue(again.attack());
        assertTrue(pact.agree("не_лезть", "", 1));
        assertFalse(pact.attack());
        assertTrue(again.agree("как_обычно", "", 1));
        assertFalse(again.attack());
    }

    @Test
    void theBetIsCountedByTheMod() {
        assertNull(Bet.winner(5, 3, 0, false));
        assertNull(Bet.winner(5, 3, 10, false));
        assertEquals(1, Bet.winner(10, 3, 10, false));
        assertEquals(-1, Bet.winner(2, 3, 0, true));
        assertEquals(0, Bet.winner(3, 3, 0, true));
        assertEquals(Bet.Kind.ORE, Bet.Kind.of("больше угля накопаю"));
        assertEquals(Bet.Kind.MOBS, Bet.Kind.of("зомби"));
        assertNull(Bet.Kind.of("рыбу"));
    }

    @Test
    void theSignFitsItsLines() {
        for (String goal : List.of("за железом", "за саженцами", "за дровами", "за едой", "за рудой")) {
            for (long day = 0; day < 2; day++) {
                assertTrue(Signs.text(goal, day).stream().allMatch(line -> line.length() <= Signs.LINE));
                assertEquals(4, Signs.text(goal, day).size());
            }
        }
    }

    @Test
    void aSortedChestLosesNothing() {
        SimpleContainer box = new SimpleContainer(27);
        for (int slot = 0; slot < 27; slot++) {
            box.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.DIRT : Items.STICK, 10));
        }
        assertTrue(HouseLook.full(box));
        assertEquals(27 - 6, HouseLook.sort(box));
        assertEquals(140, box.countItem(Items.DIRT));
        assertEquals(130, box.countItem(Items.STICK));
        assertFalse(HouseLook.full(box));
    }

    @Test
    void giftsHaveTheirDays() {
        assertTrue(Gifts.anniversary(10) && Gifts.anniversary(50) && Gifts.anniversary(100) && Gifts.anniversary(300));
        assertFalse(Gifts.anniversary(0) || Gifts.anniversary(11));
    }

    @Test
    void namesThePlacesHeFinds() {
        assertEquals("деревня", Finder.kind("в деревне, в лесу"));
        assertEquals("озеро", Finder.kind("у озера"));
        assertEquals("", Finder.kind("под крышей"));
    }
}
