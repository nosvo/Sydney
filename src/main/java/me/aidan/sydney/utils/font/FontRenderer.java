package me.aidan.sydney.utils.font;

import com.google.common.base.Preconditions;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.SneakyThrows;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.client.FontModule;
import me.aidan.sydney.modules.impl.miscellaneous.NameProtectModule;
import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.client.render.VertexFormat.DrawMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.awt.*;
import java.io.Closeable;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class FontRenderer implements Closeable, IMinecraft {
    private static final int QUALITY = 4;

    private final Int2ObjectMap<ObjectList<DrawEntry>> glyphPages = new Int2ObjectOpenHashMap<>();
    private final ObjectList<GlyphMap> maps = new ObjectArrayList<>();
    private final ObjectList<GlyphMap> sharpMaps = new ObjectArrayList<>();
    private final ObjectList<GlyphMap> boldMaps = new ObjectArrayList<>();
    private final ObjectList<GlyphMap> sharpBoldMaps = new ObjectArrayList<>();

    private final Font[] baseFonts;
    private Font[] fonts;
    private Font[] sharpFonts;
    private Font[] boldFonts;
    private Font[] sharpBoldFonts;

    private final float size;
    private final float softness;
    private final float contrast;
    private final int charsPerPage;
    private final int padding;

    private int multiplier = 0;
    private int previousGameScale = -1;
    private boolean initialized;

    private final ReentrantReadWriteLock LOCK = new ReentrantReadWriteLock();

    public FontRenderer(Font[] fonts, float size) {
        this(fonts, size, 256, 5, 0.0f, 0.0f);
    }

    public FontRenderer(Font[] fonts, float size, int charactersPerPage, int paddingBetweenCharacters) {
        this(fonts, size, charactersPerPage, paddingBetweenCharacters, 0.0f, 0.0f);
    }

    public FontRenderer(Font[] fonts, float size, int charactersPerPage, int paddingBetweenCharacters, float softness, float contrast) {
        Preconditions.checkArgument(size > 0, "size <= 0");
        Preconditions.checkArgument(fonts.length > 0, "fonts.length <= 0");
        Preconditions.checkArgument(charactersPerPage > 4, "Unreasonable charactersPerPage count");
        Preconditions.checkArgument(paddingBetweenCharacters > 0, "paddingBetweenCharacters <= 0");
        Preconditions.checkArgument(softness >= 0.0f && Float.isFinite(softness), "softness must be finite and non-negative");
        Preconditions.checkArgument(contrast >= 0.0f && Float.isFinite(contrast), "contrast must be finite and non-negative");

        this.baseFonts = fonts;
        this.size = size;
        this.softness = softness;
        this.contrast = contrast;
        this.charsPerPage = charactersPerPage;
        this.padding = paddingBetweenCharacters;

        init(fonts, size);
    }

    public void drawString(MatrixStack matrices, String text, float x, float y, int color, boolean dropShadow) {
        drawText(matrices, Text.literal(text).styled(it -> it.withParent(Style.EMPTY.withColor(color))).asOrderedText(), x, y, color, dropShadow);
    }

    public void drawText(MatrixStack matrices, OrderedText text, float x, float y, int color, boolean dropShadow) {
        if (((int) mc.getWindow().getScaleFactor()) != this.previousGameScale) {
            close();
            init(this.baseFonts, this.size);
        }

        if (Sydney.MODULE_MANAGER != null && Sydney.MODULE_MANAGER.getModule(FontModule.class).isToggled()) {
            x += Sydney.MODULE_MANAGER.getModule(FontModule.class).xOffset.getValue().floatValue();
            y += Sydney.MODULE_MANAGER.getModule(FontModule.class).yOffset.getValue().floatValue();
        }

        if ((color & -67108864) == 0) color |= -16777216;
        if (dropShadow) color = (color & 16579836) >> 2 | color & -16777216;

        float red = (float) (color >> 16 & 255) / 255.0F;
        float green = (float) (color >> 8 & 255) / 255.0F;
        float blue = (float) (color & 255) / 255.0F;
        float alpha = (float) (color >> 24 & 255) / 255.0F;

        float matrixScale = matrices.peek().getPositionMatrix().getScale(new Vector3f()).x();
        boolean world = matrixScale < 0.9f || matrixScale > 1.1f;

        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(1.0f / this.multiplier, 1.0f / this.multiplier, 1.0f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        Matrix4f matrix4f = matrices.peek().getPositionMatrix();

        float[] currentX = {0};

        synchronized (glyphPages) {
            text.accept((index, style, codePoint) -> {
                char[] chars = Character.toChars(codePoint);
                boolean bold = style.isBold();

                float currentRed = red;
                float currentGreen = green;
                float currentBlue = blue;

                if (style.getColor() != null) {
                    int rgb = style.getColor().getRgb();

                    if ((rgb & -67108864) == 0) rgb |= -16777216;
                    if (dropShadow) rgb = (rgb & 16579836) >> 2 | rgb & -16777216;

                    currentRed = (float) ((rgb >> 16) & 0xFF) / 255.0F;
                    currentGreen = (float) ((rgb >> 8) & 0xFF) / 255.0F;
                    currentBlue = (float) (rgb & 0xFF) / 255.0F;
                }

                for (char character : chars) {
                    Glyph glyph = locateGlyph(character, bold);
                    if (glyph == null) continue;

                    if (glyph.value() != ' ') {
                        Glyph sharp = world ? locateSharpGlyph(character, bold) : null;

                        Glyph source = sharp != null ? sharp : glyph;
                        float textureScale = sharp != null ? QUALITY : 1.0f;
                        int softPadding = source.parent().getSoftPadding();
                        float drawWidth = (source.width() + softPadding * 2.0f) / textureScale;
                        float drawHeight = (source.height() + softPadding * 2.0f) / textureScale;

                        glyphPages.computeIfAbsent(source.parent().getTexture().getGlId(), integer -> new ObjectArrayList<>()).add(new DrawEntry(currentX[0] - softPadding / textureScale, -softPadding / textureScale, currentRed, currentGreen, currentBlue, source, drawWidth, drawHeight));
                    }

                    currentX[0] += glyph.width();
                }

                return true;
            });

            for (int glId : glyphPages.keySet()) {
                RenderSystem.setShaderTexture(0, glId);

                List<DrawEntry> objects = glyphPages.get(glId);

                BufferBuilder buffer = RenderSystem.renderThreadTesselator().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

                for (DrawEntry object : objects) {
                    Glyph glyph = object.toDraw;
                    GlyphMap parent = glyph.parent();

                    int softPadding = parent.getSoftPadding();
                    float u1 = (float) (glyph.u() - softPadding) / parent.getWidth();
                    float v1 = (float) (glyph.v() - softPadding) / parent.getHeight();
                    float u2 = (float) (glyph.u() + glyph.width() + softPadding) / parent.getWidth();
                    float v2 = (float) (glyph.v() + glyph.height() + softPadding) / parent.getHeight();

                    buffer.vertex(matrix4f, object.atX + 0, object.atY + object.drawHeight, 0).texture(u1, v2).color(object.r, object.g, object.b, alpha);
                    buffer.vertex(matrix4f, object.atX + object.drawWidth, object.atY + object.drawHeight, 0).texture(u2, v2).color(object.r, object.g, object.b, alpha);
                    buffer.vertex(matrix4f, object.atX + object.drawWidth, object.atY + 0, 0).texture(u2, v1).color(object.r, object.g, object.b, alpha);
                    buffer.vertex(matrix4f, object.atX + 0, object.atY + 0, 0).texture(u1, v1).color(object.r, object.g, object.b, alpha);
                }

                BufferRenderer.drawWithGlobalProgram(buffer.end());
            }

            glyphPages.clear();
        }

        RenderSystem.disableBlend();

        matrices.pop();
    }

    public float getTextWidth(String text) {
        NameProtectModule module = Sydney.MODULE_MANAGER.getModule(NameProtectModule.class);
        if (module.isToggled()) text = text.replaceAll(mc.getSession().getUsername(), module.name.getValue());

        char[] characters = text.toCharArray();
        float width = 0;
        boolean bold = false;

        for (int i = 0; i < characters.length; i++) {
            char ch = characters[i];

            if (ch == '§') {
                if (i + 1 < characters.length) {
                    char code = Character.toLowerCase(characters[i + 1]);

                    if (code == 'l') bold = true;
                    else if (code == 'r' || (code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) bold = false;
                }

                i++;
                continue;
            }

            Glyph glyph = locateGlyph(ch, bold);
            if (glyph != null) {
                width += glyph.width() / (float) this.multiplier;
            }
        }

        return Math.max(width, 0);
    }

    public float getTextWidth(OrderedText text) {
        float[] dimensions = new float[2];
        text.accept((index, style, codePoint) -> {
            char character = (char) codePoint;

            Glyph glyph = locateGlyph(character, style.isBold());
            if (glyph != null) {
                dimensions[0] += (float) glyph.width() / (float) this.multiplier;
            }

            return true;
        });

        return Math.max(dimensions[0], dimensions[1]);
    }

    public float getHeight() {
        Glyph glyph = locateGlyph('A', false);
        if (glyph != null) return glyph.height() / (float) this.multiplier;
        return 0.0f;
    }

    public static String stripControlCodes(String text) {
        char[] chars = text.toCharArray();
        StringBuilder builder = new StringBuilder();

        for (int i = 0; i < chars.length; i++) {
            char character = chars[i];
            if (character == '§') {
                i++;
                continue;
            }

            builder.append(character);
        }

        return builder.toString();
    }

    private void init(Font[] fonts, float sizePx) {
        if (initialized) throw new IllegalStateException("Double call to init()");
        LOCK.writeLock().lock();

        try {
            this.previousGameScale = (int) mc.getWindow().getScaleFactor();
            this.multiplier = this.previousGameScale;
            this.fonts = new Font[fonts.length];
            this.sharpFonts = new Font[fonts.length];
            this.boldFonts = new Font[fonts.length];
            this.sharpBoldFonts = new Font[fonts.length];

            for (int i = 0; i < fonts.length; i++) {
                int boldStyle = fonts[i].getStyle() | Font.BOLD;

                this.fonts[i] = fonts[i].deriveFont(sizePx * this.multiplier);
                this.sharpFonts[i] = fonts[i].deriveFont(sizePx * this.multiplier * QUALITY);
                this.boldFonts[i] = fonts[i].deriveFont(boldStyle, sizePx * this.multiplier);
                this.sharpBoldFonts[i] = fonts[i].deriveFont(boldStyle, sizePx * this.multiplier * QUALITY);
            }

            initialized = true;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    private Glyph locateGlyph(char glyph, boolean bold) {
        return bold ? locate(glyph, boldMaps, boldFonts, false) : locate(glyph, maps, fonts, false);
    }

    private Glyph locateSharpGlyph(char glyph, boolean bold) {
        return bold ? locate(glyph, sharpBoldMaps, sharpBoldFonts, true) : locate(glyph, sharpMaps, sharpFonts, true);
    }

    private Glyph locate(char glyph, ObjectList<GlyphMap> list, Font[] source, boolean smooth) {
        LOCK.readLock().lock();
        try {
            for (GlyphMap map : list) {
                if (map.contains(glyph)) {
                    return map.getGlyph(glyph);
                }
            }
        } finally {
            LOCK.readLock().unlock();
        }

        int base = charsPerPage * (int) Math.floor((double) glyph / (double) charsPerPage);
        float mapSoftness = this.softness * (smooth ? QUALITY : 1.0f);
        GlyphMap map = new GlyphMap(source, (char) base, (char) (base + charsPerPage), smooth ? padding * QUALITY : padding, smooth, mapSoftness, this.contrast);
        LOCK.writeLock().lock();

        try {
            map.generate();
            list.add(map);
        } finally {
            LOCK.writeLock().unlock();
        }

        return map.getGlyph(glyph);
    }

    @SneakyThrows @Override
    public void close() {
        LOCK.writeLock().lock();
        try {
            for (GlyphMap map : maps) map.destroy();
            for (GlyphMap map : sharpMaps) map.destroy();
            for (GlyphMap map : boldMaps) map.destroy();
            for (GlyphMap map : sharpBoldMaps) map.destroy();
            maps.clear();
            sharpMaps.clear();
            boldMaps.clear();
            sharpBoldMaps.clear();

            initialized = false;
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    public record DrawEntry(float atX, float atY, float r, float g, float b, Glyph toDraw, float drawWidth, float drawHeight) { }
}
