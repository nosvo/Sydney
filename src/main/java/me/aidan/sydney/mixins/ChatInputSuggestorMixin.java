package me.aidan.sydney.mixins;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.commands.suggestions.CommandPreview;
import me.aidan.sydney.commands.suggestions.CommandSuggestionManager;
import me.aidan.sydney.mixins.accessors.ChatInputSuggestorSuggestionWindowAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.command.CommandSource;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(ChatInputSuggestor.class)
public abstract class ChatInputSuggestorMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private TextFieldWidget textField;
    @Shadow @Final private Screen owner;
    @Shadow @Final private List<OrderedText> messages;
    @Shadow private ParseResults<CommandSource> parse;
    @Shadow private CompletableFuture<Suggestions> pendingSuggestions;
    @Shadow private ChatInputSuggestor.SuggestionWindow window;
    @Shadow private boolean completingSuggestions;
    @Shadow private int x;
    @Shadow private int width;

    @Shadow
    public abstract void show(boolean narrate);

    @Inject(method = "refresh", at = @At("HEAD"), cancellable = true)
    private void refreshClientCommands(CallbackInfo info) {
        String prefix = prefix();
        if (prefix == null) return;

        String input = this.textField.getText();
        if (!input.startsWith(prefix)) return;

        info.cancel();

        if (!this.completingSuggestions) {
            this.textField.setSuggestion(null);
            this.window = null;
        }

        this.messages.clear();
        this.x = 0;
        this.width = this.owner.width;

        int cursor = this.textField.getCursor();
        if (cursor < prefix.length()) {
            this.parse = null;
            return;
        }

        this.pendingSuggestions = CommandSuggestionManager.suggest(input, cursor, prefix.length());
        this.pendingSuggestions.thenRun(() -> {
            if (!this.pendingSuggestions.isDone()) return;
            if (!this.client.options.getAutoSuggestions().getValue()) return;

            this.show(false);
        });
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void renderClientCommandPreview(DrawContext context, int mouseX, int mouseY, CallbackInfo info) {
        String prefix = prefix();
        if (prefix == null) return;

        String input = this.textField.getText();
        if (!input.startsWith(prefix)) return;
        if (this.pendingSuggestions == null || !this.pendingSuggestions.isDone()) return;

        ChatInputSuggestor.SuggestionWindow window = this.window;
        ChatInputSuggestorSuggestionWindowAccessor accessor = (ChatInputSuggestorSuggestionWindowAccessor) window;

        List<Suggestion> suggestions = window == null ? List.of() : accessor.getSuggestions();
        int selection = window == null ? -1 : accessor.getSelection();
        String typedText = window == null ? input : accessor.getTypedText();

        this.textField.setSuggestion(CommandPreview.build(input, this.textField.getCursor(), suggestions, selection, typedText, this.parse, window != null));
    }

    private static String prefix() {
        if (Sydney.COMMAND_MANAGER == null) return null;

        String prefix = Sydney.COMMAND_MANAGER.getPrefix();
        return prefix == null || prefix.isEmpty() ? null : prefix;
    }
}
