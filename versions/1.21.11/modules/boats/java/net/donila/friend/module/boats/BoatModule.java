package net.donila.friend.module.boats;

import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.module.FriendModule;
import net.donila.friend.module.FriendModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class BoatModule implements FriendModule {
    private static final String PILOT = "mcfriend.boat.pilot:";
    /** He was asked to get out: he does not get in again until the player has left the boat too. */
    private static final String OUT = "mcfriend.boat.out";
    /** The player has got out for a moment only: he keeps the seat for so long. */
    private static final int BRIEF = 100;
    /** Since which tick of his he sits in a boat without a player. */
    private static final Map<BoryaEntity, Integer> LEFT = new WeakHashMap<>();

    public static void registerSettings() {
        FriendModules.define("boats.boardDistance", "3");
        FriendModules.define("boats.leaveDistance", "6");
    }

    @Override
    public String id() {
        return "boats";
    }

    @Override
    public void tick(BoryaEntity borya) {
        String tag = pilotTag(borya);
        if (borya.getVehicle() instanceof AbstractBoat boat) {
            watches(borya, boat, tag);
            return;
        }
        LEFT.remove(borya);
        if (tag != null) {
            borya.removeTag(tag);
        }

        if (borya.isPassenger() || borya.inFaint() || borya.isSleeping() || borya.getTarget() != null) return;
        Player player = borya.tasks().boatCompanion();
        if (player != null && !(player.getVehicle() instanceof AbstractBoat)) {
            borya.removeTag(OUT);
        }
        if (player == null || borya.getTags().contains(OUT) || player.level() != borya.level() || !(player.getVehicle() instanceof AbstractBoat boat)
                || boat instanceof net.minecraft.world.entity.vehicle.boat.Raft
                || boat.getPassengers().size() != 1 || boat.getPassengers().get(0) != player
                || borya.distanceTo(player) > FriendModules.integer("boats.boardDistance", 1, 5)
                || !borya.hasLineOfSight(player)) return;
        if (borya.startRiding(boat)) {
            borya.addTag(PILOT + player.getUUID());
            borya.stop();
            McFriend.LOGGER.info("Боря: сел в лодку к игроку");
        }
    }

    public static boolean passenger(BoryaEntity borya) {
        return borya.getVehicle() instanceof AbstractBoat && pilotTag(borya) != null;
    }

    private static String pilotTag(BoryaEntity borya) {
        for (String tag : borya.getTags()) {
            if (tag.startsWith(PILOT)) {
                try {
                    UUID.fromString(tag.substring(PILOT.length()));
                    return tag;
                } catch (IllegalArgumentException ignored) {
                    // Ignore a malformed tag from edited entity data.
                }
            }
        }
        return null;
    }

    /** Without a player in the boat nobody steers it, and he cannot walk out of it like out of a room. */
    private static void watches(BoryaEntity borya, AbstractBoat boat, String tag) {
        if (boat.getPassengers().stream().anyMatch(Player.class::isInstance)) {
            LEFT.remove(borya);
            return;
        }
        if (tag != null) {
            UUID pilot = UUID.fromString(tag.substring(PILOT.length()));
            if (borya.level().getServer() != null && borya.level().getServer().getPlayerList().getPlayer(pilot) == null) {
                return;
            }
            Player player = borya.level().getPlayerByUUID(pilot);
            boolean near = player != null && player.distanceTo(boat) <= FriendModules.integer("boats.leaveDistance", 3, 32);
            if (near && borya.tickCount - LEFT.computeIfAbsent(borya, one -> one.tickCount) < BRIEF) {
                return;
            }
        }
        leave(borya, false);
    }

    /** He may sit down in the boat of the player again. */
    public static void mayBoard(BoryaEntity borya) {
        borya.removeTag(OUT);
    }

    /**
     * Out of the boat, onto the shore when it is near, otherwise into the water: he can swim.
     *
     * @param stays he was asked to, so he does not get in again at once
     */
    public static void leave(BoryaEntity borya, boolean stays) {
        if (!(borya.getVehicle() instanceof AbstractBoat boat)) {
            return;
        }
        BlockPos landing = landing(borya, boat);
        String tag = pilotTag(borya);
        borya.stopRiding();
        if (landing != null) {
            borya.setPos(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
        }
        if (tag != null) {
            borya.removeTag(tag);
        }
        if (stays) {
            borya.addTag(OUT);
        }
        LEFT.remove(borya);
        McFriend.LOGGER.info("Боря: вылез из лодки {}, {}", landing == null ? "в воду, берега рядом нет" : "на берег", stays ? "попросили" : "игрока в ней нет");
    }

    public static boolean shoreNearby(BoryaEntity borya) {
        return borya.getVehicle() instanceof AbstractBoat boat && landing(borya, boat) != null;
    }

    private static BlockPos landing(BoryaEntity borya, AbstractBoat boat) {
        Level level = borya.level();
        BlockPos origin = boat.blockPosition();
        BlockPos landing = null;
        double nearest = 25.0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -1, -4), origin.offset(4, 2, 4))) {
            double distance = pos.distSqr(origin);
            if (distance >= nearest || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            BlockPos floor = pos.below();
            BlockState ground = level.getBlockState(floor);
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !ground.getFluidState().isEmpty() || ground.is(Blocks.MAGMA_BLOCK)
                    || !ground.isFaceSturdy(level, floor, Direction.UP)) continue;
            double x = pos.getX() + 0.5;
            double y = pos.getY();
            double z = pos.getZ() + 0.5;
            if (!level.noCollision(borya, borya.getBoundingBox().move(x - borya.getX(), y - borya.getY(), z - borya.getZ()))) continue;
            Vec3 landingHead = new Vec3(x, y + borya.getEyeHeight(), z);
            if (level.clip(new ClipContext(borya.getEyePosition(), landingHead,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, borya)).getType() != HitResult.Type.MISS) continue;
            landing = pos.immutable();
            nearest = distance;
        }
        return landing;
    }
}
