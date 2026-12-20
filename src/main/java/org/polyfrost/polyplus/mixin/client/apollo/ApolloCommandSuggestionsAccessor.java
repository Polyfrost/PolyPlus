package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** The command help and error lines shown above the chat input when there is no suggestion list. */
@Mixin(CommandSuggestions.class)
public interface ApolloCommandSuggestionsAccessor {
    @Accessor("commandUsage")
    List<FormattedCharSequence> polyplus$commandUsage();
}
//?}
