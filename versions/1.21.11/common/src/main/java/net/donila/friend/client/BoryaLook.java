package net.donila.friend.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import net.donila.friend.McFriend;
import net.donila.friend.chat.Looks;
import net.donila.friend.platform.ClientOnly;
import net.donila.friend.settings.SettingsFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;

/**
 * What Borya wears on this computer. The clothes are painted over the outer layer of his skin, the hat is a model of
 * its own ({@link HatLayer}). Grey pixels of both take the chosen colour, the others stay as they are.
 */
@ClientOnly
public final class BoryaLook {
    static final int SIZE = 64;
    private static final Identifier SKIN = McFriend.id("look/skin");
    private static final Identifier HAT = McFriend.id("look/hat");

    private static Clothes clothes;
    private static DyeColor clothesColor;
    private static Hat hat;
    private static DyeColor hatColor;
    private static boolean stale = true;
    private static boolean broken;

    enum Clothes {
        NONE, TSHIRT, HOODIE, SWEATER, OVERALLS, JACKET, SCARF, RAINCOAT
    }

    enum Hat {
        NONE, BEANIE, CAP, STRAW, SANTA, WIZARD, CROWN
    }

    private BoryaLook() {
    }

    /** Called on the render thread. */
    static Identifier skin() {
        if (stale) {
            stale = false;
            build();
        }
        return broken ? BoryaSkins.DEFAULT.texture() : SKIN;
    }

    static Identifier hatTexture() {
        return HAT;
    }

    static Clothes clothes() {
        load();
        return clothes;
    }

    static DyeColor clothesColor() {
        load();
        return clothesColor;
    }

    static Hat hat() {
        load();
        return hat;
    }

    static DyeColor hatColor() {
        load();
        return hatColor;
    }

    static void stepSkin(int by) {
        BoryaSkins.step(by);
        stale = true;
    }

    static void stepClothes(int by) {
        clothes = next(Clothes.values(), clothes(), by);
        store("borya.clothes", clothes);
    }

    static void stepClothesColor(int by) {
        clothesColor = next(DyeColor.values(), clothesColor(), by);
        store("borya.clothes.color", clothesColor);
    }

    static void stepHat(int by) {
        hat = next(Hat.values(), hat(), by);
        store("borya.hat", hat);
    }

    static void stepHatColor(int by) {
        hatColor = next(DyeColor.values(), hatColor(), by);
        store("borya.hat.color", hatColor);
    }

    /** What he was asked to put on in the chat. */
    static void wear(net.minecraft.nbt.CompoundTag asked) {
        load();
        clothes = named(Clothes.values(), asked.getStringOr(Looks.CLOTHES, ""), clothes);
        clothesColor = named(DyeColor.values(), asked.getStringOr(Looks.CLOTHES_COLOR, ""), clothesColor);
        hat = named(Hat.values(), asked.getStringOr(Looks.HAT, ""), hat);
        hatColor = named(DyeColor.values(), asked.getStringOr(Looks.HAT_COLOR, ""), hatColor);
        store("borya.clothes", clothes);
        store("borya.clothes.color", clothesColor);
        store("borya.hat", hat);
        store("borya.hat.color", hatColor);
        BoryaSkins.choose(asked.getStringOr(Looks.SKIN, ""));
    }

    private static <T extends Enum<T>> T named(T[] all, String key, T now) {
        for (T one : all) {
            if (key(one).equals(key)) {
                return one;
            }
        }
        return now;
    }

    static Component name(Clothes one) {
        return Component.translatable("mcfriend.look.clothes." + key(one));
    }

    static Component name(Hat one) {
        return Component.translatable("mcfriend.look.hat." + key(one));
    }

    static Component name(DyeColor color) {
        return Component.translatable("color.minecraft." + color.getName());
    }

    private static <T> T next(T[] all, T now, int by) {
        return all[Math.floorMod(Arrays.asList(all).indexOf(now) + by, all.length)];
    }

    private static void store(String key, Enum<?> value) {
        SettingsFile.client().set(key, key(value));
        stale = true;
    }

    private static void load() {
        if (clothes == null) {
            clothes = read("borya.clothes", Clothes.values(), Clothes.NONE);
            clothesColor = read("borya.clothes.color", DyeColor.values(), DyeColor.RED);
            hat = read("borya.hat", Hat.values(), Hat.NONE);
            hatColor = read("borya.hat.color", DyeColor.values(), DyeColor.RED);
        }
    }

    private static <T extends Enum<T>> T read(String key, T[] all, T usual) {
        String raw = SettingsFile.client().get(key, key(usual));
        return Arrays.stream(all).filter(one -> key(one).equals(raw)).findFirst().orElse(usual);
    }

    private static String key(Enum<?> one) {
        return one.name().toLowerCase(Locale.ROOT);
    }

    private static void build() {
        NativeImage skin = null;
        try {
            skin = skinImage();
            if (clothes() != Clothes.NONE) {
                try (NativeImage over = resource("textures/entity/clothes/" + key(clothes) + ".png")) {
                    wear(skin, over, clothesColor.getTextureDiffuseColor());
                }
            }
            register(SKIN, skin);
            broken = false;
        } catch (IOException | RuntimeException e) {
            McFriend.LOGGER.warn("Could not dress Borya in {} and {}", BoryaSkins.get().key(), clothes(), e);
            if (skin != null) {
                skin.close();
            }
            broken = true;
        }

        if (hat() != Hat.NONE) {
            try (NativeImage plain = resource("textures/entity/hats/" + key(hat) + ".png")) {
                NativeImage painted = new NativeImage(SIZE, SIZE, true);
                wear(painted, plain, hatColor.getTextureDiffuseColor());
                register(HAT, painted);
            } catch (IOException | RuntimeException e) {
                McFriend.LOGGER.warn("Could not put the hat {} on Borya", hat, e);
                hat = Hat.NONE;
            }
        }
    }

    private static NativeImage skinImage() throws IOException {
        BoryaSkins.Skin skin = BoryaSkins.get();
        if (skin.file() == null) {
            return image(Minecraft.getInstance().getResourceManager().open(skin.texture()));
        }
        try {
            return image(Files.newInputStream(skin.file()));
        } catch (IOException e) {
            McFriend.LOGGER.warn("Borya skin {} is not a {}x{} PNG, using black: {}", skin.key(), SIZE, SIZE, e.toString());
            return image(Minecraft.getInstance().getResourceManager().open(BoryaSkins.DEFAULT.texture()));
        }
    }

    private static NativeImage resource(String path) throws IOException {
        return image(Minecraft.getInstance().getResourceManager().open(McFriend.id(path)));
    }

    private static NativeImage image(InputStream from) throws IOException {
        try (from) {
            NativeImage image = NativeImage.read(from);
            if (image.getWidth() != SIZE || image.getHeight() != SIZE) {
                String size = image.getWidth() + "x" + image.getHeight();
                image.close();
                throw new IOException("size " + size);
            }
            return image;
        }
    }

    private static void register(Identifier id, NativeImage image) {
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
    }

    private static void wear(NativeImage on, NativeImage what, int color) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int pixel = what.getPixel(x, y);
                if (pixel >>> 24 != 0) {
                    on.setPixel(x, y, tint(pixel, color));
                }
            }
        }
    }

    /** Only pure grey is cloth to be dyed: white buttons are painted slightly warm and stay white. */
    static int tint(int pixel, int color) {
        int red = pixel >> 16 & 255;
        if (red != (pixel >> 8 & 255) || red != (pixel & 255)) {
            return pixel;
        }
        return pixel & 0xFF000000 | red * (color >> 16 & 255) / 255 << 16 | red * (color >> 8 & 255) / 255 << 8 | red * (color & 255) / 255;
    }
}
