package net.donila.friend.task;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class SortingTest {
    @Test
    void givesEveryPageItsOwnChest() {
        assertArrayEquals(new int[] {0, 0, 1, 2, 2}, Sorting.spread(new int[] {1, 1, 4, 7, 7}, new int[] {27, 27, 27}));
    }

    @Test
    void sharesAChestWhenThereAreTooFew() {
        assertArrayEquals(new int[] {0, 1, 1}, Sorting.spread(new int[] {1, 2, 3}, new int[] {27, 27}));
        assertArrayEquals(new int[] {0, 0, 0}, Sorting.spread(new int[] {1, 2, 3}, new int[] {27}));
    }

    @Test
    void packsTightlyWhenTheChestsAreFull() {
        assertArrayEquals(new int[] {0, 0, 0, 1, 1, 1}, Sorting.spread(new int[] {1, 2, 2, 2, 3, 3}, new int[] {3, 3}));
        assertArrayEquals(new int[] {0, 0, 1, 1, 1}, Sorting.spread(new int[] {1, 1, 1, 1, 1}, new int[] {2, 3}));
    }

    @Test
    void hasNothingToDoWithEmptyChests() {
        assertArrayEquals(new int[0], Sorting.spread(new int[0], new int[] {27}));
        assertArrayEquals(new int[0], Sorting.spread(new int[0], new int[0]));
    }
}
