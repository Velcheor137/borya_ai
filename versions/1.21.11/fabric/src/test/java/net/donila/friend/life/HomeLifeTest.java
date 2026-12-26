package net.donila.friend.life;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.donila.friend.life.Labels.Kind;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HomeLifeTest {
    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theSearchForTheBookSurvivesTheSave() {
        BookOrder order = new BookOrder(new UUID(1L, 2L), "minecraft:overworld", new BlockPos(3, 64, -5), "minecraft:efficiency", 4);
        for (int i = 0; i < 9; i++) {
            order.missed(i == 8 ? null : new BookOrder.Offer("minecraft:thorns", 1, i));
        }
        order.taken = Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        BookOrder same = BookOrder.load(order.save());
        assertEquals(9, same.tries);
        assertEquals(6, same.seen.size());
        assertEquals(7, same.seen.getFirst().price());
        assertEquals(order.taken, same.taken);
        assertEquals(order.lectern, same.lectern);
        assertNull(same.found);
        assertTrue(same.works());
        assertNull(BookOrder.load(new CompoundTag()));
    }

    @Test
    void onlyTheRightBookFits() {
        BookOrder order = new BookOrder(new UUID(1L, 2L), "", BlockPos.ZERO, "minecraft:efficiency", 4);
        assertTrue(order.fits(new BookOrder.Offer("minecraft:efficiency", 5, 30)));
        assertFalse(order.fits(new BookOrder.Offer("minecraft:efficiency", 3, 10)));
        assertFalse(order.fits(new BookOrder.Offer("minecraft:mending", 5, 10)));
    }

    @Test
    void theHighestPriceIsIncluded() {
        BookOrder order = new BookOrder(new UUID(1L, 2L), "", BlockPos.ZERO, "minecraft:mending", 1);
        assertTrue(order.fits(new BookOrder.Offer("minecraft:mending", 1, 64)));
        order.most = 30;
        assertTrue(order.fits(new BookOrder.Offer("minecraft:mending", 1, 30)));
        assertFalse(order.fits(new BookOrder.Offer("minecraft:mending", 1, 31)));
        assertFalse(order.fits(new BookOrder.Offer("minecraft:thorns", 1, 10)));
        assertTrue(order.words().contains("не дороже 30"));
        CompoundTag saved = order.save();
        assertEquals(30, BookOrder.load(saved).most);
        // An order from before there was a price.
        saved.remove("most");
        assertTrue(BookOrder.load(saved).fits(new BookOrder.Offer("minecraft:mending", 1, 64)));
    }

    @Test
    void theLowerThePriceTheRarerTheBook() {
        assertEquals(1.0, BookOrder.share(1, 1, 19, false), 1.0E-9);
        assertEquals(1.0 / 15.0, BookOrder.share(1, 1, 5, false), 1.0E-9);
        assertEquals(0.0, BookOrder.share(1, 1, 4, false), 1.0E-9);
        // Doubled: 11 buys what 10 does.
        assertEquals(1.0 / 15.0, BookOrder.share(1, 1, 11, true), 1.0E-9);
        assertEquals(1.0, BookOrder.share(5, 5, 64, true), 1.0E-9);
        assertEquals((1.0 + 13.0 / 25.0) / 2.0, BookOrder.share(1, 2, 20, false), 1.0E-9);
    }

    @Test
    void theChanceAndThePriceAreThoseOfTheGame() {
        assertEquals(1.0 / 60.0, BookOrder.chance(40, 1, 1, 1), 1.0E-9);
        assertEquals(1.0 / 300.0, BookOrder.chance(40, 1, 5, 5), 1.0E-9);
        assertEquals(1.0 / 60.0, BookOrder.chance(40, 1, 5, 1), 1.0E-9);
        assertEquals(0.0, BookOrder.chance(0, 1, 1, 1));
        assertArrayEquals(new int[] {5, 19}, BookOrder.price(1, false));
        assertArrayEquals(new int[] {10, 38}, BookOrder.price(1, true));
        assertArrayEquals(new int[] {34, 64}, BookOrder.price(5, true));
    }

    @Test
    void aChestIsCalledByTheMostOfItsThings() {
        assertEquals("Пусто", Labels.title(Map.of()));
        assertEquals("Руда", Labels.title(Map.of(Kind.ORES, 6, Kind.FOOD, 4)));
        assertEquals("Руда\nЕда", Labels.title(Map.of(Kind.ORES, 5, Kind.FOOD, 4, Kind.WOOD, 1)));
        assertEquals("Разное", Labels.title(Map.of(Kind.ORES, 3, Kind.FOOD, 3, Kind.WOOD, 3)));
        assertEquals("Разное", Labels.title(Map.of(Kind.OTHER, 5, Kind.FOOD, 4)));
    }

    @Test
    void thingsGoToTheirKind() {
        assertEquals(Kind.ORES, Kind.of("raw_iron", false, false));
        assertEquals(Kind.WOOD, Kind.of("dark_oak_stairs", false, false));
        assertEquals(Kind.STONE, Kind.of("stone_bricks", false, false));
        assertEquals(Kind.STONE, Kind.of("cobblestone", false, false));
        assertEquals(Kind.FOOD, Kind.of("bread", true, false));
        assertEquals(Kind.LOOT, Kind.of("rotten_flesh", true, false));
        assertEquals(Kind.GEAR, Kind.of("wooden_pickaxe", false, true));
        assertEquals(Kind.GARDEN, Kind.of("wheat_seeds", false, false));
        assertEquals(Kind.MACHINES, Kind.of("oak_button", false, false));
        assertEquals(Kind.OTHER, Kind.of("music_disc_cat", false, false));
    }

    @Test
    void supperIsWhatIsLikedButNotEveryEvening() {
        List<String> can = List.of("cooked_beef", "bread", "baked_potato");
        assertEquals("cooked_beef", Supper.pick(can, Map.of(), List.of()));
        assertEquals("baked_potato", Supper.pick(can, Map.of("baked_potato", 3), List.of("bread")));
        assertEquals("cooked_beef", Supper.pick(can, Map.of("baked_potato", 3), List.of("baked_potato")));
        assertEquals("bread", Supper.pick(can, Map.of(), List.of("bread", "cooked_beef", "baked_potato")));
        assertEquals("", Supper.pick(List.of(), Map.of(), List.of()));
    }

    @Test
    void theTableStandsInTheMiddleUnderTheRoof() {
        var big = Supper.drawing(BlockPos.ZERO, "birch", true, Direction.SOUTH);
        assertEquals(25, big.values().stream().filter(state -> state.is(Blocks.BIRCH_SLAB)).count());
        assertTrue(big.get(BlockPos.ZERO).is(Blocks.BIRCH_FENCE));
        assertTrue(big.get(BlockPos.ZERO.above()).is(Blocks.BIRCH_PRESSURE_PLATE));
        assertFalse(big.containsKey(new BlockPos(0, 0, 1)), "к столу не подойти");
        assertEquals(5, Supper.drawing(BlockPos.ZERO, "oak", false, Direction.NORTH).size());
    }

    @Test
    void everyHiveHasACampfireBelow() {
        for (int hives = 1; hives <= 3; hives++) {
            var cells = Bees.drawing(BlockPos.ZERO, hives, List.of("poppy", "dandelion"));
            List<BlockPos> all = cells.entrySet().stream().filter(e -> e.getValue().is(Blocks.BEEHIVE)).map(Map.Entry::getKey).toList();
            assertEquals(hives, all.size());
            assertTrue(all.stream().allMatch(p -> cells.get(p.below()).is(Blocks.CAMPFIRE) && Math.abs(p.getX()) <= 2));
            assertEquals(2, cells.values().stream().filter(state -> state.is(Blocks.POPPY) || state.is(Blocks.DANDELION)).count());
        }
    }

    @Test
    void repairGivesNothingForFree() {
        assertEquals(0, ((CropBlock)Blocks.WHEAT).getAge(Repair.plain(((CropBlock)Blocks.WHEAT).getStateForAge(7))));
        assertTrue(Repair.plain(Blocks.LAVA_CAULDRON.defaultBlockState()).is(Blocks.CAULDRON));
        assertFalse(Repair.plain(Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true)).getValue(BlockStateProperties.WATERLOGGED));
        assertEquals(Blocks.OAK_PLANKS.defaultBlockState(), Repair.plain(Blocks.OAK_PLANKS.defaultBlockState()));
    }

    @Test
    void theTabletHasItsRecipeAndPicture() throws IOException {
        String text;
        try (InputStream in = HomeLifeTest.class.getResourceAsStream("/data/mcfriend/recipe/tablet.json")) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        var json = JsonParser.parseString(text.replace("#minecraft:planks", "minecraft:oak_planks").replace("mcfriend:tablet", "minecraft:shears"));
        RegistryAccess game = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        Recipe<?> recipe = Recipe.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, game), json).getOrThrow();
        assertEquals(3, ((ShapelessRecipe)recipe).placementInfo().ingredients().size());
        try (InputStream in = HomeLifeTest.class.getResourceAsStream("/assets/mcfriend/textures/item/tablet.png")) {
            assertEquals(16, ImageIO.read(in).getWidth());
        }
    }
}
