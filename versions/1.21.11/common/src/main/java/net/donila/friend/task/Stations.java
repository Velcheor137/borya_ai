package net.donila.friend.task;

import java.util.function.Predicate;
import net.donila.friend.craft.Planner;
import net.donila.friend.craft.Recipes;
import net.donila.friend.drop.Toss;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** What he works at besides the crafting table and the plain furnace: finds it nearby, puts up his own and takes it away. */
final class Stations {
    private static final int FAR = 32;
    private static final int FAR_UP = 24;

    private Stations() {
    }

    /** @return {@code null} for the station that is not a block of its own */
    static Block block(Planner.Station station) {
        return switch (station) {
            case TABLE -> Blocks.CRAFTING_TABLE;
            case FURNACE -> Blocks.FURNACE;
            case STONECUTTER -> Blocks.STONECUTTER;
            case SMITHING -> Blocks.SMITHING_TABLE;
            case BREWING -> Blocks.BREWING_STAND;
            case HAND, WATER -> null;
        };
    }

    static boolean is(ServerLevel world, BlockPos p, Planner.Station station) {
        BlockState state = world.getBlockState(p);
        return station == Planner.Station.WATER ? water(state) : state.is(block(station));
    }

    private static boolean water(BlockState state) {
        return state.is(Blocks.WATER) && state.getFluidState().isSource() && state.getFluidState().is(FluidTags.WATER);
    }

    static BlockPos nearest(ServerLevel world, BlockPos where, Planner.Station station, Predicate<BlockPos> fits) {
        return station == Planner.Station.WATER ? nearest(world, where, Stations::water, p -> world.getBlockState(p.above()).isAir() && fits.test(p))
            : nearest(world, where, (BlockState state) -> state.is(block(station)), fits);
    }

    /** A smoker or a blast furnace that takes this thing: twice as fast as the plain one. */
    static BlockPos fastOven(ServerLevel world, BlockPos where, String raw, Predicate<BlockPos> fits) {
        SingleRecipeInput input = new SingleRecipeInput(Recipes.stack(raw));
        boolean smokes = takes(world, RecipeType.SMOKING, input);
        boolean blasts = takes(world, RecipeType.BLASTING, input);
        return !smokes && !blasts ? null
            : nearest(world, where, (BlockState state) -> smokes && state.is(Blocks.SMOKER) || blasts && state.is(Blocks.BLAST_FURNACE), p -> free(world, p) && fits.test(p));
    }

    private static <T extends AbstractCookingRecipe> boolean takes(ServerLevel world, RecipeType<T> type, SingleRecipeInput input) {
        return world.recipeAccess().getRecipeFor(type, input, world).isPresent();
    }

    private static BlockPos nearest(ServerLevel world, BlockPos where, Predicate<BlockState> kind, Predicate<BlockPos> fits) {
        BlockPos best = null;
        double near = FAR * FAR;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int cx = SectionPos.blockToSectionCoord(where.getX() - FAR); cx <= SectionPos.blockToSectionCoord(where.getX() + FAR); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(where.getZ() - FAR); cz <= SectionPos.blockToSectionCoord(where.getZ() + FAR); cz++) {
                LevelChunk chunk = world.getChunkSource().getChunkNow(cx, cz);
                for (int i = 0; chunk != null && i < chunk.getSections().length; i++) {
                    LevelChunkSection section = chunk.getSections()[i];
                    int low = SectionPos.sectionToBlockCoord(chunk.getMinSectionY() + i);
                    if (section.hasOnlyAir() || Math.abs(low + 8 - where.getY()) > FAR_UP || !section.maybeHas(kind)) {
                        continue;
                    }
                    for (int cell = 0; cell < 4096; cell++) {
                        int x = cell & 15;
                        int y = cell >> 8;
                        int z = cell >> 4 & 15;
                        if (kind.test(section.getBlockState(x, y, z))) {
                            p.set(SectionPos.sectionToBlockCoord(cx) + x, low + y, SectionPos.sectionToBlockCoord(cz) + z);
                            double far = p.distSqr(where);
                            if (far < near && fits.test(p)) {
                                near = far;
                                best = p.immutable();
                            }
                        }
                    }
                }
            }
        }
        return best;
    }

    static boolean fast(ServerLevel world, BlockPos p) {
        BlockState state = world.getBlockState(p);
        return state.is(Blocks.SMOKER) || state.is(Blocks.BLAST_FURNACE);
    }

    /** The furnace of any kind. */
    static AbstractFurnaceBlockEntity oven(ServerLevel world, BlockPos p) {
        return p != null && world.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity oven && (fast(world, p) || world.getBlockState(p).is(Blocks.FURNACE)) ? oven : null;
    }

    static BrewingStandBlockEntity stand(ServerLevel world, BlockPos p) {
        return p != null && world.getBlockEntity(p) instanceof BrewingStandBlockEntity stand ? stand : null;
    }

    /** Nothing of anybody's is being cooked there and no hopper takes things away. */
    static boolean free(ServerLevel world, BlockPos p) {
        AbstractFurnaceBlockEntity oven = oven(world, p);
        BrewingStandBlockEntity stand = stand(world, p);
        boolean empty = oven != null ? oven.getItem(Furnace.ENTRANCE).isEmpty() && oven.getItem(Furnace.EXIT).isEmpty()
            : stand != null && stand.getItem(0).isEmpty() && stand.getItem(1).isEmpty() && stand.getItem(2).isEmpty() && stand.getItem(3).isEmpty();
        for (Direction d : Direction.values()) {
            empty = empty && !world.getBlockState(p.relative(d)).is(Blocks.HOPPER);
        }
        return empty;
    }

    /** For how many times there is still fire in the stand. */
    static int fire(ServerLevel world, BrewingStandBlockEntity stand) {
        return stand.saveWithoutMetadata(world.registryAccess()).getByteOr("Fuel", (byte)0) + stand.getItem(4).getCount();
    }

    static boolean brews(ServerLevel world, BrewingStandBlockEntity stand) {
        return stand.saveWithoutMetadata(world.registryAccess()).getShortOr("BrewTime", (short)0) > 0;
    }

    static boolean setDown(BoryaEntity who, ServerLevel world, BlockPos where, Block block) {
        if (!WoodenThings.maySetDown(world, who, where) || Toss.take(who.bag(), new ItemStack(block), 1).isEmpty()) {
            return false;
        }
        if (!world.getBlockState(where).isAir()) {
            world.destroyBlock(where, false, who);
        }
        BlockState state = block.defaultBlockState();
        world.setBlock(where, state, 3);
        world.playSound(null, where, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        who.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    static void takeAway(BoryaEntity who, ServerLevel world, BlockPos where) {
        ItemStack back = new ItemStack(world.getBlockState(where).getBlock());
        who.swing(InteractionHand.MAIN_HAND);
        world.destroyBlock(where, false, who);
        ItemStack rest = who.stow(back);
        if (!rest.isEmpty()) {
            who.spawnAtLocation(world, rest);
        }
    }
}
