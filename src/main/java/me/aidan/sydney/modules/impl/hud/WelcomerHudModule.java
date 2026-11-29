package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.settings.impl.*;
import net.minecraft.util.Formatting;

import java.util.Set;

public class WelcomerHudModule extends HudElement {
    public CategorySetting welcomerCategory = new CategorySetting("Welcomer", "The settings for the client's welcomer.");
    public BooleanSetting welcomer = new BooleanSetting("Welcomer", "Enabled", "Renders a nice welcome message directed to you.", new CategorySetting.Visibility(welcomerCategory), true);
    public StringSetting welcomerText = new StringSetting("WelcomerText", "Text", "The message that will be rendered.", new CategorySetting.Visibility(welcomerCategory), "Hello, [username]! :^)");
    public BooleanSetting welcomerSync = new BooleanSetting("WelcomerSync", "ColorSync", "Uses the client's color for the username.", new CategorySetting.Visibility(welcomerCategory), false);

    public WelcomerHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null) return;

        float height = Sydney.FONT_MANAGER.getHeight();

        if (animator.visible("welcomer", "text", welcomer.getValue())) {
            String text = welcomerText.getValue().replace("[username]", (welcomerSync.getValue() ? "" : hud.getColor().inversion.getValue() ? Formatting.GRAY : Formatting.WHITE) + mc.player.getName().getString() + Formatting.RESET);

            float p = animator.presence("welcomer", "text", welcomer.getValue());
            float width = animator.smooth("welcomer", "text", "w", Sydney.FONT_MANAGER.getWidth(text));
            float y = -height + ((6 + height) * p);

            hud.drawText(event.getContext(), text, mc.getWindow().getScaledWidth() / 2.0f - width / 2.0f, y);
        } else {
            animator.prune("welcomer", Set.of());
        }
    }
}
