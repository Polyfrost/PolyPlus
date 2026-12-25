package org.polyfrost.polyplus.mixin.client.access;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface LegacyMinecraftConnectionAccessor {
    @AllowInjector.VanillaAccessor(reason = "Widening the field would shadow getConnection() for Kotlin callers")
    @Accessor("connection")
    Connection polyplus$getConnection();
}
*///?}
