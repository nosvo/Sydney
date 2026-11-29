package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.animations.Animation;
import me.aidan.sydney.utils.animations.Easing;
import me.aidan.sydney.utils.minecraft.EntityUtils;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PotionsHudModule extends HudElement {
    public CategorySetting potionsCategory = new CategorySetting("Potions", "The settings for information about potion effects and their status.");
    public BooleanSetting potions = new BooleanSetting("Potions", "Enabled", "Renders the name and status of every potion effect you have.", new CategorySetting.Visibility(potionsCategory), true);
    public BooleanSetting potionIcons = new BooleanSetting("PotionIcons", "Icons", "Whether or not to render the icons next to the potion's name.", new CategorySetting.Visibility(potionsCategory), true);
    public ModeSetting potionColor = new ModeSetting("PotionColor", "Color", "The color that will be used in rendering the potion's text.", new CategorySetting.Visibility(potionsCategory), "Enhanced", new String[]{"Vanilla", "Enhanced", "Client"});
    public ModeSetting potionSorting = new ModeSetting("PotionSorting", "Sorting", "The sorting for the potion effects rendered.", new CategorySetting.Visibility(potionsCategory), "Alphabetical", new String[]{"None", "Width", "Alphabetical"});
    public ModeSetting vanillaPotions = new ModeSetting("VanillaPotions", "The way that the vanilla potion icons will be handled.", new CategorySetting.Visibility(potionsCategory), "Hide", new String[]{"Keep", "Move", "Hide"});

    private final Animation potionsAnimation = new Animation(300, Easing.Method.EASE_OUT_CUBIC);
    private List<PotionEntry> potionEntries = new ArrayList<>();
    private int rowCount;

    public PotionsHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) return;

        List<PotionEntry> potionList = new ArrayList<>();

        if (potions.getValue()) {
            Comparator<StatusEffectInstance> widthComparator = Comparator.comparingInt(e -> -Sydney.FONT_MANAGER.getWidth(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1)));
            Comparator<StatusEffectInstance> alphabeticalComparator = Comparator.comparing(e -> e.getEffectType().value().getName().getString());

            List<StatusEffectInstance> effects = mc.player.getStatusEffects().stream()
                    .sorted(potionSorting.getValue().equalsIgnoreCase("Width") ? widthComparator : alphabeticalComparator)
                    .toList();

            for (StatusEffectInstance effect : effects) {
                String text = getPotionText(effect);
                Sprite sprite = null;

                if (potionIcons.getValue()) sprite = mc.getStatusEffectSpriteManager().getSprite(effect.getEffectType());

                Color color = null;
                if (potionColor.getValue().equalsIgnoreCase("Vanilla")) {
                    color = new Color(effect.getEffectType().value().getColor());
                } else if (potionColor.getValue().equalsIgnoreCase("Enhanced")) {
                    color = EntityUtils.POTION_COLORS.containsKey(effect.getEffectType().value()) ? EntityUtils.POTION_COLORS.get(effect.getEffectType().value()) : new Color(effect.getEffectType().value().getColor());
                }

                potionList.add(new PotionEntry(effect.getEffectType().value().getName().getString(), text, sprite, color, true));
            }
        }

        potionEntries = withGhosts(potionEntries, potionList, PotionEntry::id, PotionEntry::ghost, key -> animator.peek("potion", key, "w") > 0.5f);
        animator.prune("potion", idsOf(potionEntries, PotionEntry::id));
    }

    @Override
    public void render(RenderOverlayEvent event) {
        rowCount = 0;
        if (mc.player == null) return;

        MatrixStack matrices = event.getMatrices();
        DrawContext context = event.getContext();

        float chatOffset = hud.getInformation().informationChatOffset.getValue() ? hud.getChatOffset() : 0;
        float height = Sydney.FONT_MANAGER.getHeight();
        float screenWidth = mc.getWindow().getScaledWidth();
        float screenHeight = mc.getWindow().getScaledHeight();

        int offset = 0;
        for (PotionEntry entry : potionEntries) {
            float row;
            if (entry.present()) {
                row = animator.smooth("potion", entry.id(), "row", offset);
                offset++;
            } else {
                row = animator.peek("potion", entry.id(), "row");
            }

            float width = animator.smooth("potion", entry.id(), "w", entry.present() ? Sydney.FONT_MANAGER.getWidth(entry.text()) + 2 : 0, 0);
            float x = screenWidth - width;
            float y = screenHeight - chatOffset - 2 - height - (height * row);

            if (entry.sprite() != null) {
                matrices.push();
                matrices.translate(x - height - 2, y - 1, 0);
                context.drawSpriteStretched(RenderLayer::getGuiTextured, entry.sprite(), 0, 0, Sydney.FONT_MANAGER.getHeight(), Sydney.FONT_MANAGER.getHeight());
                matrices.pop();
            }

            hud.drawText(context, entry.text(), x, y, potionColor.getValue().equals("Client") && hud.getColor().colorMode.getValue().equals("Rainbow") && hud.getColor().rainbowMode.getValue().equals("Horizontal"), entry.color());
        }

        rowCount = offset;
    }

    public float getModuleListOffset() {
        return potionsAnimation.get(!vanillaPotions.getValue().equalsIgnoreCase("Move") || mc.player.getStatusEffects().isEmpty() ? 0 : (EntityUtils.hasNegativeEffects(mc.player) ? 51 : 25));
    }

    public int getRowCount() {
        return rowCount;
    }

    private String getPotionText(StatusEffectInstance effect) {
        return effect.getEffectType().value().getName().getString() + " " + (effect.getAmplifier() + 1) + " " + Formatting.WHITE + StatusEffectUtil.getDurationText(effect, 1.0F, mc.world.getTickManager().getTickRate()).getString().replace(Text.translatable("effect.duration.infinite").getString(), "**:**");
    }

    public record PotionEntry(String id, String text, Sprite sprite, Color color, boolean present) {
        public PotionEntry ghost() {
            return new PotionEntry(id, text, sprite, color, false);
        }
    }
}
