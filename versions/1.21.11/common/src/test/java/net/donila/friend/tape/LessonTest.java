package net.donila.friend.tape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LessonTest {
    private static final BlockState FENCE = Blocks.OAK_FENCE.defaultBlockState();
    private static final BlockState TORCH = Blocks.TORCH.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    @BeforeAll
    static void begin() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Lesson lesson() {
        return new Lesson(new UUID(1L, 2L), 0L);
    }

    @Test
    void goesOnWithAFence() {
        Lesson lesson = lesson();
        for (int x = 0; x < 3; x++) {
            lesson.placed(new BlockPos(x, 60, 0), FENCE, x);
        }
        Lesson.Pattern pattern = lesson.pattern();
        assertNotNull(pattern);
        assertEquals(Set.of(new BlockPos(3, 60, 0), new BlockPos(4, 60, 0)), pattern.more(2, p -> AIR).keySet());
    }

    @Test
    void understandsAPostWithATorchOnTop() {
        Lesson lesson = lesson();
        for (int i = 0; i < 3; i++) {
            lesson.placed(new BlockPos(0, 60, i * 4), FENCE, i);
            lesson.placed(new BlockPos(0, 61, i * 4), TORCH, i);
        }
        Map<BlockPos, BlockState> more = lesson.pattern().more(1, p -> AIR);
        assertEquals(Map.of(new BlockPos(0, 60, 12), FENCE, new BlockPos(0, 61, 12), TORCH), more);
    }

    @Test
    void aFenceClimbsWithTheGround() {
        Lesson lesson = lesson();
        for (int x = 0; x < 3; x++) {
            lesson.placed(new BlockPos(x, 60, 0), FENCE, x);
        }
        BlockState stone = Blocks.STONE.defaultBlockState();
        Map<BlockPos, BlockState> more = lesson.pattern().more(1, p -> p.getY() < (p.getX() >= 3 ? 61 : 60) ? stone : AIR);
        assertEquals(Set.of(new BlockPos(3, 61, 0)), more.keySet());
    }

    @Test
    void aMistakeAtTheBeginningAndABrokenBlockDoNotCount() {
        Lesson lesson = lesson();
        lesson.placed(new BlockPos(40, 70, 9), TORCH, 0);
        lesson.placed(new BlockPos(0, 60, 5), FENCE, 0);
        lesson.broken(new BlockPos(0, 60, 5));
        for (int x = 0; x < 3; x++) {
            lesson.placed(new BlockPos(x * 2, 60, 0), FENCE, x);
        }
        assertEquals(new BlockPos(2, 0, 0), lesson.pattern().by());
    }

    @Test
    void seesNothingInAMess() {
        Lesson lesson = lesson();
        assertNull(lesson.pattern());
        lesson.placed(new BlockPos(0, 60, 0), FENCE, 0);
        lesson.placed(new BlockPos(5, 60, 1), FENCE, 0);
        lesson.placed(new BlockPos(2, 60, 7), TORCH, 0);
        assertNull(lesson.pattern());
    }
}
