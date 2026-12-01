package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.RenderEntityEvent;
import me.aidan.sydney.events.impl.RenderHandEvent;
import me.aidan.sydney.events.impl.RenderShaderEvent;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;

import java.awt.*;

@RegisterModule(name = "Shaders", description = "Overlays specified entities with a customizable shader.", category = Module.Category.VISUALS)
public class ShadersModule extends Module {
    public CategorySetting targets = new CategorySetting("Targets", "The things that the shader rendering will be applied onto.");
    public BooleanSetting players = new BooleanSetting("Players", "Renders the shader effect on player entities.", new CategorySetting.Visibility(targets), true);
    public BooleanSetting hostiles = new BooleanSetting("Hostiles", "Renders the shader effect on hostile entities.", new CategorySetting.Visibility(targets), true);
    public BooleanSetting animals = new BooleanSetting("Animals", "Renders the shader effect on animal entities.", new CategorySetting.Visibility(targets), true);
    public BooleanSetting ambient = new BooleanSetting("Ambient", "Renders the shader effect on ambient entities.", new CategorySetting.Visibility(targets), false);
    public BooleanSetting invisibles = new BooleanSetting("Invisibles", "Renders the shader effect on invisible entities.", new CategorySetting.Visibility(targets), true);
    public BooleanSetting items = new BooleanSetting("Items", "Renders the shader effect on item entities.", new CategorySetting.Visibility(targets), true);
    public BooleanSetting crystals = new BooleanSetting("Crystals", "Renders the shader effect on crystal entities.", new CategorySetting.Visibility(targets), true);
    public BooleanSetting others = new BooleanSetting("Others", "Renders the shader effect on miscellaneous entities.", new CategorySetting.Visibility(targets), false);
    public BooleanSetting hands = new BooleanSetting("Hands", "Renders the shader effect on your hands.", new CategorySetting.Visibility(targets), true);

    public ModeSetting shader = new ModeSetting("Shader", "The shader that will be applied to the targets.", "Generic", new String[]{"Generic", "Bloom"});
    public NumberSetting quality = new NumberSetting("Quality", "The quality of the bloom effect's blur.", new ModeSetting.Visibility(shader, "Bloom"), 3, 0, 6);
    public NumberSetting intensity = new NumberSetting("Intensity", "The intensity of the bloom effect's glow.", new ModeSetting.Visibility(shader, "Bloom"), 1.0f, 0.0f, 6.0f);
    public NumberSetting samples = new NumberSetting("Samples", "The amount of blur samples used by the bloom effect.", new ModeSetting.Visibility(shader, "Bloom"), 2, 1, 6);

    public ModeSetting mode = new ModeSetting("Mode", "The rendering that will be applied to the target block.", "Both", new String[]{"Fill", "Outline", "Both"});
    public ColorSetting fillColor = new ColorSetting("FillColor", "The color that will be used for the fill rendering.", new ModeSetting.Visibility(mode, "Fill", "Both"), ColorUtils.getDefaultFillColor());
    public ColorSetting outlineColor = new ColorSetting("OutlineColor", "The color that will be used for the outline rendering.", new ModeSetting.Visibility(mode, "Outline", "Both"), ColorUtils.getDefaultOutlineColor());
    public NumberSetting lineWidth = new NumberSetting("LineWidth", "The width of the shader's outline.", new ModeSetting.Visibility(mode, "Outline", "Both"), 3.0f, 1.0f, 10.0f);
    public ModeSetting friends = new ModeSetting("Friends",  "The color that will be applied to friended entities.", "Default", new String[]{"Default", "Custom", "Sync"});
    public ColorSetting friendColor = new ColorSetting("FriendColor", "The color that will be used for the shader effect on friends.", new ModeSetting.Visibility(friends, "Custom"), new ColorSetting.Color(new Color(85, 255, 255, ColorUtils.getDefaultFillColor().getColor().getAlpha()), false, false));

    @SubscribeEvent
    public void onRenderShader(RenderShaderEvent event) {
        if (mc.player == null || mc.world == null) return;

        Sydney.SHADER_MANAGER.prepare();
    }

    @SubscribeEvent
    public void onRenderEntity(RenderEntityEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!isValidEntity(event.getEntity())) return;

        Color color = getFriendColor(event.getEntity());
        event.setVertexConsumers(Sydney.SHADER_MANAGER.create(event.getVertexConsumers(), color != null ? color : fillColor.getColor()));
    }

    @SubscribeEvent
    public void onRenderEntity$POST(RenderEntityEvent.Post event) {
        if (mc.player == null || mc.world == null) return;

        if (players.getValue() || hostiles.getValue() || animals.getValue() || ambient.getValue() || invisibles.getValue() || items.getValue() || crystals.getValue() || others.getValue()) {
            Sydney.SHADER_MANAGER.getVertexConsumerProvider().draw();
        }

        if (!hands.getValue()) renderShader();
    }

    @SubscribeEvent
    public void onRenderHand(RenderHandEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!hands.getValue()) return;

        event.setVertexConsumers(Sydney.SHADER_MANAGER.create(event.getVertexConsumers(), fillColor.getColor()));
    }

    @SubscribeEvent
    public void onRenderHand$POST(RenderHandEvent.Post event) {
        if (mc.player == null || mc.world == null) return;
        if (!hands.getValue()) return;

        Sydney.SHADER_MANAGER.getVertexConsumerProvider().draw();
    }

    @SubscribeEvent
    public void onRenderShader$POST(RenderShaderEvent.Post event) {
        if (mc.player == null || mc.world == null) return;
        if (!hands.getValue()) return;

        renderShader();
    }

    private void renderShader() {
        if (shader.getValue().equalsIgnoreCase("Bloom")) {
            Sydney.SHADER_MANAGER.renderBloom(fillColor.getColor().getAlpha() / 255.0f, intensity.getValue().floatValue(), quality.getValue().intValue() * samples.getValue().intValue(), fillColor.getColor());
            return;
        }

        Sydney.SHADER_MANAGER.render(mode.getValue().equalsIgnoreCase("Fill") ? 0 : mode.getValue().equalsIgnoreCase("Outline") ? 1 : 2, fillColor.getColor().getAlpha() / 255.0f, lineWidth.getValue().floatValue(), outlineColor.getColor(), getFriendColor());
    }

    private Color getFriendColor(Entity entity) {
        if (!(entity instanceof PlayerEntity player)) return null;
        if (!Sydney.FRIEND_MANAGER.contains(player.getName().getString())) return null;

        return getFriendColor();
    }

    private Color getFriendColor() {
        if (friends.getValue().equals("Sync")) return null;

        return friends.getValue().equals("Default") ? Sydney.FRIEND_MANAGER.getDefaultFriendColor() : friendColor.getColor();
    }

    public boolean isValidEntity(Entity entity) {
        if (players.getValue() && entity.getType() == EntityType.PLAYER) return true;
        if (hostiles.getValue() && entity.getType().getSpawnGroup() == SpawnGroup.MONSTER) return true;
        if (animals.getValue() && (entity.getType().getSpawnGroup() == SpawnGroup.CREATURE || entity.getType().getSpawnGroup() == SpawnGroup.WATER_CREATURE || entity.getType().getSpawnGroup() == SpawnGroup.WATER_AMBIENT || entity.getType().getSpawnGroup() == SpawnGroup.UNDERGROUND_WATER_CREATURE || entity.getType().getSpawnGroup() == SpawnGroup.AXOLOTLS))
            return true;
        if (ambient.getValue() && entity.getType().getSpawnGroup() == SpawnGroup.AMBIENT) return true;
        if (invisibles.getValue() && entity.isInvisible()) return true;
        if (items.getValue() && (entity.getType() == EntityType.ITEM || entity.getType() == EntityType.EXPERIENCE_BOTTLE)) return true;
        if (crystals.getValue() && entity.getType() == EntityType.END_CRYSTAL) return true;
        return others.getValue();
    }
}