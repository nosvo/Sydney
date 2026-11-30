package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.settings.impl.*;
import net.minecraft.util.Formatting;

import java.util.Set;

public class WelcomerHudModule extends HudElement {
    public CategorySetting welcomer = new CategorySetting("Welcomer", "Renders a welcome message addressed to you.", true);
    public StringSetting welcomerText = new StringSetting("WelcomerText", "Text", "The message that will be rendered.", new CategorySetting.Visibility(welcomer), "Hello, [username]! :^)");
    public BooleanSetting welcomerSync = new BooleanSetting("WelcomerSync", "ColorSync", "Uses the client's color for the username.", new CategorySetting.Visibility(welcomer), false);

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
