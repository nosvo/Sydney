package me.aidan.sydney.utils.font;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.chars.Char2ObjectArrayMap;
import lombok.Getter;
import me.aidan.sydney.mixins.accessors.NativeImageAccessor;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

@Getter
public class GlyphMap {
    private static final int ALIGN = 4;

    private NativeImageBackedTexture texture;

    private final Font[] fonts;
    private int width;
    private int height;

    private final char include;
    private final char exclude;

    private final int padding;
    private final boolean smooth;
    private final float softness;
    private final float contrast;
    private int softPadding;
    private final Char2ObjectArrayMap<Glyph> glyphs = new Char2ObjectArrayMap<>();

    boolean generated = false;

    public GlyphMap(Font[] fonts, char include, char exclude, int padding, boolean smooth, float softness, float contrast) {
        this.fonts = fonts;
        this.include = include;
        this.exclude = exclude;
        this.padding = padding;
        this.smooth = smooth;
        this.softness = softness;
        this.contrast = contrast;
    }

    public void generate() {
        synchronized (this) {
            privateGenerate();
        }
    }

    private void privateGenerate() {
        if (generated) return;

        int range = exclude - include - 1;
        int charsVert = (int) (Math.ceil(Math.sqrt(range)) * 1.5);
        int generatedChars = 0;
        int charNX = 0;
        int maxX = 0, maxY = 0;
        softPadding = TextSoften.padFor(softness);
        int glyphGap = Math.max(padding, softPadding * 2 + 1);
        int currentX = softPadding, currentY = softPadding;
        int currentRowMaxY = 0;

        List<Glyph> glyphs = new ArrayList<>();

        AffineTransform affineTransform = new AffineTransform();
        FontRenderContext context = new FontRenderContext(affineTransform, true, true);

        while (generatedChars <= range) {
            char currentChar = (char) (include + generatedChars);
            Font font = getFontForGlyph(currentChar);
            Rectangle2D stringBounds = font.getStringBounds(String.valueOf(currentChar), context);

            int width = (int) Math.ceil(stringBounds.getWidth());
            int height = (int) Math.ceil(stringBounds.getHeight());
            generatedChars++;
            maxX = Math.max(maxX, currentX + width);
            maxY = Math.max(maxY, currentY + height);

            if (charNX >= charsVert) {
                currentX = softPadding;
                currentY += align(currentRowMaxY + glyphGap);
                charNX = 0;
                currentRowMaxY = 0;
            }

            currentRowMaxY = Math.max(currentRowMaxY, height);
            glyphs.add(new Glyph(this, currentX, currentY, width, height, currentChar));
            currentX += align(width + glyphGap);
            charNX++;
        }

        BufferedImage bufferedImage = new BufferedImage(Math.max(maxX + softPadding, 1), Math.max(maxY + softPadding, 1), BufferedImage.TYPE_INT_ARGB);
        width = bufferedImage.getWidth();
        height = bufferedImage.getHeight();

        Graphics2D graphics = bufferedImage.createGraphics();

        graphics.setColor(new Color(255, 255, 255, 0));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(Color.WHITE);

        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        for (Glyph glyph : glyphs) {
            graphics.setFont(getFontForGlyph(glyph.value()));
            FontMetrics fontMetrics = graphics.getFontMetrics();
            graphics.drawString(String.valueOf(glyph.value()), glyph.u(), glyph.v() + fontMetrics.getAscent());
            this.glyphs.put(glyph.value(), glyph);
        }

        graphics.dispose();

        NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        IntBuffer backingBuffer = MemoryUtil.memIntBuffer(((NativeImageAccessor) (Object) image).getPointer(), width * height);

        int[] pixels = bufferedImage.getRGB(0, 0, width, height, null, 0, width);
        if (softness > 0.0f) {
            float[] coverage = new float[pixels.length];
            for (int i = 0; i < pixels.length; i++) coverage[i] = (pixels[i] >>> 24) / 255.0f;
            coverage = TextSoften.blur(coverage, width, height, softness);
            for (int i = 0; i < pixels.length; i++) {
                int alpha = Math.min(255, Math.round(coverage[i] * 255.0f));
                alpha = applyContrast(alpha);
                pixels[i] = (alpha << 24) | 0x00FFFFFF;
            }
        } else {
            for (int i = 0; i < pixels.length; i++) {
                int alpha = pixels[i] >>> 24;
                alpha = applyContrast(alpha);
                pixels[i] = (alpha << 24) | 0x00FFFFFF;
            }
        }
        backingBuffer.put(pixels);

        NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
        texture.upload();

        // Glyph atlases are rendered at their intended size (or supersampled for
        // transformed text). Mipmaps blend glyph coverage across levels and make
        // small text and its shadow look soft, so sample the base atlas directly.
        GlStateManager._bindTexture(texture.getGlId());
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

        this.texture = texture;

        generated = true;
    }

    private int applyContrast(int alpha) {
        // Zero disables the curve; pow(0, 0) would otherwise turn transparent
        // atlas pixels opaque and create large rectangular glyph artifacts.
        if (contrast <= 0.0f || contrast == 1.0f) return alpha;
        return Math.min(255, Math.round((float) Math.pow(alpha / 255.0, contrast) * 255.0f));
    }

    public Glyph getGlyph(char character) {
        synchronized (this) {
            if (!generated) privateGenerate();
            return glyphs.get(character);
        }
    }

    public void destroy() {
        synchronized (this) {
            generated = false;

            if (texture != null) texture.close();
            glyphs.clear();

            this.width = -1;
            this.height = -1;
        }
    }

    public boolean contains(char c) {
        return c >= include && c < exclude;
    }

    private int align(int value) {
        return smooth ? (value + ALIGN - 1) / ALIGN * ALIGN : value;
    }

    private Font getFontForGlyph(char c) {
        for (Font font1 : this.fonts) {
            if (font1.canDisplay(c)) {
                return font1;
            }
        }

        return this.fonts[0];
    }
}
