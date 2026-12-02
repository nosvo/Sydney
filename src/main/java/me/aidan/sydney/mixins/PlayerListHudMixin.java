package me.aidan.sydney.mixins;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.miscellaneous.ExtraTabModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;
import java.util.List;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Shadow @Final private MinecraftClient client;

    @Shadow @Final private static Comparator<PlayerListEntry> ENTRY_ORDERING;

    @Shadow protected abstract Text applyGameModeFormatting(PlayerListEntry entry, MutableText name);

    @Inject(method = "collectPlayerEntries", at = @At("HEAD"), cancellable = true)
    private void collectPlayerEntries(CallbackInfoReturnable<List<PlayerListEntry>> info) {
        if (Sydney.MODULE_MANAGER.getModule(ExtraTabModule.class).isToggled()) {
            info.setReturnValue(client.player.networkHandler.getListedPlayerListEntries().stream().sorted(ENTRY_ORDERING).limit(Sydney.MODULE_MANAGER.getModule(ExtraTabModule.class).limit.getValue().longValue()).toList());
        }
    }

    @Inject(method = "getPlayerName", at = @At(value = "HEAD"), cancellable = true)
    private void getPlayerName(PlayerListEntry entry, CallbackInfoReturnable<Text> info) {
        ExtraTabModule module = Sydney.MODULE_MANAGER.getModule(ExtraTabModule.class);
        if (!module.isToggled() || !module.friends.getValue()) return;

        String playerName = entry.getProfile().getName();
        if (!Sydney.FRIEND_MANAGER.contains(playerName)) return;

        Text original = entry.getDisplayName() != null ? entry.getDisplayName() : Team.decorateName(entry.getScoreboardTeam(), Text.literal(playerName));

        MutableText text = Text.empty();
        colorName(text, original, playerName);

        info.setReturnValue(applyGameModeFormatting(entry, text));
    }

    private void colorName(MutableText result, Text source, String playerName) {
        TextColor friendColor = TextColor.fromRgb(Sydney.FRIEND_MANAGER.getDefaultFriendColor().getRGB());
        Style style = source.getStyle();

        MutableText node = source.copyContentOnly();
        result.append(node.setStyle(node.getString().contains(playerName) ? style.withColor(friendColor) : style));

        for (Text sibling : source.getSiblings()) {
            colorName(result, sibling, playerName);
        }
    }
}
