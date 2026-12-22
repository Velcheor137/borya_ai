package net.donila.friend.errand;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.donila.friend.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Sparks over the places Borya speaks about, seen for a few seconds by the player who asked. */
public final class Marks {
    private static final int LONG = 100;
    private static final int OFTEN = 5;
    private static final int MOST = 40;
    private static final List<Mark> shown = new ArrayList<>();

    private record Mark(UUID player, List<BlockPos> where, int until) {
    }

    private Marks() {
    }

    public static void register() {
        Platform.get().events().serverTickEnd(Marks::tick);
        Platform.get().events().serverStopping(server -> shown.clear());
    }

    public static void show(ServerPlayer player, List<BlockPos> where) {
        shown.removeIf(mark -> mark.player().equals(player.getUUID()));
        shown.add(new Mark(player.getUUID(), where.stream().limit(MOST).toList(), player.level().getServer().getTickCount() + LONG));
    }

    private static void tick(MinecraftServer server) {
        if (shown.isEmpty() || server.getTickCount() % OFTEN != 0) {
            return;
        }
        shown.removeIf(mark -> server.getTickCount() > mark.until());
        for (Mark mark : shown) {
            ServerPlayer player = server.getPlayerList().getPlayer(mark.player());
            if (player != null) {
                for (BlockPos p : mark.where()) {
                    for (int up = 0; up < 3; up++) {
                        player.level().sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, false, p.getX() + 0.5, p.getY() + 1.2 + up * 0.7, p.getZ() + 0.5, 2, 0.35, 0.2, 0.35, 0.0);
                    }
                }
            }
        }
    }
}
