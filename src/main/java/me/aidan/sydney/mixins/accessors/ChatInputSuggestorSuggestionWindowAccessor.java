package me.aidan.sydney.mixins.accessors;

import com.mojang.brigadier.suggestion.Suggestion;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(ChatInputSuggestor.SuggestionWindow.class)
public interface ChatInputSuggestorSuggestionWindowAccessor {
    @Accessor("selection")
    int getSelection();

    @Accessor("typedText")
    String getTypedText();

    @Accessor("suggestions")
    List<Suggestion> getSuggestions();
}
