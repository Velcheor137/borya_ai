package net.donila.friend.errand;

import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.life.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where the player stood and looked when they spoke: the answer comes seconds later, and they have turned away by then.
 *
 * @param radius chosen with the mouse wheel, zero when the player has only named the place
 */
public record Moment(BlockPos look, BlockPos player, int radius) {
    public static final String LOOK = "куда_смотрит_игрок";
    public static final String PLAYER = "около_игрока";
    public static final String BORYA = "около_бори";
    public static final String HOME = "дом";
    private static final double FAR = 32.0;

    public static Moment of(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        var hit = player.level().clip(
            new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)
        );
        return new Moment(hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().immutable() : null, player.blockPosition().immutable(), 0);
    }

    /** The named place, or {@code null} when there is no home yet. A look into the sky means the place where the player stands. */
    public BlockPos place(String word, BoryaEntity borya) {
        return switch (word) {
            case LOOK -> this.look == null ? this.player : this.look;
            case PLAYER -> this.player;
            case HOME -> {
                HomeMemory.Home home = borya.home().home();
                yield home == null ? null : HomeMemory.floor(borya.level(), home, borya.getBbHeight());
            }
            default -> {
                // Any other word is the name of a place he knows: «склад».
                Places.Place named = borya.life().places.find(word, borya.level().dimension().identifier().toString(), this.player);
                yield named == null ? borya.blockPosition() : named.at();
            }
        };
    }
}
