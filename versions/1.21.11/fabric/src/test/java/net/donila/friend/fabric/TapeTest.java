package net.donila.friend.fabric;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.donila.friend.platform.Platform;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.Filling;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TapeTest {
    private static final UUID ME = new UUID(1L, 2L);

    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Platform.install(new FabricPlatform());
    }

    private static InputStream resource(String path) {
        InputStream in = TapeTest.class.getResourceAsStream(path);
        assertNotNull(in, path);
        return in;
    }

    private static String text(String path) throws IOException {
        try (InputStream in = resource(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void theWorkSurvivesTheSave() {
        Clearing work = new Clearing(ME, "minecraft:overworld", new Area(List.of(new Area.Part(0, 50, 0, 5, 60, 5), new Area.Part(3, 40, 3, 5, 49, 5))));
        work.total = 400;
        work.dug = 30;
        work.kept = 3;
        work.spent = 700;
        work.paused = true;
        work.left.add(new BlockPos(1, 51, 1));
        work.plan(work.area.plan(p -> true, BlockPos.ZERO));
        Clearing same = Clearing.load(work.save());
        assertNotNull(same);
        assertEquals(ME, same.whose);
        assertEquals("minecraft:overworld", same.dimension);
        assertEquals(work.area.parts(), same.area.parts());
        assertEquals(400, same.total);
        assertEquals(30, same.dug);
        assertEquals(3, same.kept);
        assertEquals(700, same.spent);
        assertTrue(same.paused);
        assertEquals(work.left, same.left);
        assertEquals(work.plan(), same.plan());
    }

    @Test
    void theBuildingSurvivesTheSave() {
        Clearing work = new Clearing(ME, "minecraft:overworld", new Area(List.of(new Area.Part(0, 64, 0, 3, 75, 3))));
        work.fill = Items.STONE_BRICKS;
        work.total = 192;
        Clearing fresh = Clearing.load(work.save());
        assertNotNull(fresh);
        assertNull(fresh.tower);
        Filling filling = Filling.plan(work.area, p -> p.getY() > 63, p -> p.getY() == 64, new BlockPos(-5, 64, 0));
        work.tower = filling.tower();
        work.steps = filling.steps();
        work.laid.add(work.tower.iterator().next());
        work.tidy = true;
        Clearing same = Clearing.load(work.save());
        assertNotNull(same);
        assertEquals(Items.STONE_BRICKS, same.fill);
        assertFalse(same.tower.isEmpty());
        assertEquals(work.tower, same.tower);
        assertEquals(work.steps, same.steps);
        assertEquals(work.laid, same.laid);
        assertTrue(same.tidy);
    }

    @Test
    void aBuildingOfAnUnknownBlockIsDropped() {
        Clearing work = new Clearing(ME, "", new Area(List.of(new Area.Part(0, 0, 0, 1, 1, 1))));
        work.fill = Items.STONE;
        CompoundTag t = work.save();
        t.putString("fill", "gone_mod:block");
        assertNull(Clearing.load(t));
    }

    @Test
    void onlyWholeBlocksAreForBuilding() {
        for (Item good : List.of(Items.STONE, Items.DIRT, Items.OAK_PLANKS, Items.OAK_LOG, Items.GLASS)) {
            assertTrue(Clearing.fits(new ItemStack(good)), good.toString());
        }
        for (Item bad : List.of(Items.AIR, Items.STICK, Items.SAND, Items.GRAVEL, Items.CHEST, Items.FURNACE, Items.OAK_SLAB, Items.TORCH, Items.OAK_STAIRS)) {
            assertFalse(Clearing.fits(new ItemStack(bad)), bad.toString());
        }
    }

    @Test
    void aBrokenRecordIsDropped() {
        assertNull(Clearing.load(new CompoundTag()));
        CompoundTag t = new Clearing(ME, "", new Area(List.of(new Area.Part(0, 0, 0, 1, 1, 1)))).save();
        t.putIntArray("parts", new int[] {0, 0, 0, 5000, 5000, 5000});
        assertNull(Clearing.load(t));
    }

    @Test
    void theRecipeIsReadByTheGame() throws IOException {
        // Tags and the items of the mod are not there without a world, so ordinary items stand in for them.
        JsonElement json = JsonParser.parseString(text("/data/mcfriend/recipe/tape_measure.json")
            .replace("#minecraft:planks", "minecraft:oak_planks").replace("mcfriend:tape_measure", "minecraft:shears"));
        RegistryAccess game = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        Recipe<?> recipe = Recipe.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, game), json).getOrThrow();
        ShapedRecipe shaped = (ShapedRecipe)recipe;
        assertEquals(2, shaped.getWidth());
        assertEquals(2, shaped.getHeight());
    }

    @Test
    void theItemHasItsModelAndPicture() throws IOException {
        ItemModels.bootstrap();
        ClientItem.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(resource("/assets/mcfriend/items/tape_measure.json"), StandardCharsets.UTF_8))).getOrThrow();
        assertTrue(text("/assets/mcfriend/models/item/tape_measure.json").contains("mcfriend:item/tape_measure"));
        try (InputStream in = resource("/assets/mcfriend/textures/item/tape_measure.png")) {
            var picture = ImageIO.read(in);
            assertEquals(16, picture.getWidth());
            assertEquals(16, picture.getHeight());
        }
    }
}
