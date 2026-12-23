package net.donila.friend.tape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** Areas in words: the size, the form and the place of every part. */
class MeasureTest {
    private static final BlockPos AT = new BlockPos(10, 64, 20);

    @Test
    void readsSizesInAnyWriting() {
        assertEquals(new Measure(Measure.Form.BOX, 5, 5, 3), Measure.of("яма 5x5x3", 0));
        assertEquals(new Measure(Measure.Form.BOX, 5, 6, 3), Measure.of("5 на 6 на 3", 0));
        assertEquals(new Measure(Measure.Form.BOX, 5, 5, 8), Measure.of("участок 5х5", 8));
        assertEquals(new Measure(Measure.Form.WALL, 7, 1, 3), Measure.of("стена 7х3", 0));
        assertEquals(new Measure(Measure.Form.WALLS, 6, 6, 4), Measure.of("стены 6x6x4", 0));
        assertEquals(new Measure(Measure.Form.FLOOR, 5, 5, 1), Measure.of("пол", 5));
        assertEquals(new Measure(Measure.Form.SHAFT, 1, 1, 20), Measure.of("колодец 20", 0));
        assertEquals(new Measure(Measure.Form.STAIRS, 1, 1, 10), Measure.of("лестница вниз 10", 0));
    }

    @Test
    void asksWhenThereIsNoSize() {
        assertNull(Measure.of("", 0));
        assertNull(Measure.of("яма вот тут", 0));
        assertEquals(5, Measure.of("стена", 0).wide(), "a form without a size gets the usual one");
    }

    @Test
    void aPitGoesDownFromTheLookAndABuildingUp() {
        Measure box = Measure.of("5x4x3", 0);
        assertEquals(List.of(new Area.Part(8, 62, 17, 12, 64, 20)), box.parts(AT, Direction.NORTH, true));
        assertEquals(List.of(new Area.Part(8, 64, 17, 12, 66, 20)), box.parts(AT, Direction.NORTH, false));
        assertEquals(60, new Area(box.parts(AT, Direction.EAST, true)).cells());
    }

    @Test
    void wallsHaveNoMiddle() {
        Area walls = new Area(Measure.of("стены 5x5x3", 0).parts(AT, Direction.SOUTH, false));
        assertEquals((25 - 9) * 3, walls.cells());
        assertFalse(walls.has(new BlockPos(10, 65, 22)));
        assertEquals(1, new Area(Measure.of("стены 1x1x1", 0).parts(AT, Direction.SOUTH, false)).cells());
    }

    @Test
    void theRoofNarrowsAndTheStairsGoDown() {
        Area roof = new Area(Measure.of("крыша 5x4", 0).parts(AT, Direction.NORTH, false));
        assertEquals(5 * 4, roof.cells());
        assertEquals(66, roof.top());
        List<Area.Part> stairs = Measure.of("лестница вниз 10", 0).parts(AT, Direction.NORTH, true);
        assertEquals(10, stairs.size());
        assertEquals(55, new Area(stairs).bottom());
        assertEquals(64, new Area(stairs).top(), "nothing above the ground is dug");
    }

    @Test
    void whatIsTooBigIsRefusedByTheTape() {
        assertFalse(Area.wrong(Measure.of("яма 100x100x5", 0).parts(AT, Direction.NORTH, true)).isEmpty());
        assertFalse(Area.wrong(Measure.of("99999999999 на 5", 0).parts(AT, Direction.NORTH, true)).isEmpty());
        assertTrue(Area.wrong(Measure.of("лестница вниз 48", 0).parts(AT, Direction.NORTH, true)).isEmpty());
    }
}
