package net.donila.friend.task;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.donila.friend.entity.BoryaEntity;
import org.junit.jupiter.api.Test;

class TornWorkTest {
    private record Work(String name, int rank) implements Task {
        @Override
        public boolean claims(BoryaEntity who) {
            return true;
        }

        @Override
        public void begin(BoryaEntity who) {
        }

        @Override
        public void tick(BoryaEntity who) {
        }

        @Override
        public void end(BoryaEntity who) {
        }

        @Override
        public boolean done(BoryaEntity who) {
            return false;
        }
    }

    private static final Task FIGHT = new Work("дерётся", 56);
    private static final Task FARM = new Work("ферма", 2);
    private static final Task WOOD = new Work("дрова", 2);
    private static final Task PLOT = new Work("участок", 1);
    private static final Task IDLE = new Work("ничего", 0);
    private static final List<Task> ALL = List.of(FIGHT, FARM, WOOD, PLOT, IDLE);

    @Test
    void goesOnWithTheWorkHeWasTornFrom() {
        assertEquals(List.of(FIGHT, WOOD, FARM, PLOT, IDLE), Tasks.resumed(ALL, WOOD));
    }

    @Test
    void whatIsMoreImportantStillGoesFirst() {
        assertEquals(List.of(FIGHT, FARM, WOOD, PLOT, IDLE), Tasks.resumed(ALL, PLOT));
        assertEquals(ALL, Tasks.resumed(ALL, FARM));
    }
}
