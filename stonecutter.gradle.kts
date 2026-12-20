plugins {
    id("dev.kikugie.stonecutter")
    id("org.polyfrost.mod.root")
}

stonecutter active "26.4-fabric"

polyfrost {
    replacements {
        legacyNames()
        classTweakerNamed()
    }
    format { ratchetFrom = "origin/main" }
}

stonecutter handlers {
    inherit("json5", "json")
}

val legacyImports = mapOf(
    "com.mojang.blaze3d.platform.NativeImage" to "org.polyfrost.oneconfig.internal.legacy.NativeImage",
    "net.minecraft.client.multiplayer.ServerData" to "org.polyfrost.polyplus.client.lobby.LobbyServerData as ServerData",
    "net.minecraft.client.multiplayer.ServerList" to "org.polyfrost.polyplus.client.lobby.LobbyServerList as ServerList",
    "net.minecraft.client.multiplayer.ServerStatusPinger" to "org.polyfrost.polyplus.client.lobby.LobbyServerPinger as ServerStatusPinger",
    "net.minecraft.client.multiplayer.resolver.ServerAddress" to "org.polyfrost.polyplus.client.lobby.LobbyServerAddress as ServerAddress",
    "net.minecraft.network.chat.CommonComponents" to "org.polyfrost.polyplus.client.lobby.LobbyCommonComponents as CommonComponents",
    "net.minecraft.util.StringDecomposer" to "org.polyfrost.oneconfig.internal.legacy.chat.StringDecomposer",
    "net.minecraft.world.level.storage.LevelSummary" to "org.polyfrost.polyplus.client.lobby.LobbyLevelSummary as LevelSummary",
    "net.minecraft.client.server.LanServerDetection" to "org.polyfrost.polyplus.client.lobby.LobbyLan as LanServerDetection",
    "net.minecraft.world.level.block.Blocks" to "org.polyfrost.polyplus.client.lobby.LobbyBlocks as Blocks",
    "net.minecraft.tags.BlockTags" to "org.polyfrost.polyplus.client.lobby.LobbyBlockTags as BlockTags",
    "net.minecraft.world.phys.HitResult" to "org.polyfrost.polyplus.client.lobby.LobbyHit as HitResult",
    "net.minecraft.world.phys.BlockHitResult" to "org.polyfrost.polyplus.client.lobby.LobbyHit as BlockHitResult",
    "net.minecraft.world.entity.Pose" to "org.polyfrost.polyplus.client.lobby.LobbyPose as Pose",
    "net.minecraft.core.SectionPos" to "org.polyfrost.polyplus.client.lobby.LobbySectionPos as SectionPos",
    "net.minecraft.world.level.levelgen.Heightmap" to "org.polyfrost.polyplus.client.lobby.LobbyHeightmap as Heightmap",
    "net.minecraft.Util" to "org.polyfrost.polyplus.client.lobby.LobbyUtil as Util",
    "net.minecraft.util.Util" to "org.polyfrost.polyplus.client.lobby.LobbyUtil as Util",
    "net.minecraft.util.Mth" to "org.polyfrost.polyplus.client.lobby.LobbyMth as Mth",
)

stonecutter parameters {
    swaps["dynamic_texture"] = when {
        // 26.4 removed DynamicTexture, so a stand-in keeps the call sites as they were
        eval(current.version, ">= 26.4") ->
            "import org.polyfrost.polyplus.client.utils.DynamicTexture; import org.polyfrost.polyplus.client.utils.register"
        else -> "import net.minecraft.client.renderer.texture.DynamicTexture"
    }
    replacements {
        string(eval(current.version, ">= 1.21.11"), "identifier") {
            replace("ResourceLocation", "Identifier")
        }
        regex(eval(current.version, "< 1.21.11")) {
            replace(
                "import net.minecraft.resources.Identifier(?!;)",
                "import net.minecraft.resources.ResourceLocation as Identifier",
                "import net.minecraft.resources.ResourceLocation as Identifier",
                "import net.minecraft.resources.Identifier",
            )
        }
        regex(eval(current.version, "= 1.8.9")) {
            legacyImports.forEach { (modern, legacy) ->
                val from = modern.replace(".", "\\.")
                val back = legacy.replace(".", "\\.")
                // only plain Kotlin imports, so aliased imports of the vanilla class stay untouched
                replace("import $from(?=[ \\t]*(?:\\r?\\n|\\*/))", "import $legacy", "import $back(?=[ \\t]*(?:\\r?\\n|\\*/))", "import $modern")
            }
            replace("\\bIdentifier\\.fromNamespaceAndPath\\(", "Identifier(", "\\bIdentifier\\(", "Identifier.fromNamespaceAndPath(")
            // OneConfig's chat stand-ins replace only plain Kotlin imports, so 1.8.9 code can still reach the vanilla classes
            val legacyChat = "org\\.polyfrost\\.oneconfig\\.internal\\.legacy\\.chat\\."
            val importEnd = "(?=[ \\t]*(?:\\r?\\n|\\*/))"
            replace(
                "import net\\.minecraft\\.network\\.chat\\.contents\\.(TranslatableContents|PlainTextContents)$importEnd",
                "import org.polyfrost.oneconfig.internal.legacy.chat.$1",
                "import ${legacyChat}(TranslatableContents|PlainTextContents)$importEnd",
                "import net.minecraft.network.chat.contents.$1",
            )
            replace(
                "import net\\.minecraft\\.network\\.chat\\.(?!contents\\.|CommonComponents\\b)(\\w+)$importEnd",
                "import org.polyfrost.oneconfig.internal.legacy.chat.$1",
                "import ${legacyChat}(?!TranslatableContents|PlainTextContents|FormattedCharSequence|ChatFormatting)(\\w+)$importEnd",
                "import net.minecraft.network.chat.$1",
            )
            replace("import net\\.minecraft\\.util\\.FormattedCharSequence$importEnd", "import org.polyfrost.oneconfig.internal.legacy.chat.FormattedCharSequence", "import ${legacyChat}FormattedCharSequence$importEnd", "import net.minecraft.util.FormattedCharSequence")
            replace("import net\\.minecraft\\.ChatFormatting$importEnd", "import org.polyfrost.oneconfig.internal.legacy.chat.ChatFormatting", "import ${legacyChat}ChatFormatting$importEnd", "import net.minecraft.ChatFormatting")
        }
        string(eval(current.version, ">= 26.4")) {
            replace("net.minecraft.client.renderer.RenderPipelines", "net.minecraft.client.renderer.pipeline.RenderPipelines")
            replace("RenderSetup.builder(", "RenderSetup.nonOitBuilder(")
        }
        // 26.4 screens read the mouse and partial tick from the extractor instead of taking them as arguments
        regex(eval(current.version, ">= 26.4")) {
            replace(
                "fun (extractRenderState|extractBackground)\\(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float\\)",
                "fun $1(ctx: GuiGraphicsExtractor)",
                "fun (extractRenderState|extractBackground)\\(ctx: GuiGraphicsExtractor\\)",
                "fun $1(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float)",
            )
            replace(
                "super\\.(extractRenderState|extractBackground)\\(ctx, mouseX, mouseY, tickDelta\\)",
                "super.$1(ctx)",
                "super\\.(extractRenderState|extractBackground)\\(ctx\\)",
                "super.$1(ctx, mouseX, mouseY, tickDelta)",
            )
        }
        string(eval(current.version, "= 1.8.9")) {
            replace("net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback", "org.polyfrost.oneconfig.internal.legacy.command.ClientCommandRegistrationCallback")
            replace("net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource", "org.polyfrost.oneconfig.internal.legacy.command.FabricClientCommandSource")
            replace("net.minecraft.client.User", "org.polyfrost.oneconfig.internal.legacy.User")
            replace("net.minecraft.client.resources.sounds.SimpleSoundInstance", "org.polyfrost.oneconfig.internal.legacy.SimpleSoundInstance")
            replace("net.minecraft.sounds.SoundEvents", "org.polyfrost.oneconfig.internal.legacy.SoundEvents")
        }
    }
}

