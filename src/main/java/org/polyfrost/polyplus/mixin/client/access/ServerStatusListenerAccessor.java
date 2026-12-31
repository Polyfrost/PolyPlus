package org.polyfrost.polyplus.mixin.client.access;

//? if >= 26.4 {
import net.minecraft.client.multiplayer.ServerData;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// the anonymous status listener created by ServerStatusPinger#pingServer
@Mixin(targets = "net.minecraft.client.multiplayer.ServerStatusPinger$1")
public interface ServerStatusListenerAccessor {
    @AllowInjector.VanillaAccessor(reason = "The target is an anonymous class, which code can't name")
    @Accessor("val$data")
    ServerData polyplus$getData();
}
//?}
