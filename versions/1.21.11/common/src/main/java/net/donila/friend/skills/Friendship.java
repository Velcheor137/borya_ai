package net.donila.friend.skills;

import java.util.ArrayList;
import java.util.List;

/** It grows by itself from what the player and Borya do together: a gift, an evening by the fire, a fight side by side. Nothing is bought for it. */
public final class Friendship {
    public static final String BRANCH = "friend";
    private static final int[] TIERS = {0, 5, 15, 35, 70};

    private Friendship() {
    }

    static int tier(int points) {
        int tier = 1;
        while (tier < TIERS.length && points >= TIERS[tier]) {
            tier++;
        }
        return tier;
    }

    /** How much of the way to the next step is behind, from zero to one. */
    static float share(int points) {
        int tier = tier(points);
        return tier == TIERS.length ? 1.0F : (float)(points - TIERS[tier - 1]) / (TIERS[tier] - TIERS[tier - 1]);
    }

    public static int earned() {
        return WorldSkills.get().earnedFriend;
    }

    public static float share() {
        return share(earned());
    }

    /** Every kind counts once a day. @return {@code true} when the next step is reached */
    public static synchronized boolean grows(long day, String what, int points) {
        WorldSkills p = WorldSkills.get();
        List<String> today = day == p.friendDay ? new ArrayList<>(p.friendToday) : new ArrayList<>();
        if (today.contains(what)) {
            return false;
        }
        today.add(what);
        int was = tier(p.earnedFriend);
        p.friendDay = day;
        p.friendToday = List.copyOf(today);
        p.earnedFriend += points;
        p.changed();
        return tier(p.earnedFriend) > was;
    }

    static void setDown(int tier) {
        WorldSkills p = WorldSkills.get();
        p.earnedFriend = TIERS[tier - 1];
        p.tierFriendShow = tier;
        p.changed();
    }
}
