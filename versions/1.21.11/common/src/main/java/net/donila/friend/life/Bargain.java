package net.donila.friend.life;

/** The arithmetic of a deal, the way the game itself counts it. */
public final class Bargain {
    private Bargain() {
    }

    /**
     * How many times to sell now. A villager who gets more than a half of what he takes asks for more goods after the next restock,
     * and one who already does so is left alone until the price falls.
     *
     * @param all sell as much as he takes, whatever the price is going to be
     */
    public static int times(int uses, int most, int demand, boolean all) {
        int left = Math.max(0, most - uses);
        return all ? left : demand > 0 ? 0 : Math.clamp((most - demand) / 2 - uses, 0, left);
    }

    /** What is added to the price for this player, negative for a discount. @param hero the level of the effect «Hero of the Village», -1 without it */
    public static int change(int reputation, float multiplier, int base, int hero) {
        int change = -(int)Math.floor(reputation * multiplier);
        return hero < 0 ? change : change - Math.max(1, (int)Math.floor((0.3 + 0.0625 * hero) * base));
    }
}
