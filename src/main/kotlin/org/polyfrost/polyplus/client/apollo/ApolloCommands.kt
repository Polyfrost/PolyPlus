package org.polyfrost.polyplus.client.apollo

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import org.polyfrost.polyplus.client.PolyPlusCommands
import org.polyfrost.polyplus.server.apollo.StaffMod
import java.util.Locale

/** `/polyplus staffmod <xray|bhop|nametags>`: toggles a staff mod the server granted through Apollo. */
object ApolloCommands {
    private typealias Source = FabricClientCommandSource
    private typealias commands = PolyPlusCommands.commands

    fun build(): LiteralArgumentBuilder<Source> {
        var root = commands.literal("staffmod")
        for (mod in StaffMod.Mod.entries) {
            root = root.then(commands.literal(mod.name.lowercase(Locale.ROOT)).executes { ctx -> toggle(ctx.source, mod) })
        }
        return root
    }

    private fun toggle(source: Source, mod: StaffMod.Mod): Int {
        val name = mod.name.lowercase(Locale.ROOT)
        val state = ApolloStaffMods.toggle(mod)
        val message = when (state) {
            null -> Component.translatable("polyplus.command.apollo.staffModNotGranted", name).withStyle(ChatFormatting.RED)
            true -> Component.translatable("polyplus.command.apollo.staffModOn", name).withStyle(ChatFormatting.GREEN)
            false -> Component.translatable("polyplus.command.apollo.staffModOff", name).withStyle(ChatFormatting.YELLOW)
        }
        source.sendFeedback(message)
        return Command.SINGLE_SUCCESS
    }
}
