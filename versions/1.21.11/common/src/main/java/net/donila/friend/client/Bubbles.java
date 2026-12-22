package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import java.util.HashMap;
import java.util.Map;
import net.donila.friend.talk.Bubble;
import net.donila.friend.talk.Sounds;
import net.donila.friend.talk.Speaks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** The voice of a line. Its words are in the chat. */
@ClientOnly
public final class Bubbles {
    private static final Map<Integer, Integer> WILL_SAY = new HashMap<>();

    private Bubbles() {
    }

    public static void listen(Minecraft game) {
        if (game.player != null && game.level != null) {
            for (Entity nearby : game.level.entitiesForRendering()) {
                if (nearby instanceof Speaks say && !(nearby.distanceToSqr(game.player) > 1024.0)) {
                    Bubble cloud = say.bubble();
                    int number = cloud.number();
                    Integer was = WILL_SAY.put(nearby.getId(), number);
                    if (was != null && was != number && (!cloud.textForClient().isEmpty() || "мурчит".equals(cloud.mood()))) {
                        Sounds.meow(nearby, cloud.mood());
                    }
                }
            }
        }
    }
}
