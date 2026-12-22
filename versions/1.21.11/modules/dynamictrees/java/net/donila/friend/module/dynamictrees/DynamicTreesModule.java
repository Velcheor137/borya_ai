package net.donila.friend.module.dynamictrees;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.player.Player;
import java.util.WeakHashMap;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.module.FriendModule;
import net.donila.friend.module.FriendModules;
import net.donila.friend.talk.Remark;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class DynamicTreesModule implements FriendModule {
    private static final String ID = "dynamictrees";
    private static final Map<BoryaEntity, Long> CLEARING = new WeakHashMap<>();

    @Override public String id() { return ID; }

    public static boolean active() {
        return FriendModules.enabled(ID);
    }

    public static boolean branch(BlockState state) {
        return type(state, "BranchBlock");
    }

    public static boolean trunkBase(ServerLevel level, BlockPos pos, BlockState state) {
        return active() && FriendModules.option(ID + ".felling", true)
            && branch(state) && root(level.getBlockState(pos.below()));
    }

    public static boolean seed(Item item) {
        if (!FriendModules.enabled(ID) || !FriendModules.option(ID + ".planting", true)) return false;
        for (Class<?> type = item.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().contains(".dynamictrees.") && type.getSimpleName().equals("Seed")) return true;
        }
        return false;
    }

    public static BlockState sapling(Item item) {
        try {
            Object species = item.getClass().getMethod("getSpecies").invoke(item);
            Object result = species.getClass().getMethod("getSapling").invoke(species);
            if (result instanceof Optional<?>) {
                Object block = ((Optional<?>)result).orElse(null);
                if (block instanceof Block) return ((Block)block).defaultBlockState();
            }
        } catch (ReflectiveOperationException e) {
            McFriend.LOGGER.debug("Could not resolve a dynamic sapling", e);
        }
        return Blocks.AIR.defaultBlockState();
    }

    public static boolean plant(BoryaEntity who, ServerLevel level, BlockPos pos, ItemStack seed) {
        try {
            Method plant = seed.getItem().getClass().getMethod("doPlanting", Level.class,
                BlockPos.class, Player.class, ItemStack.class);
            if (!Boolean.TRUE.equals(plant.invoke(seed.getItem(), level, pos, null, seed))) return false;
            Remark.say2(who, McFriend.id("dynamic_tree_planted"), null);
            who.diary().write(level.getGameTime(), "посадил динамическое дерево",
                "", seed.getHoverName().getString(), 1, "Dynamic Trees");
            return true;
        } catch (ReflectiveOperationException e) {
            McFriend.LOGGER.debug("Could not plant a dynamic sapling", e);
            return false;
        }
    }

    public static boolean leaves(BlockState state) {
        return FriendModules.enabled(ID) && type(state, "DynamicLeavesBlock");
    }

    private static boolean root(BlockState state) {
        // До Dynamic Trees 1.5 (1.20.1 и старше) корневой блок называется RootyBlock,
        // в версиях для 1.21.1 он переименован в SoilBlock (com.dtteam.dynamictrees.block.soil).
        return type(state, "RootyBlock") || type(state, "SoilBlock");
    }

    private static boolean type(BlockState state, String simpleName) {
        for (Class<?> type = state.getBlock().getClass(); type != null; type = type.getSuperclass()) {
            if (type.getSimpleName().equals(simpleName) && type.getName().contains(".dynamictrees.")) return true;
        }
        return false;
    }

    public static boolean waiting(BoryaEntity borya) {
        Long until = CLEARING.get(borya);
        return until != null && until > borya.level().getGameTime();
    }

    public static boolean fell(BoryaEntity borya, ServerLevel level, BlockPos cut, BlockState branch) {
        if (!trunkBase(level, cut, branch) || borya.getMainHandItem().isEmpty()
                || !level.getGameRules().get(GameRules.MOB_GRIEFING)) return false;
        Vec3 aim = new Vec3(cut.getX() + 0.5, cut.getY() + 0.7, cut.getZ() + 0.5);
        BlockHitResult hit = level.clip(new ClipContext(borya.getEyePosition(), aim,
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, borya));
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(cut)
                || !hit.getDirection().getAxis().isHorizontal()) return false;
        Direction side = hit.getDirection();
        BlockPos escape = escape(level, borya.blockPosition(), side);
        if (escape == null) {
            Remark.say2(borya, McFriend.id("dynamic_tree_blocked"), null);
            return false;
        }
        // A tree can be tall, and the mod can vary its crown. Yield to nearby players and mobs.
        AABB fallArea = new AABB(cut).expandTowards(side.getOpposite().getStepX() * 32, 12,
            side.getOpposite().getStepZ() * 32).inflate(5);
        if (!level.getEntitiesOfClass(LivingEntity.class, fallArea, entity -> entity != borya).isEmpty()) return false;

        try {
            Method fell = branch.getBlock().getClass().getMethod("futureBreak",
                BlockState.class, Level.class, BlockPos.class, LivingEntity.class);
            borya.setShiftKeyDown(false);
            borya.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
            fell.invoke(branch.getBlock(), branch, level, cut, borya);
            if (level.getBlockState(cut) == branch) return false;
            Remark.say2(borya, McFriend.id("dynamic_tree_falls"), null);
            if (borya.addTag("mcfriend.dynamic_tree_learned")) {
                borya.diary().write(level.getGameTime(), "научился валить динамические деревья",
                    "", branch.getBlock().getName().getString(), 1, "Dynamic Trees");
            }
            CLEARING.put(borya, level.getGameTime() + 120);
            borya.sendTo(escape);
            return true;
        } catch (ReflectiveOperationException e) {
            McFriend.LOGGER.debug("Could not fell the dynamic tree at {}", cut, e);
            return false;
        }
    }

    @Override
    public void tick(BoryaEntity borya) {
        if (!(borya.level() instanceof ServerLevel level) || borya.tickCount % 5 != 0
                || !FriendModules.option(ID + ".felling", true) || waiting(borya)
                || borya.inFaint() || borya.isSleeping() || borya.isPassenger()) return;
        for (Entity tree : level.getEntities(borya, borya.getBoundingBox().inflate(20),
                entity -> entity.getClass().getName().endsWith("dynamictrees.entity.FallingTreeEntity"))) {
            try {
                Object data = tree.getClass().getMethod("getDestroyData").invoke(tree);
                Direction side = (Direction)data.getClass().getField("toolDir").get(data);
                if (side == null || side.getAxis() == Direction.Axis.Y) continue;
                double x = borya.getX() - tree.getX();
                double z = borya.getZ() - tree.getZ();
                double along = -x * side.getStepX() - z * side.getStepZ();
                double across = Math.abs(x * side.getStepZ() - z * side.getStepX());
                if (along < -1 || across > 3) continue;
                BlockPos safe = escape(level, borya.blockPosition(), side);
                if (safe != null && borya.sendTo(safe)) {
                    CLEARING.put(borya, level.getGameTime() + 60);
                    Remark.say2(borya, McFriend.id("dynamic_tree_falls"), null);
                    return;
                }
            } catch (ReflectiveOperationException e) {
                McFriend.LOGGER.debug("Could not read the falling tree direction", e);
            }
        }
    }

    private static BlockPos escape(ServerLevel level, BlockPos start, Direction away) {
        for (Direction side : new Direction[]{away.getClockWise(), away.getCounterClockWise()}) {
            boolean clear = true;
            BlockPos step = start;
            for (int i = 0; i < 4; i++) {
                step = step.relative(side);
                BlockPos floor = step.below();
                if (!level.hasChunkAt(step) || !level.getWorldBorder().isWithinBounds(step)
                        || !level.isEmptyBlock(step) || !level.isEmptyBlock(step.above())
                        || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                    clear = false;
                    break;
                }
            }
            if (clear) return step;
        }
        return null;
    }
}
