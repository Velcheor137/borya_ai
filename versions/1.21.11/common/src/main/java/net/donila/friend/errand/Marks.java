package net.donila.friend.errand;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.donila.friend.platform.Platform;
import net.donila.friend.tape.Area;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Sparks over the places Borya speaks about, seen for a few seconds by the player who asked. */
public final class Marks {
    private static final int LONG = 100;
    private static final int OFTEN = 5;
    private static final int MOST = 40;
    private static final int MOST_EDGES = 400;
    private static final List<Mark> shown = new ArrayList<>();

    private record Mark(UUID player, List<BlockPos> where, int until, boolean frame) {
        Mark(UUID player, List<BlockPos> where, int until) {
            this(player, where, until, false);
        }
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

    /** The edges of an area, until {@code ticks} have passed or something else is shown. */
    public static void frame(ServerPlayer player, List<Area.Part> parts, int ticks) {
        Set<BlockPos> edges = new LinkedHashSet<>();
        for (Area.Part part : parts) {
            for (int x = part.x1(); x <= part.x2() + 1; x++) {
                for (int y = part.y1(); y <= part.y2() + 1; y++) {
                    for (int z = part.z1(); z <= part.z2() + 1; z++) {
                        int on = (x == part.x1() || x == part.x2() + 1 ? 1 : 0) + (y == part.y1() || y == part.y2() + 1 ? 1 : 0) + (z == part.z1() || z == part.z2() + 1 ? 1 : 0);
                        if (on >= 2 && edges.size() < MOST_EDGES) {
                            edges.add(new BlockPos(x, y, z));
                        }
                    }
                }
            }
        }
        shown.removeIf(mark -> mark.player().equals(player.getUUID()));
        shown.add(new Mark(player.getUUID(), List.copyOf(edges), player.level().getServer().getTickCount() + ticks, true));
    }

    public static void hide(ServerPlayer player) {
        shown.removeIf(mark -> mark.player().equals(player.getUUID()));
    }

    private static void tick(MinecraftServer server) {
        if (shown.isEmpty() || server.getTickCount() % OFTEN != 0) {
            return;
        }
        shown.removeIf(mark -> server.getTickCount() > mark.until());
        for (Mark mark : shown) {
            ServerPlayer player = server.getPlayerList().getPlayer(mark.player());
            if (player != null && mark.frame()) {
                for (BlockPos p : mark.where()) {
                    player.level().sendParticles(player, ParticleTypes.END_ROD, true, false, p.getX(), p.getY(), p.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                }
            } else if (player != null) {
                for (BlockPos p : mark.where()) {
                    for (int up = 0; up < 3; up++) {
                        player.level().sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, false, p.getX() + 0.5, p.getY() + 1.2 + up * 0.7, p.getZ() + 0.5, 2, 0.35, 0.2, 0.35, 0.0);
                    }
                }
            }
        }
    }
}
