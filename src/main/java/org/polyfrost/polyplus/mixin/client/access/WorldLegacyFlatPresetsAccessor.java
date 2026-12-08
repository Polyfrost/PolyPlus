package org.polyfrost.polyplus.mixin.client.access;

//? if = 1.8.9 {
/*import java.util.List;
import net.minecraft.client.gui.screen.menu.world.FlatWorldPresetsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FlatWorldPresetsScreen.class)
public interface WorldLegacyFlatPresetsAccessor {
    @Accessor("PRESETS")
    static List<Object> polyplusPresets() {
        throw new AssertionError();
    }
}
*///?}
