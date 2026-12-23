package net.donila.friend.tape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlueprintTest {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState PLANKS = Blocks.OAK_PLANKS.defaultBlockState();

    @BeforeAll
    static void begin() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Blueprint of(Map<BlockPos, BlockState> cells) {
        return new Blueprint(new UUID(1L, 2L), "minecraft:overworld", "строит", cells);
    }

    @Test
    void takesAwayFromTheTopThenBuildsFromTheGround() {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        cells.put(new BlockPos(0, 1, 0), AIR);
        cells.put(new BlockPos(0, 5, 0), AIR);
        cells.put(new BlockPos(3, 7, 0), PLANKS);
        cells.put(new BlockPos(3, 6, 0), PLANKS);
        Map<BlockPos, BlockState> world = new HashMap<>(Map.of(new BlockPos(0, 1, 0), STONE, new BlockPos(0, 5, 0), STONE));
        Blueprint plan = of(cells);
        int[] heights = {5, 1, 6, 7};
        for (int height : heights) {
            BlockPos next = plan.next(p -> world.getOrDefault(p, AIR), p -> false, BlockPos.ZERO);
            assertEquals(height, next.getY());
            world.put(next, cells.get(next));
        }
        assertNull(plan.next(p -> world.getOrDefault(p, AIR), p -> false, BlockPos.ZERO));
    }

    @Test
    void aWellIsNeverDugPastACellThatHasToWait() {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int y = 0; y < 4; y++) {
            cells.put(new BlockPos(0, y, 0), Blocks.LADDER.defaultBlockState());
        }
        Blueprint well = of(cells);
        well.down = true;
        assertEquals(3, well.next(p -> STONE, p -> false, BlockPos.ZERO).getY());
        assertNull(well.next(p -> STONE, p -> p.getY() == 3, BlockPos.ZERO));
    }

    @Test
    void earthWillDoForGrassAndCobblestoneForStone() {
        assertTrue(Blueprint.materials(Blocks.GRASS_BLOCK.defaultBlockState()).contains(Items.DIRT));
        assertTrue(Blueprint.materials(STONE).contains(Items.COBBLESTONE));
        assertTrue(Blueprint.materials(AIR).isEmpty());
    }

    @Test
    void countsWhatIsStillNeeded() {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        cells.put(BlockPos.ZERO, PLANKS);
        cells.put(new BlockPos(1, 0, 0), PLANKS);
        cells.put(new BlockPos(2, 0, 0), AIR);
        Blueprint plan = of(cells);
        assertEquals(Map.of(Items.OAK_PLANKS, 1), plan.needs(p -> p.equals(BlockPos.ZERO) ? PLANKS : AIR));
    }

    @Test
    void aCopyTurnsWithItsFront() {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        cells.put(new BlockPos(0, 0, 0), PLANKS);
        cells.put(new BlockPos(1, 0, 0), PLANKS);
        cells.put(new BlockPos(2, 0, 0), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        Blueprint copy = of(cells).copy(new UUID(3L, 4L), "minecraft:overworld", new BlockPos(100, 64, 100), Direction.SOUTH, Direction.WEST);
        assertEquals(PLANKS, copy.cells.get(new BlockPos(100, 64, 99)));
        assertEquals(Direction.SOUTH, copy.cells.get(new BlockPos(100, 64, 101)).getValue(StairBlock.FACING));
        assertEquals(3, copy.cells.size());
    }

    @Test
    void isTheSameAfterTheWorldIsLoadedAgain() {
        Blueprint plan = of(Map.of(BlockPos.ZERO, PLANKS, new BlockPos(0, -60, 3), AIR));
        plan.down = true;
        plan.done = 7;
        plan.left.add(BlockPos.ZERO);
        plan.was.put(BlockPos.ZERO, STONE);
        Blueprint again = Blueprint.load(plan.save());
        assertEquals(plan.cells, again.cells);
        assertEquals(plan.was, again.was);
        assertEquals(plan.left, again.left);
        assertEquals(7, again.done);
        assertTrue(again.down);
        assertNull(Blueprint.load(new CompoundTag()));
    }

    @Test
    void aDifferentTurnOfTheSameBlockIsNotReady() {
        BlockState east = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        assertFalse(Blueprint.same(Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST), east));
        assertTrue(Blueprint.same(east, east));
    }
}
