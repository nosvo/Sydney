package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import net.minecraft.util.Formatting;
import org.apache.commons.lang3.StringUtils;

import java.awt.*;
import java.util.HashSet;
import java.util.Set;

public class PositionHudModule extends HudElement {
    public CategorySetting positionCategory = new CategorySetting("Position", "The settings for information about your current position and velocity.");
    public BooleanSetting coordinates = new BooleanSetting("Coordinates", "Renders your current coordinates.", new CategorySetting.Visibility(positionCategory), true);
    public BooleanSetting netherCoordinates = new BooleanSetting("NetherCoordinates", "Renders your current coordinates in the alternate dimension.", new BooleanSetting.Visibility(coordinates, true), true);
    public BooleanSetting direction = new BooleanSetting("Direction", "Renders the current direction that you are facing.", new CategorySetting.Visibility(positionCategory), true);
    public BooleanSetting positionSync = new BooleanSetting("PositionSync", "ColorSync", "Uses the client's color for the position elements.", new CategorySetting.Visibility(positionCategory), true);
    public BooleanSetting positionChatOffset = new BooleanSetting("PositionChatOffset", "ChatOffset", "Offsets the text when the chat is open.", new CategorySetting.Visibility(positionCategory), true);

    public PositionHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null || mc.world == null) return;

        float chatOffset = positionChatOffset.getValue() ? hud.getChatOffset() : 0;
        float height = Sydney.FONT_MANAGER.getHeight();

        Set<String> alive = new HashSet<>();

        if (animator.visible("position", "coordinates", coordinates.getValue())) {
            String text = getSecondary() + String.valueOf(mc.player.getBlockX()) + (netherCoordinates.getValue() ? Formatting.GRAY + " [" + getSecondary() + WorldUtils.getNetherPosition(mc.player.getBlockX()) + Formatting.GRAY + "]" : "") + (hud.getColor().inversion.getValue() || positionSync.getValue() ? Formatting.RESET : Formatting.GRAY) + ", " + getSecondary() + mc.player.getBlockY() + (hud.getColor().inversion.getValue() || positionSync.getValue() ? Formatting.RESET : Formatting.GRAY) + ", " + getSecondary() + mc.player.getBlockZ() + (netherCoordinates.getValue() ? Formatting.GRAY + " [" + getSecondary() + WorldUtils.getNetherPosition(mc.player.getBlockZ()) + Formatting.GRAY + "]" : "");

            float p = animator.presence("position", "coordinates", coordinates.getValue());
            float slide = -(1.0f - p) * (2 + Sydney.FONT_MANAGER.getWidth(text));

            alive.add("coordinates");
            drawSmoothText(event.getContext(), "position", "coordinates", text, 2 + slide, mc.getWindow().getScaledHeight() - chatOffset - height - 2, null);
        }

        if (animator.visible("position", "direction", direction.getValue())) {
            String text = getPrimary() + StringUtils.capitalize(mc.player.getMovementDirection().getName()) + (hud.getColor().inversion.getValue() ? getSecondary() : Formatting.GRAY) + " [" + (hud.getColor().inversion.getValue() ? getSecondary() : Formatting.WHITE) + WorldUtils.getMovementDirection(mc.player.getMovementDirection()) + (hud.getColor().inversion.getValue() ? getSecondary() : Formatting.GRAY) + "]";

            float p = animator.presence("position", "direction", direction.getValue());
            float row = animator.smooth("position", "direction", "row", coordinates.getValue() ? 1 : 0);
            float slide = -(1.0f - p) * (2 + Sydney.FONT_MANAGER.getWidth(text));

            alive.add("direction");
            drawSmoothText(event.getContext(), "position", "direction", text, 2 + slide, mc.getWindow().getScaledHeight() - chatOffset - height - (height * row) - 2, positionSync.getValue() ? null : Color.WHITE);
        }

        animator.prune("position", alive);
    }

    private Formatting getPrimary() {
        return hud.getColor().getPrimary();
    }

    private Formatting getSecondary() {
        return hud.getColor().getSecondary();
    }
}
