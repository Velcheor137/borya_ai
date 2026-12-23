package net.donila.friend.client.skills;

import net.donila.friend.client.Paint;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import net.donila.friend.platform.ClientOnly;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

@ClientOnly
final class SkillArt implements AutoCloseable {
    private final List<SkillArt.Texture> my = new ArrayList<>();
    private final Map<String, SkillArt.Texture> texture3 = new HashMap<>();
    private final Map<String, SkillArt.Picture> picture3 = new HashMap<>();
    private static final double SCYTHE = Math.cos(0.17453292);
    private static final double SYNC = Math.sin(0.17453292);

    SkillArt.Picture picture2(Identifier where) {
        String key = where.toString();
        if (this.picture3.containsKey(key)) {
            return this.picture3.get(key);
        }

        SkillArt.Picture toward = null;
        Optional<Resource> r = Minecraft.getInstance().getResourceManager().getResource(where);
        if (r.isPresent()) {
            try (InputStream in = r.get().open()) {
                NativeImage im = NativeImage.read(Format.RGBA, in);

                try {
                    int w = im.getWidth();
                    int h = im.getHeight();
                    int[] p = new int[w * h];

                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            p[y * w + x] = im.getPixel(x, y);
                        }
                    }

                    toward = new SkillArt.Picture(w, h, p);
                } catch (Throwable var15) {
                    if (im != null) {
                        try {
                            im.close();
                        } catch (Throwable var14) {
                            var15.addSuppressed(var14);
                        }
                    }

                    throw var15;
                }

                if (im != null) {
                    im.close();
                }
            } catch (IOException trouble) {
                toward = null;
            }
        }

        this.picture3.put(key, toward);
        return toward;
    }

    SkillArt.Texture texture2(String key, SkillArt.Picture toward, int large, int floor, boolean smooth) {
        SkillArt.Texture tr = this.texture3.get(key);
        if (tr == null && toward != null) {
            tr = this.newName(toward, large, floor, smooth);
            this.texture3.put(key, tr);
        }

        return tr;
    }

    SkillArt.Texture newName(SkillArt.Picture toward, int large, int floor, boolean smooth) {
        int w = toward.w() * large + 2 * floor;
        int h = toward.h() * large + 2 * floor;
        GpuTexture on = RenderSystem.getDevice()
            .createTexture(
                "mcfriend skills", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, smooth ? levelN(Math.min(w, h)) + 1 : 1
            );
        GpuTextureView view = RenderSystem.getDevice().createTextureView(on);
        SkillArt.Texture tr = new SkillArt.Texture(
            on,
            view,
            TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST, smooth)),
            (float)floor / (toward.w() * large)
        );
        this.my.add(tr);
        this.flood(tr, toward, large, floor, smooth);
        return tr;
    }

    private static int levelN(int n) {
        int k = 0;

        while (n >> k + 1 > 0) {
            k++;
        }

        return k;
    }

    void flood(SkillArt.Texture tr, SkillArt.Picture toward, int large, int floor, boolean smooth) {
        int w = toward.w() * large + 2 * floor;
        int h = toward.h() * large + 2 * floor;
        NativeImage im = new NativeImage(w, h, true);

        for (int y = 0; y < toward.h(); y++) {
            for (int x = 0; x < toward.w(); x++) {
                int c = toward.p()[y * toward.w() + x];
                int a = c >>> 24;
                if (a != 0) {
                    int r = (c >> 16 & 0xFF) * a / 255;
                    int g = (c >> 8 & 0xFF) * a / 255;
                    int b = (c & 0xFF) * a / 255;
                    im.fillRect(floor + x * large, floor + y * large, large, large, a << 24 | r << 16 | g << 8 | b);
                }
            }
        }

        for (int level = 0; level < tr.on().getMipLevels(); level++) {
            if (level > 0) {
                NativeImage less = half(im);
                im.close();
                im = less;
            }

            RenderSystem.getDevice().createCommandEncoder().writeToTexture(tr.on(), im, level, 0, 0, 0, im.getWidth(), im.getHeight(), 0, 0);
        }

        im.close();
    }

    /** Цвета уже умножены на прозрачность, поэтому уменьшение — простое среднее четырёх точек. */
    private static NativeImage half(NativeImage im) {
        int w = Math.max(1, im.getWidth() / 2);
        int h = Math.max(1, im.getHeight() / 2);
        NativeImage less = new NativeImage(w, h, false);

        int from = im.getWidth();
        int[] p = im.getPixelsABGR();

        for (int y = 0; y < h; y++) {
            int y0 = 2 * y * from;
            int y1 = Math.min(2 * y + 1, im.getHeight() - 1) * from;
            for (int x = 0; x < w; x++) {
                int x1 = Math.min(2 * x + 1, from - 1);
                less.setPixelABGR(x, y, middle(p[y0 + 2 * x], p[y0 + x1], p[y1 + 2 * x], p[y1 + x1]));
            }
        }

        return less;
    }

    /** The rounded middle of four colours, two channels at a time: each has eight spare bits above it. */
    static int middle(int a, int b, int c, int d) {
        int even = (a & 0xFF00FF) + (b & 0xFF00FF) + (c & 0xFF00FF) + (d & 0xFF00FF) + 0x20002 >>> 2 & 0xFF00FF;
        int odd = (a >>> 8 & 0xFF00FF) + (b >>> 8 & 0xFF00FF) + (c >>> 8 & 0xFF00FF) + (d >>> 8 & 0xFF00FF) + 0x20002 >>> 2 & 0xFF00FF;
        return odd << 8 | even;
    }

    static void quad(Matrix3x2f m, SkillArt.Texture tr, float x0, float y0, float x1, float y1, float r, float g, float b, float a, boolean stackUp) {
        quad(m, tr, x0, y0, x1, y1, r, g, b, a, stackUp ? 1 : 0);
    }

    static void quadMultiply(Matrix3x2f m, SkillArt.Texture tr, float x0, float y0, float x1, float y1) {
        quad(m, tr, x0, y0, x1, y1, 1.0F, 1.0F, 1.0F, 1.0F, 2);
    }

    private static void quad(Matrix3x2f m, SkillArt.Texture tr, float x0, float y0, float x1, float y1, float r, float g, float b, float a, int mix) {
        float pX = (x1 - x0) * tr.floor();
        float pY = (y1 - y0) * tr.floor();
        x0 -= pX;
        x1 += pX;
        y0 -= pY;
        y1 += pY;
        RenderPipeline how = mix == 1 ? Paint.ADD_PREMULTIPLIED : mix == 2 ? Paint.MULTIPLY : Paint.PREMULTIPLIED;
        int argb = ARGB.colorFromFloat(Mth.clamp(a, 0.0F, 1.0F), Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F));
        Paint.texture(m, tr.setup(), how, x0, y0, x1, y1, argb);
    }

    static SkillArt.Picture dimmer(SkillArt.Picture toward, double k, double grayness) {
        int[] p = new int[toward.p().length];

        for (int i = 0; i < p.length; i++) {
            int c = toward.p()[i];
            int r = c >> 16 & 0xFF;
            int g = c >> 8 & 0xFF;
            int b = c & 0xFF;
            double m = (r + g + b) / 3.0;
            p[i] = c & 0xFF000000 | (int)((r + (m - r) * grayness) * k) << 16 | (int)((g + (m - g) * grayness) * k) << 8 | (int)((b + (m - b) * grayness) * k);
        }

        return new SkillArt.Picture(toward.w(), toward.h(), p);
    }

    static SkillArt.Picture white2(SkillArt.Picture toward) {
        int[] p = new int[toward.p().length];

        for (int i = 0; i < p.length; i++) {
            p[i] = toward.p()[i] & 0xFF000000 | 16777215;
        }

        return new SkillArt.Picture(toward.w(), toward.h(), p);
    }

    @Override
    public void close() {
        List<SkillArt.Texture> old = List.copyOf(this.my);
        // Экран могут закрыть посреди кадра, который эти картинки ещё не дорисовал.
        RenderSystem.queueFencedTask(() -> old.forEach(SkillArt.Texture::close));
        this.my.clear();
        this.texture3.clear();
        this.picture3.clear();
    }

    static int[] underReadyShine(SkillArt.Picture tr) {
        int[] out = new int[tr.w() * tr.h()];

        for (int i = 0; i < out.length; i++) {
            int c = tr.p()[i];
            int r = (int)(Math.pow((c >> 16 & 0xFF) * 0.75, 2.0) / 255.0);
            int g = (int)(Math.pow((c >> 8 & 0xFF) * 0.75, 2.0) / 255.0);
            int b = (int)(Math.pow((c) * 0.75, 2.0) / 255.0);
            out[i] = 0xFF000000 | r << 16 | g << 8 | b;
        }

        return out;
    }

    static void shine(int[] texture2, int T, boolean[] mask, float[] color2, long now, int[] out) {
        long l = now * 4L;
        double ox = -T * (l % 110000L / 110000.0);
        double oy = T * (l % 30000L / 30000.0);
        int j = 0;
        int i = 0;

        while (j < 32) {
            for (int k = 0; k < 32; i++) {
                if (!mask[i]) {
                    out[i] = 0;
                } else {
                    double px = (k + 0.5) / 2.0;
                    double py = (j + 0.5) / 2.0;
                    double u = SCYTHE * px - SYNC * py + ox - 0.5;
                    double v = SYNC * px + SCYTHE * py + oy - 0.5;
                    int u0 = (int)Math.floor(u);
                    int v0 = (int)Math.floor(v);
                    double fu = u - u0;
                    double fv = v - v0;
                    int x0 = Math.floorMod(u0, T);
                    int y0 = Math.floorMod(v0, T);
                    int x1 = (x0 + 1) % T;
                    int y1 = (y0 + 1) % T;
                    int[] toward = new int[3];
                    int c = 0;

                    for (int shift = 16; c < 3; shift -= 8) {
                        double a = texture2[y0 * T + x0] >> shift & 0xFF;
                        double b1 = texture2[y0 * T + x1] >> shift & 0xFF;
                        double c1 = texture2[y1 * T + x0] >> shift & 0xFF;
                        double d1 = texture2[y1 * T + x1] >> shift & 0xFF;
                        toward[c] = byteName((a * (1.0 - fu) + b1 * fu) * (1.0 - fv) + (c1 * (1.0 - fu) + d1 * fu) * fv);
                        c++;
                    }

                    if (color2 != null) {
                        double y = (toward[0] + toward[1] + toward[2]) / 3.0;

                        for (int cx = 0; cx < 3; cx++) {
                            toward[cx] = byteName(y * color2[cx]);
                        }
                    }

                    out[i] = 0xFF000000 | toward[0] << 16 | toward[1] << 8 | toward[2];
                }

                k++;
            }

            j++;
        }
    }

    private static int byteName(double v) {
        return (int)Math.max(0.0, Math.min(255.0, Math.rint(v)));
    }

    static SkillArt.Picture cracks(SkillArt.Picture icon, SkillArt.Picture stage) {
        int w = icon.w();
        int h = icon.h();
        int[] p = new int[w * h];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = icon.p()[y * w + x];
                int a = c >>> 24;
                if (a != 0) {
                    int t = stage.p()[y * stage.h() / h * stage.w() + x * stage.w() / w];
                    double ta = (t >>> 24) / 255.0 * 0.9;
                    int r = (int)Math.round((t >> 16 & 0xFF) * ta + (c >> 16 & 0xFF) * (1.0 - ta));
                    int g = (int)Math.round((t >> 8 & 0xFF) * ta + (c >> 8 & 0xFF) * (1.0 - ta));
                    int b = (int)Math.round((t) * ta + (c) * (1.0 - ta));
                    p[y * w + x] = a << 24 | r << 16 | g << 8 | b;
                }
            }
        }

        return new SkillArt.Picture(w, h, p);
    }

    static SkillArt.Picture cracksCircle(SkillArt.Picture stage, SkillArt.Picture locket) {
        int w = locket.w();
        int h = locket.h();
        int[] p = new int[w * h];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int t = stage.p()[y % stage.h() * stage.w() + x % stage.w()];
                int a = (t >>> 24) * (locket.p()[y * w + x] >>> 24) / 255;
                if (a != 0) {
                    int r = Math.min(255, 2 * (t >> 16 & 0xFF));
                    int g = Math.min(255, 2 * (t >> 8 & 0xFF));
                    int b = Math.min(255, 2 * (t));
                    p[y * w + x] = a << 24 | r << 16 | g << 8 | b;
                }
            }
        }

        return new SkillArt.Picture(w, h, p);
    }

    static SkillArt.Picture circle(int n) {
        int[] p = new int[n * n];
        double r = n / 2.0;

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                double d = Math.hypot(x + 0.5 - r, y + 0.5 - r);
                double a = Math.max(0.0, Math.min(1.0, r - d + 0.5));
                p[y * n + x] = (int)Math.round(a * 255.0) << 24 | 16777215;
            }
        }

        return new SkillArt.Picture(n, n, p);
    }

    static boolean[] mask32(SkillArt.Picture toward) {
        boolean[] m = new boolean[1024];

        for (int j = 0; j < 32; j++) {
            for (int k = 0; k < 32; k++) {
                m[j * 32 + k] = toward.p()[j * toward.h() / 32 * toward.w() + k * toward.w() / 32] >>> 24 > 127;
            }
        }

        return m;
    }

    @ClientOnly
    record Picture(int w, int h, int[] p) {
    }

    @ClientOnly
    record Texture(GpuTexture on, GpuTextureView view, TextureSetup setup, float floor) {
        void close() {
            this.view.close();
            this.on.close();
        }
    }
}
