package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.minecraft.EntityUtils;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.awt.*;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PlayerRadarHudModule extends HudElement {
    public CategorySetting playerRadarCategory = new CategorySetting("Player Radar", "The settings for the client's list of players in render distance.");
    public BooleanSetting playerRadar = new BooleanSetting("PlayerRadar", "Enabled", "Renders the name of every player in render distance.", new CategorySetting.Visibility(playerRadarCategory), true);
    public NumberSetting playerRadarLimit = new NumberSetting("PlayerRadarLimit", "Limit", "The maximum amount of players that will be listed. Setting it to 0 means removing the limiter.", new CategorySetting.Visibility(playerRadarCategory), 8, 0, 100);
    public ModeSetting playerRadarSorting = new ModeSetting("PlayerRadarSorting", "Sorting", "The sorting for the players on the radar.", new CategorySetting.Visibility(playerRadarCategory), "Distance", new String[]{"None", "Distance", "Alphabetical"});
    public BooleanSetting playerRadarAntiBot = new BooleanSetting("PlayerRadarAntiBot", "AntiBot", "Prevents bots from being listed on the radar.", new CategorySetting.Visibility(playerRadarCategory), true);
    public BooleanSetting playerIcons = new BooleanSetting("PlayerIcons", "Icons", "Renders the player's head icon next to their name.", new CategorySetting.Visibility(playerRadarCategory), true);
    public BooleanSetting playerRadarDistance = new BooleanSetting("PlayerRadarDistance", "Distance", "Renders the distance between you and the player.", new CategorySetting.Visibility(playerRadarCategory), true);
    public BooleanSetting playerRadarEntityID = new BooleanSetting("PlayerRadarEntityID", "EntityID", "Renders the player's entity ID.", new CategorySetting.Visibility(playerRadarCategory), false);
    public BooleanSetting playerRadarGameMode = new BooleanSetting("PlayerRadarGameMode", "GameMode", "Renders the player's current gamemode.", new CategorySetting.Visibility(playerRadarCategory), true);
    public BooleanSetting playerRadarPing = new BooleanSetting("PlayerRadarPing", "Ping", "Renders the player's current latency.", new CategorySetting.Visibility(playerRadarCategory), true);
    public BooleanSetting playerRadarHealth = new BooleanSetting("PlayerRadarHealth", "Health", "Renders the player's current health.", new CategorySetting.Visibility(playerRadarCategory), true);
    public BooleanSetting playerRadarTotems = new BooleanSetting("PlayerRadarTotems", "Totems", "Renders the amount of totems that the player has popped.", new CategorySetting.Visibility(playerRadarCategory), true);

    private List<PlayerEntry> playerEntries = new ArrayList<>();

    public PlayerRadarHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) return;

        List<PlayerEntry> radarEntries = new ArrayList<>();

        if (playerRadar.getValue()) {
            Comparator<AbstractClientPlayerEntity> distanceComparator = Comparator.comparingDouble(p -> mc.player.distanceTo(p));
            Comparator<AbstractClientPlayerEntity> alphabeticalComparator = Comparator.comparing(p -> p.getName().getString());

            List<AbstractClientPlayerEntity> players = mc.world.getPlayers().stream()
                    .filter(p -> p != mc.player)
                    .filter(p -> !playerRadarAntiBot.getValue() || !EntityUtils.isBot(p))
                    .sorted(playerRadarSorting.getValue().equalsIgnoreCase("Distance") ? distanceComparator : alphabeticalComparator)
                    .limit(playerRadarLimit.getValue().longValue())
                    .toList();

            for (PlayerEntity player : players) {
                Identifier headTexture = null;

                if (playerIcons.getValue() && mc.getNetworkHandler() != null) {
                    PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getName().getString());
                    if (entry != null) {
                        headTexture = entry.getSkinTextures().texture();
                    }
                }

                String text = player.getName().getString();

                if (playerRadarDistance.getValue()) text += Formatting.WHITE + " " + new DecimalFormat("0.0").format(mc.player.distanceTo(player));
                if (playerRadarEntityID.getValue()) text += Formatting.WHITE + " " + player.getId();
                if (playerRadarGameMode.getValue()) text += Formatting.WHITE + " [" + EntityUtils.getGameModeName(EntityUtils.getGameMode(player)) + "]";
                if (playerRadarPing.getValue()) text += Formatting.WHITE + " " + EntityUtils.getLatency(player) + "ms";
                if (playerRadarHealth.getValue()) text += ColorUtils.getHealthColor(player.getHealth() + player.getAbsorptionAmount()) + " " + new DecimalFormat("0.0").format(player.getHealth() + player.getAbsorptionAmount()) + Formatting.RESET;

                int pops = Sydney.WORLD_MANAGER.getPoppedTotems().getOrDefault(player.getUuid(), 0);
                if (playerRadarTotems.getValue() && pops > 0) text += ColorUtils.getTotemColor(pops) + " -" + pops + Formatting.RESET;

                radarEntries.add(new PlayerEntry(player, player.getUuid().toString(), text, headTexture, true));
            }
        }

        playerEntries = withGhosts(playerEntries, radarEntries, PlayerEntry::id, PlayerEntry::ghost, key -> animator.peek("radar", key, "p") > 0.01f);
        animator.prune("radar", idsOf(playerEntries, PlayerEntry::id));
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null) return;

        float height = Sydney.FONT_MANAGER.getHeight();
        MatrixStack matrices = event.getMatrices();

        int index = 0;
        for (PlayerEntry entry : playerEntries) {
            float row;
            if (entry.present()) {
                row = animator.smooth("radar", entry.id(), "row", index);
                index++;
            } else {
                row = animator.peek("radar", entry.id(), "row");
            }

            float p = animator.presence("radar", entry.id(), entry.present());

            boolean head = entry.headTexture() != null;
            float textX = 2 + (head ? height + 2 : 0);
            float slide = -(1.0f - p) * (textX + Sydney.FONT_MANAGER.getWidth(entry.text()));

            float rowHeight = (height + 1) * row;
            float headY = 1 + (height * 2) + rowHeight;
            float textY = 2 + (height * 2) + rowHeight;

            if (head) {
                matrices.push();
                matrices.translate(slide, headY, 0);
                PlayerSkinDrawer.draw(event.getContext(), entry.headTexture(), 2, 0, Sydney.FONT_MANAGER.getHeight(), true, false, Color.WHITE.getRGB());
                matrices.pop();
            }

            drawSmoothText(event.getContext(), "radar", entry.id(), entry.text(), textX + slide, textY, Sydney.FRIEND_MANAGER.contains(entry.player().getName().getString()) ? Sydney.FRIEND_MANAGER.getDefaultFriendColor() : null);
        }
    }

    public record PlayerEntry(PlayerEntity player, String id, String text, Identifier headTexture, boolean present) {
        public PlayerEntry ghost() {
            return new PlayerEntry(player, id, text, headTexture, false);
        }
    }
}
