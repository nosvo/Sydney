package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ArmorWarnerHudModule extends HudElement {
    public CategorySetting armorWarnerCategory = new CategorySetting("Armor Warner", "The settings for the warning that appears when your armor is about to break.");
    public BooleanSetting armorWarner = new BooleanSetting("ArmorWarner", "Enabled", "Renders a warning at the top center of the screen whenever an armor piece is critically low on durability.", new CategorySetting.Visibility(armorWarnerCategory), true);
    public NumberSetting armorWarnerThreshold = new NumberSetting("ArmorWarnerThreshold", "Threshold", "The durability percentage at or below which an armor piece is considered critical.", new CategorySetting.Visibility(armorWarnerCategory), 15, 1, 100);
    public BooleanSetting armorWarnerPing = new BooleanSetting("ArmorWarnerPing", "Ping", "Plays the arrow hit sound whenever a new warning appears.", new CategorySetting.Visibility(armorWarnerCategory), true);

    private List<WarningEntry> armorWarnings = new ArrayList<>();
    private Set<String> warnedPieces = new HashSet<>();

    public ArmorWarnerHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) return;

        List<WarningEntry> warningList = new ArrayList<>();
        Set<String> active = new HashSet<>();

        if (armorWarner.getValue()) {
            int slot = 0;
            for (ItemStack stack : mc.player.getArmorItems()) {
                int maxDamage = stack.getMaxDamage();

                if (!stack.isEmpty() && maxDamage > 0) {
                    int percentage = ((maxDamage - stack.getDamage()) * 100) / maxDamage;

                    if (percentage <= armorWarnerThreshold.getValue().intValue()) {
                        String name = stack.getItem().getName().getString();

                        active.add(slot + ":" + name);
                        warningList.add(0, new WarningEntry(String.valueOf(slot), name + " critical! " + percentage + "%", true));
                    }
                }

                slot++;
            }

            if (armorWarnerPing.getValue() && !warnedPieces.containsAll(active)) {
                mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_ARROW_HIT_PLAYER, 1.0f, 1.0f));
            }
        }

        warnedPieces = active;

        float hiddenY = -Sydney.FONT_MANAGER.getHeight();
        armorWarnings = withGhosts(armorWarnings, warningList, WarningEntry::id, WarningEntry::ghost, key -> animator.peek("warning", key, "y") > hiddenY + 0.5f);
        animator.prune("warning", idsOf(armorWarnings, WarningEntry::id));
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null) return;

        float height = Sydney.FONT_MANAGER.getHeight();
        float baseY = hud.getWelcomer().welcomer.getValue() ? 6 + height + 2 : 6;
        float lineHeight = height + 1;

        int index = 0;
        for (WarningEntry entry : armorWarnings) {
            float target = -height;

            if (entry.present()) {
                target = baseY + (index * lineHeight);
                index++;
            }

            float width = animator.smooth("warning", entry.id(), "w", Sydney.FONT_MANAGER.getWidth(entry.text()));
            float y = animator.smooth("warning", entry.id(), "y", target, -height);

            hud.drawText(event.getContext(), entry.text(), mc.getWindow().getScaledWidth() / 2.0f - width / 2.0f, y, false, Color.RED);
        }
    }

    public record WarningEntry(String id, String text, boolean present) {
        public WarningEntry ghost() {
            return new WarningEntry(id, text, false);
        }
    }
}
