package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.ByteString
import com.google.protobuf.Value
import com.google.protobuf.Duration
import com.google.protobuf.Message
import com.lunarclient.apollo.border.v1.DisplayBorderMessage
import com.lunarclient.apollo.border.v1.RemoveBorderMessage
import com.lunarclient.apollo.border.v1.ResetBordersMessage
import com.lunarclient.apollo.button.v1.Button
import com.lunarclient.apollo.button.v1.ButtonContent
import com.lunarclient.apollo.button.v1.ButtonContentPart
import com.lunarclient.apollo.button.v1.ButtonShape
import com.lunarclient.apollo.button.v1.ButtonSize
import com.lunarclient.apollo.button.v1.ButtonTooltip
import com.lunarclient.apollo.button.v1.ButtonUpdate
import com.lunarclient.apollo.chat.v1.ChatButton
import com.lunarclient.apollo.chat.v1.DisplayChatButtonsMessage
import com.lunarclient.apollo.chat.v1.DisplayLiveChatMessageMessage
import com.lunarclient.apollo.chat.v1.RemoveChatButtonMessage
import com.lunarclient.apollo.chat.v1.RemoveLiveChatMessageMessage
import com.lunarclient.apollo.chat.v1.ResetChatButtonsMessage
import com.lunarclient.apollo.chat.v1.UpdateChatButtonMessage
import com.lunarclient.apollo.coloredfire.v1.OverrideColoredFireMessage
import com.lunarclient.apollo.coloredfire.v1.ResetColoredFireMessage
import com.lunarclient.apollo.coloredfire.v1.ResetColoredFiresMessage
import com.lunarclient.apollo.common.v1.Color
import com.lunarclient.apollo.common.v1.Component
import com.lunarclient.apollo.common.v1.Cuboid2D
import com.lunarclient.apollo.common.v1.EntityId
import com.lunarclient.apollo.common.v1.Icon
import com.lunarclient.apollo.common.v1.ItemStackIcon
import com.lunarclient.apollo.common.v1.Location
import com.lunarclient.apollo.common.v1.SimpleResourceLocationIcon
import com.lunarclient.apollo.common.v1.Uuid
import com.lunarclient.apollo.configurable.v1.ConfigurableSettings
import com.lunarclient.apollo.cooldown.v1.CooldownStyle
import com.lunarclient.apollo.cooldown.v1.DisplayCooldownMessage
import com.lunarclient.apollo.cooldown.v1.RemoveCooldownMessage
import com.lunarclient.apollo.cooldown.v1.ResetCooldownsMessage
import com.lunarclient.apollo.entity.v1.FlipEntityMessage
import com.lunarclient.apollo.entity.v1.OverrideRainbowSheepMessage
import com.lunarclient.apollo.entity.v1.ResetFlipedEntityMessage
import com.lunarclient.apollo.entity.v1.ResetRainbowSheepMessage
import com.lunarclient.apollo.glow.v1.OverrideGlowEffectMessage
import com.lunarclient.apollo.glow.v1.ResetGlowEffectMessage
import com.lunarclient.apollo.glow.v1.ResetGlowEffectsMessage
import com.lunarclient.apollo.hologram.v1.DisplayHologramMessage
import com.lunarclient.apollo.hologram.v1.RemoveHologramMessage
import com.lunarclient.apollo.hologram.v1.ResetHologramsMessage
import com.lunarclient.apollo.hud.v1.HudPosition
import com.lunarclient.apollo.limb.v1.ArmorPiece
import com.lunarclient.apollo.limb.v1.BodyPart
import com.lunarclient.apollo.limb.v1.HideArmorPiecesMessage
import com.lunarclient.apollo.limb.v1.HideBodyPartMessage
import com.lunarclient.apollo.limb.v1.ResetArmorPiecesMessage
import com.lunarclient.apollo.limb.v1.ResetBodyPartMessage
import com.lunarclient.apollo.nametag.v1.NametagVisibilityOverride
import com.lunarclient.apollo.nametag.v1.OverrideNametagMessage
import com.lunarclient.apollo.nametag.v1.ResetNametagMessage
import com.lunarclient.apollo.nametag.v1.ResetNametagsMessage
import com.lunarclient.apollo.staffmod.v1.DisableStaffModsMessage
import com.lunarclient.apollo.staffmod.v1.EnableStaffModsMessage
import com.lunarclient.apollo.stopwatch.v1.AddStopwatchMessage
import com.lunarclient.apollo.stopwatch.v1.AddTimerMessage
import com.lunarclient.apollo.stopwatch.v1.RemoveStopwatchMessage
import com.lunarclient.apollo.stopwatch.v1.RemoveTimerMessage
import com.lunarclient.apollo.stopwatch.v1.ResetStopwatchMessage
import com.lunarclient.apollo.stopwatch.v1.ResetStopwatchesMessage
import com.lunarclient.apollo.stopwatch.v1.ResetTimerMessage
import com.lunarclient.apollo.stopwatch.v1.ResetTimersMessage
import com.lunarclient.apollo.stopwatch.v1.StartStopwatchMessage
import com.lunarclient.apollo.stopwatch.v1.StartTimerMessage
import com.lunarclient.apollo.stopwatch.v1.StopStopwatchMessage
import com.lunarclient.apollo.stopwatch.v1.StopTimerMessage
import com.lunarclient.apollo.team.v1.ResetTeamMembersMessage
import com.lunarclient.apollo.team.v1.TeamMember
import com.lunarclient.apollo.team.v1.UpdateTeamMembersMessage
import com.lunarclient.apollo.title.v1.DisplayTitleMessage
import com.lunarclient.apollo.title.v1.ResetTitlesMessage
import com.lunarclient.apollo.title.v1.TitleType
import com.lunarclient.apollo.modsetting.v1.InstalledModsRequest
import com.lunarclient.apollo.modsetting.v1.ModStatusRequest
import com.lunarclient.apollo.transfer.v1.PingRequest
import com.lunarclient.apollo.transfer.v1.TransferRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.polyfrost.polyplus.client.apollo.ApolloServerRules
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.apollo.ApolloEntityRef
import org.polyfrost.polyplus.server.apollo.ApolloHudPosition
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.ApolloLocation
import org.polyfrost.polyplus.server.apollo.ApolloMessage
import org.polyfrost.polyplus.server.apollo.ApolloModules
import org.polyfrost.polyplus.server.apollo.ApolloProtocol
import org.polyfrost.polyplus.server.apollo.Border
import org.polyfrost.polyplus.server.apollo.Chat
import org.polyfrost.polyplus.server.apollo.ColoredFire
import org.polyfrost.polyplus.server.apollo.Cooldown
import org.polyfrost.polyplus.server.apollo.Entity
import org.polyfrost.polyplus.server.apollo.Glow
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Limb
import org.polyfrost.polyplus.server.apollo.ModSetting
import org.polyfrost.polyplus.server.apollo.ModuleOptions
import org.polyfrost.polyplus.server.apollo.Nametag
import org.polyfrost.polyplus.server.apollo.ProtoWriter
import org.polyfrost.polyplus.server.apollo.StaffMod
import org.polyfrost.polyplus.server.apollo.Stopwatch
import org.polyfrost.polyplus.server.apollo.Team
import org.polyfrost.polyplus.server.apollo.Title
import org.polyfrost.polyplus.server.apollo.Transfer
import java.util.UUID
import kotlin.random.Random
import kotlinx.serialization.json.JsonPrimitive

@Suppress("DEPRECATION")
class ApolloModulesTest {
    private val messages = listOf<Message>(
        DisplayCooldownMessage.getDefaultInstance(), RemoveCooldownMessage.getDefaultInstance(), ResetCooldownsMessage.getDefaultInstance(),
        DisplayTitleMessage.getDefaultInstance(), ResetTitlesMessage.getDefaultInstance(),
        OverrideGlowEffectMessage.getDefaultInstance(), ResetGlowEffectMessage.getDefaultInstance(), ResetGlowEffectsMessage.getDefaultInstance(),
        DisplayBorderMessage.getDefaultInstance(), RemoveBorderMessage.getDefaultInstance(), ResetBordersMessage.getDefaultInstance(),
        OverrideNametagMessage.getDefaultInstance(), ResetNametagMessage.getDefaultInstance(), ResetNametagsMessage.getDefaultInstance(),
        UpdateTeamMembersMessage.getDefaultInstance(), ResetTeamMembersMessage.getDefaultInstance(),
        DisplayHologramMessage.getDefaultInstance(), RemoveHologramMessage.getDefaultInstance(), ResetHologramsMessage.getDefaultInstance(),
        EnableStaffModsMessage.getDefaultInstance(), DisableStaffModsMessage.getDefaultInstance(),
        PingRequest.getDefaultInstance(), TransferRequest.getDefaultInstance(),
        InstalledModsRequest.getDefaultInstance(), ModStatusRequest.getDefaultInstance(),
        OverrideRainbowSheepMessage.getDefaultInstance(), ResetRainbowSheepMessage.getDefaultInstance(),
        FlipEntityMessage.getDefaultInstance(), ResetFlipedEntityMessage.getDefaultInstance(),
        DisplayLiveChatMessageMessage.getDefaultInstance(), RemoveLiveChatMessageMessage.getDefaultInstance(),
        DisplayChatButtonsMessage.getDefaultInstance(), UpdateChatButtonMessage.getDefaultInstance(),
        RemoveChatButtonMessage.getDefaultInstance(), ResetChatButtonsMessage.getDefaultInstance(),
        OverrideColoredFireMessage.getDefaultInstance(), ResetColoredFireMessage.getDefaultInstance(), ResetColoredFiresMessage.getDefaultInstance(),
        HideArmorPiecesMessage.getDefaultInstance(), ResetArmorPiecesMessage.getDefaultInstance(),
        HideBodyPartMessage.getDefaultInstance(), ResetBodyPartMessage.getDefaultInstance(),
        AddStopwatchMessage.getDefaultInstance(), AddTimerMessage.getDefaultInstance(),
        StartStopwatchMessage.getDefaultInstance(), StopStopwatchMessage.getDefaultInstance(), ResetStopwatchMessage.getDefaultInstance(),
        RemoveStopwatchMessage.getDefaultInstance(), ResetStopwatchesMessage.getDefaultInstance(),
        StartTimerMessage.getDefaultInstance(), StopTimerMessage.getDefaultInstance(), ResetTimerMessage.getDefaultInstance(),
        RemoveTimerMessage.getDefaultInstance(), ResetTimersMessage.getDefaultInstance(),
        ConfigurableSettings.getDefaultInstance(),
    )
    private val support = ApolloTestSupport(emptyList(), *messages.toTypedArray())

    private val player = UUID.fromString("b2c6a8f1-0f4e-4c1c-9d3a-8e2f7a6b5c4d")
    private val proto = Uuid.newBuilder().setHigh64(player.mostSignificantBits).setLow64(player.leastSignificantBits).build()
    private val red = 0xFFFF0000.toInt()
    private fun color(argb: Int) = Color.newBuilder().setColor(argb).build()
    private fun seconds(seconds: Long, millis: Int = 0) = Duration.newBuilder().setSeconds(seconds).setNanos(millis * 1_000_000).build()
    private val hud = HudPosition.newBuilder().setX(0.25f).setY(0.75f).build()

    private fun check(expected: ApolloMessage, message: Message) = support.assertCommands(listOf(ServerCommand.Apollo(expected)), message)

    // cooldown

    @Test
    fun `display cooldown`() {
        val message = DisplayCooldownMessage.newBuilder()
            .setName("enderpearl").setDuration(seconds(15, 500))
            .setIcon(Icon.newBuilder().setItemStack(ItemStackIcon.newBuilder().setItemName("ENDER_PEARL").setCustomModelData(3)))
            .setStyle(CooldownStyle.newBuilder().setCircleStartColor(color(red)).setTextColor(color(-1)))
            .build()
        check(Cooldown.Display("enderpearl", 15_500, ApolloIcon.Item("ENDER_PEARL", 0, 3), Cooldown.Style(red, null, null, -1)), message)

        val resource = DisplayCooldownMessage.newBuilder().setName("r").setDuration(seconds(1))
            .setIcon(Icon.newBuilder().setSimpleResourceLocation(SimpleResourceLocationIcon.newBuilder().setResourceLocation("minecraft:textures/item/apple.png").setSize(12)))
            .build()
        check(Cooldown.Display("r", 1000, ApolloIcon.Resource("minecraft:textures/item/apple.png", 12f, 12f), null), resource)
    }

    @Test
    fun `remove and reset cooldowns`() {
        check(Cooldown.Remove("enderpearl"), RemoveCooldownMessage.newBuilder().setName("enderpearl").build())
        check(Cooldown.Reset, ResetCooldownsMessage.getDefaultInstance())
    }

    // title

    @Test
    fun `display title`() {
        val message = DisplayTitleMessage.newBuilder()
            .setTitleType(TitleType.TITLE_TYPE_SUBTITLE).setAdventureJsonMessage("""{"text":"Hi"}""").setScale(1.5f)
            .setFadeInTime(seconds(1)).setDisplayTime(seconds(3)).setFadeOutTime(seconds(0, 250))
            .setInterpolationScale(2f).setInterpolationRate(0.5f).build()
        check(Title.Display(true, """{"text":"Hi"}""", 1.5f, 1000, 3000, 250, 2f, 0.5f), message)
    }

    @Test
    fun `display title from the older component field`() {
        val component = Component.newBuilder().setContent("Old").setColor(color(red))
            .addDecorators(Component.TextDecorator.TEXT_DECORATOR_BOLD)
            .addChildren(Component.newBuilder().setContent("!")).build()
        val message = DisplayTitleMessage.newBuilder().setTitleType(TitleType.TITLE_TYPE_TITLE).setMessage(component).build()
        check(Title.Display(false, """{"text":"Old","color":"#FF0000","bold":true,"extra":[{"text":"!"}]}""", 0f, 0, 0, 0, 0f, 0f), message)
    }

    @Test
    fun `reset titles`() = check(Title.Reset, ResetTitlesMessage.getDefaultInstance())

    // glow

    @Test
    fun `override glow`() {
        check(Glow.Override(player, red), OverrideGlowEffectMessage.newBuilder().setPlayerUuid(proto).setColor(color(red)).build())
        check(Glow.Override(player, null), OverrideGlowEffectMessage.newBuilder().setPlayerUuid(proto).build())
    }

    @Test
    fun `reset glow`() {
        check(Glow.Reset(player), ResetGlowEffectMessage.newBuilder().setPlayerUuid(proto).build())
        check(Glow.ResetAll, ResetGlowEffectsMessage.getDefaultInstance())
    }

    // border

    @Test
    fun `display border`() {
        val message = DisplayBorderMessage.newBuilder().setId("arena").setWorld("world").setCancelEntry(true).setCancelExit(false)
            .setCanShrinkOrExpand(true).setColor(color(red))
            .setBounds(Cuboid2D.newBuilder().setMinX(-50.0).setMinZ(-50.0).setMaxX(50.0).setMaxZ(50.0)).setDurationTicks(100).build()
        check(Border.Display("arena", "world", true, false, true, red, -50.0, -50.0, 50.0, 50.0, 100), message)
    }

    @Test
    fun `remove and reset borders`() {
        check(Border.Remove("arena"), RemoveBorderMessage.newBuilder().setId("arena").build())
        check(Border.Reset, ResetBordersMessage.getDefaultInstance())
    }

    // nametag

    @Test
    fun `override nametag`() {
        val message = OverrideNametagMessage.newBuilder().setPlayerUuid(proto)
            .addAdventureJsonLines("""{"text":"[Staff]"}""").addAdventureJsonLines("""{"text":"Name"}""")
            .setVisibilityOverride(NametagVisibilityOverride.NAMETAG_VISIBILITY_OVERRIDE_HIDDEN).build()
        check(Nametag.Override(player, listOf("""{"text":"[Staff]"}""", """{"text":"Name"}"""), Nametag.Visibility.HIDDEN), message)
    }

    @Test
    fun `reset nametags`() {
        check(Nametag.Reset(player), ResetNametagMessage.newBuilder().setPlayerUuid(proto).build())
        check(Nametag.ResetAll, ResetNametagsMessage.getDefaultInstance())
    }

    // team

    @Test
    fun `update team members`() {
        val far = TeamMember.newBuilder().setPlayerUuid(proto).setAdventureJsonPlayerName("""{"text":"Mate"}""")
            .setMarkerColor(color(red)).setLocation(Location.newBuilder().setWorld("world").setX(1.5).setY(64.0).setZ(-2.5))
        val near = TeamMember.newBuilder().setPlayerUuid(proto).setMarkerColor(color(red))
        val message = UpdateTeamMembersMessage.newBuilder().addMembers(far).addMembers(near).build()
        check(
            Team.Update(
                listOf(
                    Team.Member(player, """{"text":"Mate"}""", ApolloLocation("world", 1.5, 64.0, -2.5), red),
                    Team.Member(player, null, null, red),
                ),
            ),
            message,
        )
    }

    @Test
    fun `reset team members`() = check(Team.Reset, ResetTeamMembersMessage.getDefaultInstance())

    // hologram

    @Test
    fun `display hologram`() {
        val message = DisplayHologramMessage.newBuilder().setId("spawn")
            .setLocation(Location.newBuilder().setWorld("world").setX(0.5).setY(100.0).setZ(0.5))
            .addAdventureJsonLines("""{"text":"Welcome"}""").setShowThroughWalls(true).setShowShadow(false).setShowBackground(true).build()
        check(Hologram.Display("spawn", ApolloLocation("world", 0.5, 100.0, 0.5), listOf("""{"text":"Welcome"}"""), true, false, true), message)
    }

    @Test
    fun `remove and reset holograms`() {
        check(Hologram.Remove("spawn"), RemoveHologramMessage.newBuilder().setId("spawn").build())
        check(Hologram.Reset, ResetHologramsMessage.getDefaultInstance())
    }

    // staff mods

    @Test
    fun `enable and disable staff mods`() {
        val enable = EnableStaffModsMessage.newBuilder()
            .addStaffMods(com.lunarclient.apollo.staffmod.v1.StaffMod.STAFF_MOD_XRAY)
            .addStaffMods(com.lunarclient.apollo.staffmod.v1.StaffMod.STAFF_MOD_NAMETAGS).setEnabledByDefault(true).build()
        check(StaffMod.Enable(setOf(StaffMod.Mod.XRAY, StaffMod.Mod.NAMETAGS), true), enable)
        val disable = DisableStaffModsMessage.newBuilder().addStaffMods(com.lunarclient.apollo.staffmod.v1.StaffMod.STAFF_MOD_BHOP).build()
        check(StaffMod.Disable(setOf(StaffMod.Mod.BHOP)), disable)
    }

    // transfer

    @Test
    fun `ping and transfer requests`() {
        val id = ByteString.copyFromUtf8("0f8e5c4a-1111-2222-3333-444455556666")
        val requestId = Transfer.RequestId(id.toByteArray())
        check(Transfer.PingRequest(requestId, listOf("mc.example.net", "play.example.org")), PingRequest.newBuilder().setRequestId(id).addServerIps("mc.example.net").addServerIps("play.example.org").build())
        check(Transfer.TransferRequest(requestId, "mc.example.net"), TransferRequest.newBuilder().setRequestId(id).setServerIp("mc.example.net").build())
    }

    @Test
    fun `mod setting requests`() {
        val id = ByteString.copyFromUtf8("0f8e5c4a-1111-2222-3333-444455556666")
        val requestId = Transfer.RequestId(id.toByteArray())
        check(ModSetting.InstalledModsRequest(requestId), InstalledModsRequest.newBuilder().setRequestId(id).build())
        check(ModSetting.ModStatusRequest(requestId), ModStatusRequest.newBuilder().setRequestId(id).build())
    }

    // entity

    @Test
    fun `rainbow sheep and flipped entities`() {
        val ids = listOf(EntityId.newBuilder().setEntityId(42).setEntityUuid(proto).build(), EntityId.newBuilder().setEntityId(7).build())
        val refs = listOf(ApolloEntityRef(42, player), ApolloEntityRef(7, null))
        check(Entity.RainbowSheep(refs, true), OverrideRainbowSheepMessage.newBuilder().addAllEntityIds(ids).build())
        check(Entity.RainbowSheep(refs, false), ResetRainbowSheepMessage.newBuilder().addAllEntityIds(ids).build())
        check(Entity.Flip(refs, true), FlipEntityMessage.newBuilder().addAllEntityIds(ids).build())
        check(Entity.Flip(refs, false), ResetFlipedEntityMessage.newBuilder().addAllEntityIds(ids).build())
    }

    // chat

    @Test
    fun `live chat messages`() {
        check(Chat.DisplayLive(5, """{"text":"Countdown: 3"}"""), DisplayLiveChatMessageMessage.newBuilder().setMessageId(5).setAdventureJsonLines("""{"text":"Countdown: 3"}""").build())
        check(Chat.RemoveLive(5), RemoveLiveChatMessageMessage.newBuilder().setMessageId(5).build())
    }

    @Test
    fun `chat buttons`() {
        val content = ButtonContent.newBuilder().addParts(ButtonContentPart.newBuilder().setAdventureJsonText("""{"text":"Party"}""")).setScale(1f)
        val button = Button.newBuilder().setId("party").setPosition(hud)
            .setSize(ButtonSize.newBuilder().setWidth(40f).setHeight(12f)).setShape(ButtonShape.BUTTON_SHAPE_CIRCLE)
            .setBackgroundColor(color(red)).setContent(content).setTooltip(ButtonTooltip.newBuilder().addAdventureJsonLines("""{"text":"Party chat"}"""))
            .setRunCommand("/chat party").build()
        val expected = Chat.Button(
            "party", ApolloHudPosition(0.25f, 0.75f), 40f to 12f, Chat.Shape.CIRCLE, red, null, null, null,
            Chat.Content(listOf(Chat.Part.Text("""{"text":"Party"}""")), 1f), listOf("""{"text":"Party chat"}"""), Chat.Action.RunCommand("/chat party"),
        )
        check(Chat.DisplayButtons(listOf(expected)), DisplayChatButtonsMessage.newBuilder().addChatButtons(ChatButton.newBuilder().setButton(button)).build())

        val update = UpdateChatButtonMessage.newBuilder().setId("party").setUpdate(ButtonUpdate.newBuilder().setContent(content)).build()
        check(Chat.UpdateButton("party", Chat.Content(listOf(Chat.Part.Text("""{"text":"Party"}""")), 1f), null), update)
        check(Chat.RemoveButton("party"), RemoveChatButtonMessage.newBuilder().setId("party").build())
        check(Chat.ResetButtons, ResetChatButtonsMessage.getDefaultInstance())
    }

    // coloured fire

    @Test
    fun `coloured fire`() {
        check(ColoredFire.Override(player, red), OverrideColoredFireMessage.newBuilder().setPlayerUuid(proto).setColor(color(red)).build())
        check(ColoredFire.Reset(player), ResetColoredFireMessage.newBuilder().setPlayerUuid(proto).build())
        check(ColoredFire.ResetAll, ResetColoredFiresMessage.getDefaultInstance())
    }

    // limb

    @Test
    fun `hide and reset armor pieces`() {
        val pieces = listOf(ArmorPiece.ARMOR_PIECE_HELMET, ArmorPiece.ARMOR_PIECE_BOOTS)
        val expected = setOf(Limb.Armor.HELMET, Limb.Armor.BOOTS)
        check(Limb.ArmorPieces(player, expected, true), HideArmorPiecesMessage.newBuilder().setPlayerUuid(proto).addAllArmorPieces(pieces).build())
        check(Limb.ArmorPieces(player, expected, false), ResetArmorPiecesMessage.newBuilder().setPlayerUuid(proto).addAllArmorPieces(pieces).build())
    }

    @Test
    fun `hide and reset body parts`() {
        val parts = listOf(BodyPart.BODY_PART_HEAD, BodyPart.BODY_PART_RIGHT_LEG)
        val expected = setOf(Limb.Body.HEAD, Limb.Body.RIGHT_LEG)
        check(Limb.BodyParts(player, expected, true), HideBodyPartMessage.newBuilder().setPlayerUuid(proto).addAllBodyParts(parts).build())
        check(Limb.BodyParts(player, expected, false), ResetBodyPartMessage.newBuilder().setPlayerUuid(proto).addAllBodyParts(parts).build())
    }

    // stopwatch

    @Test
    fun `add stopwatch and timer`() {
        val stopwatch = AddStopwatchMessage.newBuilder().setId("race").setName("Race").setResetOnStart(true).setPreventModification(true)
            .setHideWhenStopped(false).setDisplayFormat("mm:ss").setTextColor(color(red)).setHudPosition(hud).build()
        check(Stopwatch.AddStopwatch("race", "Race", true, true, false, "mm:ss", red, ApolloHudPosition(0.25f, 0.75f)), stopwatch)
        val timer = AddTimerMessage.newBuilder().setId("game").setName("Game").setDuration(seconds(300)).setLoop(true)
            .setInGameNotification(true).setTitleTextAdventureJsonLines("""{"text":"Time!"}""").build()
        check(Stopwatch.AddTimer("game", "Game", 300_000, true, false, true, false, null, """{"text":"Time!"}""", null, null), timer)
    }

    @Test
    fun `control stopwatches and timers`() {
        val sw = Stopwatch.Target.STOPWATCH
        val tm = Stopwatch.Target.TIMER
        check(Stopwatch.Control(sw, "race", Stopwatch.Op.START), StartStopwatchMessage.newBuilder().setId("race").build())
        check(Stopwatch.Control(sw, "", Stopwatch.Op.START), StartStopwatchMessage.getDefaultInstance())
        check(Stopwatch.Control(sw, "race", Stopwatch.Op.STOP), StopStopwatchMessage.newBuilder().setId("race").build())
        check(Stopwatch.Control(sw, "race", Stopwatch.Op.RESET), ResetStopwatchMessage.newBuilder().setId("race").build())
        check(Stopwatch.Control(sw, "race", Stopwatch.Op.REMOVE), RemoveStopwatchMessage.newBuilder().setId("race").build())
        check(Stopwatch.ResetAll(sw), ResetStopwatchesMessage.getDefaultInstance())
        check(Stopwatch.Control(tm, "game", Stopwatch.Op.START), StartTimerMessage.newBuilder().setId("game").build())
        check(Stopwatch.Control(tm, "game", Stopwatch.Op.STOP), StopTimerMessage.newBuilder().setId("game").build())
        check(Stopwatch.Control(tm, "game", Stopwatch.Op.RESET), ResetTimerMessage.newBuilder().setId("game").build())
        check(Stopwatch.Control(tm, "game", Stopwatch.Op.REMOVE), RemoveTimerMessage.newBuilder().setId("game").build())
        check(Stopwatch.ResetAll(tm), ResetTimersMessage.getDefaultInstance())
    }

    // module options

    @Test
    fun `server rule options reach the module`() {
        val message = ConfigurableSettings.newBuilder().setApolloModule("server_rule").setEnable(true)
            .putProperties("override-brightness", Value.newBuilder().setBoolValue(true).build())
            .build()
        check(ModuleOptions("server_rule", true, mapOf("override-brightness" to JsonPrimitive(true))), message)
    }

    @Test
    fun `anti portal traps is on by default once Apollo sends its rules`() {
        val reset = ApolloServerRules.onChanged
        ApolloServerRules.onChanged = {}
        try {
            ApolloServerRules.reset()
            assertFalse(ApolloServerRules.antiPortalTraps)
            ApolloServerRules.apply(ModuleOptions("server_rule", true, emptyMap()))
            assertTrue(ApolloServerRules.antiPortalTraps)
            ApolloServerRules.apply(ModuleOptions("server_rule", true, mapOf("anti-portal-traps" to JsonPrimitive(false))))
            assertFalse(ApolloServerRules.antiPortalTraps)
            ApolloServerRules.apply(ModuleOptions("server_rule", false, emptyMap()))
            assertFalse(ApolloServerRules.antiPortalTraps)
        } finally {
            ApolloServerRules.reset()
            ApolloServerRules.onChanged = reset
        }
    }

    @Test
    fun `a server rule value can arrive before its override flag`() {
        val reset = ApolloServerRules.onChanged
        ApolloServerRules.onChanged = {}
        try {
            ApolloServerRules.apply(ModuleOptions("server_rule", true, mapOf("max-chat-length" to JsonPrimitive(100))))
            assertEquals(256, ApolloServerRules.chatLength())
            ApolloServerRules.apply(ModuleOptions("server_rule", true, mapOf("override-max-chat-length" to JsonPrimitive(true))))
            assertEquals(100, ApolloServerRules.chatLength())
            ApolloServerRules.reset()
            ApolloServerRules.apply(ModuleOptions("server_rule", true, mapOf("override-max-chat-length" to JsonPrimitive(true))))
            assertEquals(256, ApolloServerRules.chatLength())
        } finally {
            ApolloServerRules.reset()
            ApolloServerRules.onChanged = reset
        }
    }

    // malformed input

    @Test
    fun `broken module messages are dropped`() {
        val missingUuid = OverrideGlowEffectMessage.newBuilder().setColor(color(red)).build()
        val noBounds = DisplayBorderMessage.newBuilder().setId("a").build()
        val tooManyServers = PingRequest.newBuilder().setRequestId(ByteString.copyFromUtf8("x")).addAllServerIps((1..11).map { "s$it" }).build()
        val noServers = PingRequest.newBuilder().setRequestId(ByteString.copyFromUtf8("x")).build()
        for (message in listOf(missingUuid, noBounds, tooManyServers, noServers, RemoveCooldownMessage.getDefaultInstance())) {
            assertThrows<IllegalArgumentException> { ApolloProtocol.decode(Any.pack(message).toByteArray(), emptyList()) }
        }
        val hugeTeam = UpdateTeamMembersMessage.newBuilder().addAllMembers((0..Team.MAX_MEMBERS).map { TeamMember.newBuilder().setPlayerUuid(proto).build() }).build()
        val cut = ApolloProtocol.decode(Any.pack(hugeTeam).toByteArray(), emptyList()).commands!!.single() as ServerCommand.Apollo
        assertEquals(Team.MAX_MEMBERS, (cut.message as Team.Update).members.size)
        val json = """{"@type":"type.googleapis.com/lunarclient.apollo.glow.v1.OverrideGlowEffectMessage","player_uuid":{"high64":"x"}}"""
        assertThrows<IllegalArgumentException> { ApolloProtocol.decodeJson(json.toByteArray(), emptyList()) }

        val samples = listOf(
            DisplayChatButtonsMessage.newBuilder().addChatButtons(ChatButton.newBuilder().setButton(Button.newBuilder().setId("a").setPosition(hud).setRunCommand("/x"))).build(),
            AddTimerMessage.newBuilder().setId("t").setDuration(seconds(5)).setTextColor(color(red)).build(),
            DisplayTitleMessage.newBuilder().setMessage(Component.newBuilder().setContent("a").addChildren(Component.newBuilder().setContent("b"))).build(),
        )
        val random = Random(11)
        for (sample in samples) {
            val valid = Any.pack(sample).toByteArray()
            repeat(5_000) {
                val bytes = valid.copyOf()
                repeat(1 + random.nextInt(4)) { bytes[random.nextInt(bytes.size)] = random.nextInt(256).toByte() }
                try {
                    ApolloProtocol.decode(bytes, emptyList())
                } catch (_: IllegalArgumentException) {
                }
            }
        }
    }

    @Test
    fun `non-finite numbers are dropped`() {
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val border = DisplayBorderMessage.newBuilder().setId("a").setWorld("world")
                .setBounds(Cuboid2D.newBuilder().setMinX(bad).setMinZ(-5.0).setMaxX(5.0).setMaxZ(5.0)).build()
            val hologram = DisplayHologramMessage.newBuilder().setId("h")
                .setLocation(Location.newBuilder().setWorld("world").setX(0.0).setY(bad).setZ(0.0)).build()
            for (message in listOf(border, hologram)) {
                assertThrows<IllegalArgumentException> { ApolloProtocol.decode(Any.pack(message).toByteArray(), emptyList()) }
            }
        }
        val type = "type.googleapis.com/lunarclient.apollo.hologram.v1.DisplayHologramMessage"
        for (bad in listOf("\"NaN\"", "\"Infinity\"", "\"-Infinity\"", "1e400")) {
            val json = """{"@type":"$type","id":"h","location":{"world":"world","x":$bad,"y":0,"z":0}}"""
            assertThrows<IllegalArgumentException>(bad) { ApolloProtocol.decodeJson(json.toByteArray(), emptyList()) }
        }
        val fine = """{"@type":"$type","id":"h","location":{"world":"world","x":1.5,"y":0,"z":0}}"""
        assertEquals(1, ApolloProtocol.decodeJson(fine.toByteArray(), emptyList()).commands?.size)
    }

    @Test
    fun `every message type survives random input`() {
        assertTrue(ApolloModules.types().size > 30, "only ${ApolloModules.types().size} module types")
        val types = ApolloModules.types() + listOf(
            "waypoint.v1.DisplayWaypointMessage", "waypoint.v1.RemoveWaypointMessage", "waypoint.v1.ShowWaypointMessage",
            "waypoint.v1.HideWaypointMessage", "configurable.v1.OverrideConfigurableSettingsMessage",
            "configurable.v1.ConfigurableSettings", "notification.v1.DisplayNotificationMessage", "player.v1.UpdatePlayerWorldMessage",
        ).map { "lunarclient.apollo.$it" }
        val random = Random(23)
        val values = listOf("1", "-1", "1e308", "\"x\"", "\"\"", "true", "null", "[]", "{}", "[1,\"a\",{}]", "{\"high64\":\"9\"}", "\"2.5s\"")
        for (type in types) {
            repeat(2_000) {
                val body = ByteArray(random.nextInt(48)).also(random::nextBytes)
                val any = ProtoWriter().string(1, "type.googleapis.com/$type").bytes(2, body).bytes()
                rejectsCleanly(type) { ApolloProtocol.decode(any, emptyList()) }
            }
            repeat(500) {
                val fields = (0 until random.nextInt(5)).joinToString("") { ",\"${FIELD_NAMES.random(random)}\":${values.random(random)}" }
                val json = """{"@type":"type.googleapis.com/$type"$fields}"""
                rejectsCleanly(type) { ApolloProtocol.decodeJson(json.toByteArray(), emptyList()) }
            }
        }
    }

    private fun rejectsCleanly(type: String, decode: () -> Unit) {
        try {
            decode()
        } catch (_: IllegalArgumentException) {
        } catch (e: Throwable) {
            throw AssertionError("$type threw ${e::class.simpleName}", e)
        }
    }

    @Test
    fun `json duration and bytes use proto3 json forms`() {
        val json = """{"@type":"type.googleapis.com/lunarclient.apollo.cooldown.v1.DisplayCooldownMessage","name":"a","duration":"2.5s"}"""
        assertEquals(listOf(ServerCommand.Apollo(Cooldown.Display("a", 2500, null, null))), ApolloProtocol.decodeJson(json.toByteArray(), emptyList()).commands)
    }
    private companion object {
        val FIELD_NAMES = listOf(
            "apollo_module", "enable", "properties", "configurable_settings", "title", "description",
            "resource_location", "display_time_seconds", "preview_color", "adventure_json_lines",
            "adventure_json_message", "armor_pieces", "body_parts", "bounds", "button", "chat_buttons", "color",
            "content", "display_time", "duration", "entity_ids", "fade_in_time", "height", "hud_position", "icon",
            "id", "lines", "location", "members", "message", "message_id", "name", "parts", "player_uuid", "position",
            "run_command", "scale", "server_ip", "server_ips", "shape", "size", "staff_mods", "style", "text_color",
            "title_type", "width", "world", "high64", "low64", "x", "y", "z",
        )
    }
}
