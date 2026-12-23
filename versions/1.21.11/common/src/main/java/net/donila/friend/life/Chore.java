package net.donila.friend.life;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;

/**
 * A little thing to do at one place: put a torch, close a door, feed a cat. Not saved: it is thought of again another day.
 *
 * @param still whether it still makes sense, asked on the way and at the place
 */
public record Chore(String name, BlockPos where, double near, long until, BooleanSupplier still, Runnable act) {
}
