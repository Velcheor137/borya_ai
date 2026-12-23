package net.donila.friend.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WayTest {
    @Test
    void namesTheSideTheDistanceAndTheHeight() {
        assertEquals("на север, блоков 140, ниже на 40", ChatText.way(0.0, -40.0, -140.0));
        assertEquals("на юг, блоков 10", ChatText.way(0.0, 1.0, 10.0));
        assertEquals("на восток, блоков 10, выше на 5", ChatText.way(10.0, 5.0, 0.0));
        assertEquals("на запад, блоков 10", ChatText.way(-10.0, 0.0, 0.1));
        assertEquals("на северо-запад, блоков 14", ChatText.way(-10.0, 0.0, -10.0));
        assertEquals("прямо тут", ChatText.way(1.0, 0.0, 1.0));
        assertEquals("прямо тут, ниже на 30", ChatText.way(0.0, -30.0, 0.0));
    }
}
