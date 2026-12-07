package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CreateFlatWorldScreen.class)
public interface WorldFlatScreenAccessor {
    @Accessor("parent")
    CreateWorldScreen polyplusParent();

    @Accessor("applySettings")
    Consumer<FlatLevelGeneratorSettings> polyplusApplySettings();
}
//?}
