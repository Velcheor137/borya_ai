package net.donila.friend.client;

import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.donila.friend.McFriend;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.gui.GuiMetadataSection;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

/**
 * Кисть экранов мода.
 *
 * <p>С 1.21.6 интерфейс рисуется не сразу: экран складывает детали в список, а видеокарта получает
 * их в конце кадра. Общего цвета и смешивания у RenderSystem больше нет, поэтому цвет хранится здесь
 * и умножается на каждую деталь, а смешивание выбирается конвейером.
 */
@ClientOnly
public final class Paint {
    /** Прибавляет цвет, уже умноженный на прозрачность. */
    public static final RenderPipeline ADD_PREMULTIPLIED = textured("gui_add", BlendFunction.ADDITIVE);
    /** Свет: осветляет, но не выбеливает. */
    public static final RenderPipeline SCREEN = textured(
        "gui_screen", new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR, SourceFactor.ZERO, DestFactor.ONE)
    );
    public static final RenderPipeline MULTIPLY = textured(
        "gui_multiply", new BlendFunction(SourceFactor.DST_COLOR, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE)
    );
    public static final RenderPipeline NORMAL = textured("gui_normal", BlendFunction.TRANSLUCENT);
    public static final RenderPipeline PREMULTIPLIED = textured("gui_premultiplied", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
    private static final RenderPipeline FLAT = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
        .withLocation(McFriend.id("pipeline/gui_flat"))
        .withCull(false)
        .build();
    private static final Matrix3x2f STAY = new Matrix3x2f();
    private static int tint = -1;
    private static GuiGraphics now;
    private static Shape batch;

    private Paint() {
    }

    private static RenderPipeline textured(String name, BlendFunction mix) {
        return RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(McFriend.id("pipeline/" + name))
            .withBlend(mix)
            .withCull(false)
            .build();
    }

    /** Куда рисуют методы, которым экран передаёт только матрицу. */
    public static void begin(GuiGraphics g) {
        now = g;
        reset();
    }

    public static void color(float r, float g, float b, float a) {
        tint = ARGB.colorFromFloat(Mth.clamp(a, 0.0F, 1.0F), Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F));
    }

    public static void reset() {
        tint = -1;
    }

    private static int tinted(int argb) {
        return tint == -1 ? argb : ARGB.multiply(argb, tint);
    }

    /** Цвет без прозрачности раньше означал непрозрачный, теперь такой текст не рисуется вовсе. */
    private static int text(int color) {
        return tinted((color & 0xFC000000) == 0 ? color | 0xFF000000 : color);
    }

    public static void drawString(GuiGraphics g, Font font, String text, int x, int y, int color, boolean shadow) {
        g.drawString(font, text, x, y, text(color), shadow);
    }

    public static void drawString(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, text, x, y, text(color));
    }

    public static void drawString(GuiGraphics g, Font font, Component text, int x, int y, int color, boolean shadow) {
        g.drawString(font, text, x, y, text(color), shadow);
    }

    public static void drawString(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        g.drawString(font, text, x, y, text(color));
    }

    public static void drawString(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        g.drawString(font, text, x, y, text(color), shadow);
    }

    public static void drawString(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color) {
        g.drawString(font, text, x, y, text(color));
    }

    public static void drawCenteredString(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawCenteredString(font, text, x, y, text(color));
    }

    public static void drawCenteredString(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        g.drawCenteredString(font, text, x, y, text(color));
    }

    public static void drawCenteredString(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color) {
        g.drawCenteredString(font, text, x, y, text(color));
    }

    public static void fill(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
        if (batch != null) {
            batch.point(x0, y0, tinted(argb)).point(x0, y1, tinted(argb)).point(x1, y1, tinted(argb)).point(x1, y0, tinted(argb));
        } else {
            g.fill(x0, y0, x1, y1, tinted(argb));
        }
    }

    /** Все fill внутри станут одной деталью: иначе на каждую точку проверяется пересечение со всеми прежними. */
    public static void together(GuiGraphics g, Runnable fills) {
        batch = new Shape();

        try {
            fills.run();
            batch.draw(g);
        } finally {
            batch = null;
        }
    }

    public static void blit(GuiGraphics g, Identifier tex, int x, int y, int u, int v, int w, int h) {
        blit(g, tex, x, y, (float)u, (float)v, w, h, 256, 256);
    }

    public static void blit(GuiGraphics g, Identifier tex, int x, int y, float u, float v, int w, int h, int texW, int texH) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, w, h, texW, texH, tint);
    }

    public static void blit(GuiGraphics g, Identifier tex, int x, int y, int w, int h, float u, float v, int partW, int partH, int texW, int texH) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, w, h, partW, partH, texW, texH, tint);
    }

    public static void blitSprite(GuiGraphics g, Identifier sprite, int x, int y, int w, int h) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h, tint);
    }

    public static void blitSprite(GuiGraphics g, Identifier sprite, int texW, int texH, int u, int v, int x, int y, int w, int h) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, texW, texH, u, v, x, y, w, h, tint);
    }

    public static TextureAtlasSprite guiSprite(Identifier sprite) {
        return atlas(AtlasIds.GUI).getSprite(sprite);
    }

    public static TextureAtlas atlas(Identifier id) {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(id);
    }

    public static boolean stretches(TextureAtlasSprite sprite) {
        return sprite.contents().getAdditionalMetadata(GuiMetadataSection.TYPE).orElse(GuiMetadataSection.DEFAULT).scaling() instanceof GuiSpriteScaling.Stretch;
    }

    /** Кусок картинки с дробными краями; u и v от нуля до единицы. */
    public static void texture(GuiGraphics g, Identifier tex, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        texture(g, tex, NORMAL, x0, y0, x1, y1, u0, v0, u1, v1);
    }

    public static void texture(
        GuiGraphics g, Identifier tex, RenderPipeline mix, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1
    ) {
        AbstractTexture from = Minecraft.getInstance().getTextureManager().getTexture(tex);
        Shape shape = new Shape();
        shape.point(x0, y0, u0, v0, tint).point(x0, y1, u0, v1, tint).point(x1, y1, u1, v1, tint).point(x1, y0, u1, v0, tint);
        shape.draw(g, g.pose(), mix, TextureSetup.singleTexture(from.getTextureView(), from.getSampler()));
    }

    /** Картинка, которую мод собрал сам. */
    public static void texture(Matrix3x2fc pose, TextureSetup tex, RenderPipeline mix, float x0, float y0, float x1, float y1, int argb) {
        Shape shape = new Shape();
        shape.point(x0, y0, 0.0F, 0.0F, argb).point(x0, y1, 0.0F, 1.0F, argb).point(x1, y1, 1.0F, 1.0F, argb).point(x1, y0, 1.0F, 0.0F, argb);
        shape.draw(now, pose, mix, tex);
    }

    /** Предмет с оттенком: сам предмет красить больше нельзя, поэтому берётся его плоская картинка. */
    public static void item(GuiGraphics g, ItemStack stack) {
        if (tint == -1) {
            g.renderItem(stack, 0, 0);
        } else if (!stack.isEmpty()) {
            Minecraft game = Minecraft.getInstance();
            ItemStackRenderState look = new ItemStackRenderState();
            game.getItemModelResolver().updateForTopItem(look, stack, ItemDisplayContext.GUI, game.level, null, 0);
            TextureAtlasSprite sprite = look.pickParticleIcon(RandomSource.create(0L));
            if (sprite != null) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 16, 16, tint);
            }
        }
    }

    /** Размыть всё, что нарисовано до этого места. Не больше раза за кадр. */
    public static void blur(GuiGraphics g) {
        g.nextStratum();
        if (Minecraft.getInstance().options.getMenuBackgroundBlurriness() >= 1.0F) {
            g.blurBeforeThisStratum();
        }
    }

    public static void scissor(GuiGraphics g, double x0, double y0, double x1, double y1) {
        Vector2f a = g.pose().transformPosition((float)x0, (float)y0, new Vector2f());
        Vector2f b = g.pose().transformPosition((float)x1, (float)y1, new Vector2f());
        int left = Math.round(Math.min(a.x, b.x));
        int top = Math.round(Math.min(a.y, b.y));
        int right = Math.round(Math.max(a.x, b.x));
        int bottom = Math.round(Math.max(a.y, b.y));
        g.scissorStack.push(new ScreenRectangle(left, top, Math.max(0, right - left), Math.max(0, bottom - top)));
    }

    public static void endScissor(GuiGraphics g) {
        g.scissorStack.pop();
    }

    /** Набор четырёхугольников, который уйдёт одной деталью. */
    @ClientOnly
    public static final class Shape {
        private final FloatArrayList at = new FloatArrayList();
        private final IntArrayList color = new IntArrayList();

        public Shape point(float x, float y, int argb) {
            return this.point(x, y, 0.0F, 0.0F, argb);
        }

        public Shape point(float x, float y, float u, float v, int argb) {
            this.at.add(x);
            this.at.add(y);
            this.at.add(u);
            this.at.add(v);
            this.color.add(argb);
            return this;
        }

        public void draw(GuiGraphics g) {
            this.draw(g, g.pose(), FLAT, TextureSetup.noTexture());
        }

        void draw(GuiGraphics g, Matrix3x2fc pose, RenderPipeline mix, TextureSetup tex) {
            if (this.color.isEmpty()) {
                return;
            }

            float left = Float.MAX_VALUE;
            float top = Float.MAX_VALUE;
            float right = -Float.MAX_VALUE;
            float bottom = -Float.MAX_VALUE;
            Vector2f put = new Vector2f();

            for (int i = 0; i < this.at.size(); i += 4) {
                pose.transformPosition(this.at.getFloat(i), this.at.getFloat(i + 1), put);
                this.at.set(i, put.x);
                this.at.set(i + 1, put.y);
                left = Math.min(left, put.x);
                top = Math.min(top, put.y);
                right = Math.max(right, put.x);
                bottom = Math.max(bottom, put.y);
            }

            int x = Mth.floor(left);
            int y = Mth.floor(top);
            ScreenRectangle bounds = new ScreenRectangle(x, y, Mth.ceil(right) - x, Mth.ceil(bottom) - y);
            ScreenRectangle scissor = g.scissorStack.peek();
            g.guiRenderState.submitGuiElement(
                new Detail(mix, tex, this.at.toFloatArray(), this.color.toIntArray(), scissor, scissor == null ? bounds : scissor.intersection(bounds))
            );
        }
    }

    @ClientOnly
    private record Detail(
        RenderPipeline pipeline, TextureSetup textureSetup, float[] at, int[] color, ScreenRectangle scissorArea, ScreenRectangle bounds
    ) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer buffer) {
            boolean flat = this.pipeline == FLAT;

            for (int i = 0; i < this.color.length; i++) {
                buffer.addVertexWith2DPose(STAY, this.at[i * 4], this.at[i * 4 + 1]);
                if (!flat) {
                    buffer.setUv(this.at[i * 4 + 2], this.at[i * 4 + 3]);
                }

                buffer.setColor(this.color[i]);
            }
        }
    }
}
