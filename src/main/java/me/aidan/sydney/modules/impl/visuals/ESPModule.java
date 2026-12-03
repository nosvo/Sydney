package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.events.impl.RenderWorldEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ColorSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.graphics.Renderer2D;
import me.aidan.sydney.utils.graphics.Renderer3D;
import me.aidan.sydney.utils.minecraft.EntityUtils;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RegisterModule(name = "ESP", description = "Renders a box ESP around entities that you have selected.", category = Module.Category.VISUALS)
public class ESPModule extends Module {
    public BooleanSetting players = new BooleanSetting("Players", "Renders the box ESP on player entities.", true);
    public BooleanSetting hostiles = new BooleanSetting("Hostiles", "Renders the box ESP on hostile entities.", true);
    public BooleanSetting animals = new BooleanSetting("Animals", "Renders the box ESP on animal entities.", true);
    public BooleanSetting ambient = new BooleanSetting("Ambient", "Renders the box ESP on ambient entities.", false);
    public BooleanSetting invisibles = new BooleanSetting("Invisibles", "Renders the box ESP on invisible entities.", true);
    public BooleanSetting items = new BooleanSetting("Items", "Renders the box ESP on item entities.", true);
    public BooleanSetting others = new BooleanSetting("Others", "Renders the box ESP on miscellaneous entities.", false);

    public ModeSetting type = new ModeSetting("Type", "The type of rendering that will be used for the ESP.", "3D", new String[]{"3D", "2D"});
    public ModeSetting mode = new ModeSetting("Mode", "The rendering that will be applied to the target entities.", "Both", new String[]{"None", "Fill", "Outline", "Both"});
    public ColorSetting fillColor = new ColorSetting("FillColor", "The color that will be used for the fill rendering.", new ModeSetting.Visibility(mode, "Fill", "Both"), ColorUtils.getDefaultFillColor());
    public ColorSetting outlineColor = new ColorSetting("OutlineColor", "The color that will be used for the outline rendering.", new ModeSetting.Visibility(mode, "Outline", "Both"), ColorUtils.getDefaultOutlineColor());

    public NumberSetting width = new NumberSetting("Width", "The amount of pixels that the 2D frame will be extended by horizontally.", new ModeSetting.Visibility(type, "2D"), 0.0f, -20.0f, 20.0f);
    public NumberSetting height = new NumberSetting("Height", "The amount of pixels that the 2D frame will be extended by vertically.", new ModeSetting.Visibility(type, "2D"), 0.0f, -20.0f, 20.0f);
    public ModeSetting fillMode = new ModeSetting("Fill", "The style of the fill used in the 2D rendering.", new ModeSetting.Visibility(type, "2D"), "Flat", new String[]{"Flat", "Gradient"});
    public BooleanSetting health = new BooleanSetting("Health", "Renders the entity's health as a black bar on the left side of the 2D frame.", new ModeSetting.Visibility(type, "2D"), true);

    private static final float DETAIL_REFERENCE_SIZE = 40.0f;
    private static final long FADE_DURATION = 400L;

    private List<Entity> targetEntities = new ArrayList<>();
    private final Map<Entity, Long> fadingEntities = new LinkedHashMap<>();

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (mc.world == null) return;

        List<Entity> targetEntities = new ArrayList<>();
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player) continue;
            if (!isValidEntity(entity)) continue;

            targetEntities.add(entity);
        }

        long now = System.currentTimeMillis();
        for (Entity entity : this.targetEntities) {
            if (!targetEntities.contains(entity) || !entity.isAlive() || entity.isRemoved()) fadingEntities.putIfAbsent(entity, now);
        }

        fadingEntities.entrySet().removeIf(entry -> now - entry.getValue() > FADE_DURATION);

        this.targetEntities = targetEntities;
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldEvent event) {
        if (mc.world == null) return;
        if (targetEntities.isEmpty()) return;
        if (type.getValue().equalsIgnoreCase("2D")) return;

        for (Entity entity : targetEntities) {
            Box box = getBox(entity, event.getTickDelta());

            if (mode.getValue().equalsIgnoreCase("Fill") || mode.getValue().equalsIgnoreCase("Both")) Renderer3D.renderBox(event.getMatrices(), box, fillColor.getColor());
            if (mode.getValue().equalsIgnoreCase("Outline") || mode.getValue().equalsIgnoreCase("Both")) Renderer3D.renderBoxOutline(event.getMatrices(), box, outlineColor.getColor());
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderOverlayEvent event) {
        if (mc.world == null) return;
        if (!type.getValue().equalsIgnoreCase("2D")) return;

        long now = System.currentTimeMillis();
        fadingEntities.entrySet().removeIf(entry -> now - entry.getValue() > FADE_DURATION);

        MatrixStack matrices = event.getMatrices();

        for (Entity entity : targetEntities) {
            if (fadingEntities.containsKey(entity)) continue;
            renderEntity(matrices, entity, event.getTickDelta(), 1.0f);
        }

        for (Map.Entry<Entity, Long> entry : fadingEntities.entrySet()) {
            float alpha = 1.0f - (now - entry.getValue()) / (float) FADE_DURATION;
            if (alpha <= 0.05f) continue;

            renderEntity(matrices, entry.getKey(), event.getTickDelta(), alpha);
        }
    }

    private void renderEntity(MatrixStack matrices, Entity entity, float tickDelta, float alpha) {
        float[] bounds = getFrameBounds(entity, tickDelta);
        if (bounds == null) return;

        float detailScale = getDetailScale(bounds);

        if (mode.getValue().equalsIgnoreCase("Fill") || mode.getValue().equalsIgnoreCase("Both")) renderFill(matrices, bounds[0], bounds[1], bounds[2], bounds[3], alpha);
        if (mode.getValue().equalsIgnoreCase("Outline") || mode.getValue().equalsIgnoreCase("Both")) renderOutline(matrices, bounds[0], bounds[1], bounds[2], bounds[3], detailScale, alpha);
        if (health.getValue()) renderHealth(matrices, entity, bounds, detailScale, alpha);
    }

    public float[] getFrameBounds(Entity entity, float tickDelta) {
        if (mc.world == null) return null;
        if (!type.getValue().equalsIgnoreCase("2D")) return null;
        if (!targetEntities.contains(entity) && !fadingEntities.containsKey(entity)) return null;

        float screenWidth = mc.getWindow().getScaledWidth();
        float screenHeight = mc.getWindow().getScaledHeight();

        float[] bounds = projectBounds(getBox(entity, tickDelta), screenWidth, screenHeight);
        if (bounds == null) return null;

        bounds[0] = MathHelper.clamp(bounds[0] - width.getValue().floatValue(), 0.0f, screenWidth);
        bounds[1] = MathHelper.clamp(bounds[1] - height.getValue().floatValue(), 0.0f, screenHeight);
        bounds[2] = MathHelper.clamp(bounds[2] + width.getValue().floatValue(), 0.0f, screenWidth);
        bounds[3] = MathHelper.clamp(bounds[3] + height.getValue().floatValue(), 0.0f, screenHeight);

        if (bounds[2] - bounds[0] < 1.0f || bounds[3] - bounds[1] < 1.0f) return null;
        return bounds;
    }

    private void renderFill(MatrixStack matrices, float left, float top, float right, float bottom, float alpha) {
        Color color = ColorUtils.getColor(fillColor.getColor(), (int) (fillColor.getColor().getAlpha() * alpha));

        if (!fillMode.getValue().equalsIgnoreCase("Gradient")) {
            Renderer2D.renderQuad(matrices, left, top, right, bottom, color);
            return;
        }

        Color transparent = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
        float middle = top + (bottom - top) / 2.0f;

        Renderer2D.renderGradient(matrices, left, top, right, middle, color, transparent);
        Renderer2D.renderGradient(matrices, left, middle, right, bottom, transparent, color);
    }

    private void renderHealth(MatrixStack matrices, Entity entity, float[] bounds, float detailScale, float alpha) {
        if (!(entity instanceof LivingEntity livingEntity)) return;

        float maxHealth = livingEntity.getMaxHealth();
        if (maxHealth <= 0.0f) return;

        float ratio = MathHelper.clamp(livingEntity.getHealth() / maxHealth, 0.0f, 1.0f);
        Color healthColor = Color.getHSBColor(ratio / 3.0f, 1.0f, 1.0f);

        float guiScale = (float) Math.max(1.0, mc.getWindow().getScaleFactor());
        float pixel = 1.0f / guiScale;
        float gap = Math.max(3.0f / guiScale * Math.max(detailScale, 0.5f), pixel);

        float right = snapToPixel(bounds[0] - gap, guiScale);
        float left = snapToPixel(right - Math.max(4.0f / guiScale * detailScale, pixel * 3.0f), guiScale);
        float top = snapToPixel(bounds[1], guiScale);
        float bottom = snapToPixel(bounds[3], guiScale);

        int barWidth = Math.round((right - left) * guiScale);
        int barHeight = Math.round((bottom - top) * guiScale);
        if (barWidth < 1 || barHeight < 1) return;

        int borderPixels = Math.max(0, Math.min(Math.max(1, Math.round(barWidth * 0.25f)), (Math.min(barWidth, barHeight) - 1) / 2));
        float border = borderPixels / guiScale;

        float fillTop = MathHelper.clamp(snapToPixel(bottom - (bottom - top) * ratio, guiScale), top + border, bottom - border);

        Renderer2D.renderQuad(matrices, left, top, right, bottom, new Color(0, 0, 0, (int) (255 * alpha)));
        Renderer2D.renderQuad(matrices, left + border, fillTop, right - border, bottom - border, ColorUtils.getColor(healthColor, (int) (healthColor.getAlpha() * alpha)));
    }

    private static float snapToPixel(float value, float guiScale) {
        return Math.round(value * guiScale) / guiScale;
    }

    private float getDetailScale(float[] bounds) {
        float size = Math.min(bounds[2] - bounds[0], bounds[3] - bounds[1]);
        return MathHelper.clamp(size / DETAIL_REFERENCE_SIZE, 0.3f, 1.0f);
    }

    private void renderOutline(MatrixStack matrices, float left, float top, float right, float bottom, float detailScale, float alpha) {
        int outlineAlpha = (int) (255 * alpha);
        Color sideColor = new Color(0, 0, 0, outlineAlpha);
        Color cornerColor = new Color(64, 64, 64, outlineAlpha);

        float sideHalf = 0.25f * detailScale;
        float armHalf = 0.5f * detailScale;
        float armLength = 3.0f * detailScale;

        Renderer2D.renderQuad(matrices, left, top - sideHalf, right, top + sideHalf, sideColor);
        Renderer2D.renderQuad(matrices, left, bottom - sideHalf, right, bottom + sideHalf, sideColor);
        Renderer2D.renderQuad(matrices, left - sideHalf, top + sideHalf, left + sideHalf, bottom - sideHalf, sideColor);
        Renderer2D.renderQuad(matrices, right - sideHalf, top + sideHalf, right + sideHalf, bottom - sideHalf, sideColor);

        float horizontal = Math.max(0.0f, Math.min(armLength, (right - left) * 0.5f - armHalf));
        float vertical = Math.max(0.0f, Math.min(armLength, (bottom - top) * 0.5f - armHalf));

        for (int sideX = 0; sideX < 2; sideX++) {
            float edgeX = sideX == 0 ? left : right;
            float armStartX = sideX == 0 ? edgeX - armHalf : edgeX - armHalf - horizontal;
            float armEndX = sideX == 0 ? edgeX + armHalf + horizontal : edgeX + armHalf;

            for (int sideY = 0; sideY < 2; sideY++) {
                float edgeY = sideY == 0 ? top : bottom;
                float armStartY = sideY == 0 ? edgeY + armHalf : edgeY - armHalf - vertical;
                float armEndY = sideY == 0 ? edgeY + armHalf + vertical : edgeY - armHalf;

                Renderer2D.renderQuad(matrices, armStartX, edgeY - armHalf, armEndX, edgeY + armHalf, cornerColor);
                Renderer2D.renderQuad(matrices, edgeX - armHalf, armStartY, edgeX + armHalf, armEndY, cornerColor);
            }
        }
    }

    private float[] projectBounds(Box box, float screenWidth, float screenHeight) {
        float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        boolean visible = false;

        for (int corner = 0; corner < 8; corner++) {
            Vec3d projected = Renderer2D.project(new Vec3d((corner & 1) == 0 ? box.minX : box.maxX, (corner & 2) == 0 ? box.minY : box.maxY, (corner & 4) == 0 ? box.minZ : box.maxZ));
            if (projected == null) continue;

            left = Math.min(left, (float) projected.x);
            top = Math.min(top, (float) projected.y);
            right = Math.max(right, (float) projected.x);
            bottom = Math.max(bottom, (float) projected.y);
            visible = true;
        }

        if (!visible) return null;

        left = MathHelper.clamp(left, 0.0f, screenWidth);
        top = MathHelper.clamp(top, 0.0f, screenHeight);
        right = MathHelper.clamp(right, 0.0f, screenWidth);
        bottom = MathHelper.clamp(bottom, 0.0f, screenHeight);

        if (right - left < 1.0f || bottom - top < 1.0f) return null;
        return new float[]{left, top, right, bottom};
    }

    private Box getBox(Entity entity, float tickDelta) {
        Vec3d pos = EntityUtils.getRenderPos(entity, tickDelta);
        return new Box(pos.x - entity.getBoundingBox().getLengthX()/2, pos.y, pos.z - entity.getBoundingBox().getLengthZ()/2, pos.x + entity.getBoundingBox().getLengthX()/2, pos.y + entity.getBoundingBox().getLengthY(), pos.z + entity.getBoundingBox().getLengthZ()/2);
    }

    private boolean isValidEntity(Entity entity) {
        if (players.getValue() && entity.getType() == EntityType.PLAYER) return true;
        if (hostiles.getValue() && entity.getType().getSpawnGroup() == SpawnGroup.MONSTER) return true;
        if (animals.getValue() && (entity.getType().getSpawnGroup() == SpawnGroup.CREATURE || entity.getType().getSpawnGroup() == SpawnGroup.WATER_CREATURE || entity.getType().getSpawnGroup() == SpawnGroup.WATER_AMBIENT || entity.getType().getSpawnGroup() == SpawnGroup.UNDERGROUND_WATER_CREATURE || entity.getType().getSpawnGroup() == SpawnGroup.AXOLOTLS))
            return true;
        if (ambient.getValue() && entity.getType().getSpawnGroup() == SpawnGroup.AMBIENT) return true;
        if (invisibles.getValue() && entity.isInvisible()) return true;
        if (items.getValue() && (entity.getType() == EntityType.ITEM || entity.getType() == EntityType.EXPERIENCE_BOTTLE)) return true;
        return others.getValue();
    }
}
