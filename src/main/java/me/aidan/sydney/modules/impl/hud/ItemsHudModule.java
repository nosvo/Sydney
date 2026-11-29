package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.GameMode;

import java.awt.*;

public class ItemsHudModule extends HudElement {
    public CategorySetting itemsCategory = new CategorySetting("Items", "The settings for information about items in your inventory and specific item counters.");
    public BooleanSetting armor = new BooleanSetting("Armor", "Renders the armor you're currently wearing and its status.", new CategorySetting.Visibility(itemsCategory), true);
    public ModeSetting armorDurability = new ModeSetting("ArmorDurability", "Durability", "The way that the durability will be rendered in.", new BooleanSetting.Visibility(armor, true), "Both", new String[]{"None", "Bar", "Percentage", "Both"});
    public BooleanSetting totemCounter = new BooleanSetting("TotemCounter", "Renders the amount of totems that you have in your inventory.", new CategorySetting.Visibility(itemsCategory), true);
    public BooleanSetting crystalCounter = new BooleanSetting("CrystalCounter", "Renders the amount of crystals that you have in your inventory.", new CategorySetting.Visibility(itemsCategory), true);
    public BooleanSetting xpCounter = new BooleanSetting("XPCounter", "Renders the amount of totems that you have in your inventory.", new CategorySetting.Visibility(itemsCategory), true);
    public BooleanSetting counterChatOffset = new BooleanSetting("CounterChatOffset", "ChatOffset", "Offsets the crystal and XP counter's positions whenever the chat is open.", new CategorySetting.Visibility(itemsCategory), false);

    public ItemsHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null) return;

        MatrixStack matrices = event.getMatrices();
        float chatOffset = hud.getChatOffset();

        if (armor.getValue()) {
            int offset = 0;
            for (ItemStack stack : mc.player.getArmorItems()) {
                if (stack.isEmpty()) continue;

                int wateroffset = (mc.player.isSubmergedInWater() || mc.player.getAir() < mc.player.getMaxAir()) ? 10 : 0;

                int x = mc.getWindow().getScaledWidth() / 2 + 69 - (18 * offset);
                int y = mc.getWindow().getScaledHeight() - 55 - wateroffset;

                event.getContext().drawItem(stack, x, y);
                event.getContext().drawStackOverlay(mc.textRenderer, stack, x, y);

                int damage = stack.getDamage();
                int maxDamage = stack.getMaxDamage();

                if (armorDurability.getValue().equalsIgnoreCase("Percentage") || armorDurability.getValue().equalsIgnoreCase("Both") && maxDamage > 0) {
                    matrices.push();
                    matrices.scale(0.625f, 0.625f, 0.625f);
                    hud.drawText(event.getContext(), (((maxDamage - damage) * 100) / maxDamage) + "%", (int) (((mc.getWindow().getScaledWidth() >> 1) + 70 - (18 * offset)) * 1.6F), (int) ((mc.getWindow().getScaledHeight() - 58 - wateroffset) * 1.6F - 5), false, new Color(1.0f - ((maxDamage - damage) / (float) maxDamage), (maxDamage - damage) / (float) maxDamage, 0));
                    matrices.pop();
                }

                offset++;
            }
        }

        if (totemCounter.getValue()) {
            int totems = mc.player.getInventory().count(Items.TOTEM_OF_UNDYING);
            if (totems > 0) {
                ItemStack stack = new ItemStack(Items.TOTEM_OF_UNDYING);
                int x = (mc.getWindow().getScaledWidth() / 2) - 9;
                int y = mc.getWindow().getScaledHeight() - 55 - ((mc.player.isSubmergedInWater() && mc.interactionManager.getCurrentGameMode() != GameMode.CREATIVE) ? 10 : 0);

                event.getContext().drawItem(stack, x, y);
                event.getContext().drawStackOverlay(mc.textRenderer, stack, x, y, String.valueOf(totems));
            }
        }

        boolean renderedXpCounter = false;
        if (xpCounter.getValue()) {
            int experienceBottles = mc.player.getInventory().count(Items.EXPERIENCE_BOTTLE);
            if (experienceBottles > 0) {
                ItemStack stack = new ItemStack(Items.EXPERIENCE_BOTTLE);
                float x = (mc.getWindow().getScaledWidth() / 2) + 106;
                float y = mc.getWindow().getScaledHeight() - 20 - (counterChatOffset.getValue() ? chatOffset : 0);

                matrices.push();
                matrices.translate(x, y, 0);
                event.getContext().drawItem(stack, 0, 0);
                event.getContext().drawStackOverlay(mc.textRenderer, stack, 0, 0, String.valueOf(experienceBottles));
                matrices.pop();

                renderedXpCounter = true;
            }
        }

        if (crystalCounter.getValue()) {
            int crystals = mc.player.getInventory().count(Items.END_CRYSTAL);
            if (crystals > 0) {
                ItemStack stack = new ItemStack(Items.END_CRYSTAL);
                float x = (mc.getWindow().getScaledWidth() / 2) + 106;
                float y = mc.getWindow().getScaledHeight() - (renderedXpCounter ? 40 : 20) - (counterChatOffset.getValue() ? chatOffset : 0);

                matrices.push();
                matrices.translate(x, y, 0);
                event.getContext().drawItem(stack, 0, 0);
                event.getContext().drawStackOverlay(mc.textRenderer, stack, 0, 0, String.valueOf(crystals));
                matrices.pop();
            }
        }
    }
}
