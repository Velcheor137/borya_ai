package net.donila.friend.skills;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FriendshipTest {
    @Test
    void everyStepTakesMoreThanTheOneBefore() {
        assertEquals(1, Friendship.tier(0));
        assertEquals(1, Friendship.tier(4));
        assertEquals(2, Friendship.tier(5));
        assertEquals(4, Friendship.tier(35));
        assertEquals(5, Friendship.tier(70));
        assertEquals(5, Friendship.tier(1000));
    }

    @Test
    void theRingFillsFromStepToStep() {
        assertEquals(0.0F, Friendship.share(0));
        assertEquals(0.8F, Friendship.share(4), 0.001F);
        assertEquals(0.0F, Friendship.share(5));
        assertEquals(1.0F, Friendship.share(70));
    }
}
