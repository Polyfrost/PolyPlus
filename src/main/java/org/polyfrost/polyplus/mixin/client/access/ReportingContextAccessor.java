package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.chat.report.AbuseReportSender;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ReportingContext.class)
public interface ReportingContextAccessor {
    @Accessor("environment")
    ReportEnvironment polyplus$getEnvironment();

    @Mutable
    @Accessor("sender")
    void polyplus$setSender(AbuseReportSender sender);
}
//?}
