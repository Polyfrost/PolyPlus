package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonObject
import org.polyfrost.polyplus.server.OneClientProtocol.MAX_KEY_BYTES
import org.polyfrost.polyplus.server.apollo.ApolloCommon.COLOR
import org.polyfrost.polyplus.server.apollo.ApolloCommon.COMPONENT
import org.polyfrost.polyplus.server.apollo.ApolloCommon.CUBOID_2D
import org.polyfrost.polyplus.server.apollo.ApolloCommon.ENTITY_ID
import org.polyfrost.polyplus.server.apollo.ApolloCommon.HUD_POSITION
import org.polyfrost.polyplus.server.apollo.ApolloCommon.ICON
import org.polyfrost.polyplus.server.apollo.ApolloCommon.ITEM_STACK_ICON
import org.polyfrost.polyplus.server.apollo.ApolloCommon.LOCATION
import org.polyfrost.polyplus.server.apollo.ApolloCommon.UUID_SCHEMA
import org.polyfrost.polyplus.server.apollo.ApolloCommon.color
import org.polyfrost.polyplus.server.apollo.ApolloCommon.requireUuid

/**
 * Decoders for the Apollo modules that only carry data to the client: each Apollo message type maps to a schema
 * and a function building its [ApolloMessage].
 */
internal object ApolloModules {
    private class Decoder(val schema: Schema, val build: (Msg) -> ApolloMessage)

    private val decoders = HashMap<String, Decoder>()

    private fun on(type: String, schema: Schema, build: (Msg) -> ApolloMessage) {
        decoders["lunarclient.apollo.$type"] = Decoder(schema, build)
    }

    private fun empty(type: String, message: ApolloMessage) = on(type, Schema(type), { message })

    private fun id(msg: Msg, number: Int = 1): String = msg.string(number).also { require(it.isNotEmpty()) { "Missing id" } }

    /** Every message type with a decoder, for tests. */
    internal fun types(): Set<String> = decoders.keys

    fun decode(type: String, reader: ProtoReader): List<ApolloMessage>? {
        val decoder = decoders[type] ?: return null
        return listOf(decoder.build(ApolloMessages.read(reader, decoder.schema)))
    }

    fun decodeJson(type: String, json: JsonObject): List<ApolloMessage>? {
        val decoder = decoders[type] ?: return null
        return listOf(decoder.build(ApolloMessages.read(json, decoder.schema)))
    }

    private const val MAX_PING_TYPES = 64

    private val NAME = Schema("name", string(1, "name", MAX_KEY_BYTES))
    private val ID = Schema("id", string(1, "id", MAX_KEY_BYTES))
    private val PLAYER = Schema("player", message(1, "player_uuid", UUID_SCHEMA))
    private val ENTITIES = Schema("entities", message(1, "entity_ids", ENTITY_ID, repeated = true))

    init {
        cooldown()
        title()
        glow()
        border()
        nametag()
        team()
        hologram()
        staffMod()
        transfer()
        modSetting()
        entity()
        chat()
        coloredFire()
        limb()
        stopwatch()
        marker()
        heightLimit()
        beam()
        pingMarker()
    }

    private fun cooldown() {
        val style = Schema(
            "cooldown.v1.CooldownStyle",
            message(1, "circle_start_color", COLOR), message(2, "circle_end_color", COLOR),
            message(3, "circle_edge_color", COLOR), message(4, "text_color", COLOR),
        )
        val display = Schema(
            "cooldown.v1.DisplayCooldownMessage",
            string(1, "name", MAX_KEY_BYTES), duration(2, "duration"), message(3, "icon", ICON), message(4, "style", style),
        )
        on("cooldown.v1.DisplayCooldownMessage", display) { m ->
            Cooldown.Display(
                id(m), m.durationMs(2), ApolloCommon.icon(m.msg(3)),
                m.msg(4)?.let { Cooldown.Style(color(it, 1), color(it, 2), color(it, 3), color(it, 4)) },
            )
        }
        on("cooldown.v1.RemoveCooldownMessage", NAME) { Cooldown.Remove(id(it)) }
        empty("cooldown.v1.ResetCooldownsMessage", Cooldown.Reset)
    }

    private fun title() {
        val display = Schema(
            "title.v1.DisplayTitleMessage",
            enumField(1, "title_type", listOf("TITLE_TYPE_UNSPECIFIED", "TITLE_TYPE_TITLE", "TITLE_TYPE_SUBTITLE")),
            message(2, "message", COMPONENT),
            float(3, "scale"),
            duration(4, "fade_in_time"), duration(5, "display_time"), duration(6, "fade_out_time"),
            string(7, "adventure_json_message"),
            float(8, "interpolation_scale"), float(9, "interpolation_rate"),
        )
        on("title.v1.DisplayTitleMessage", display) { m ->
            Title.Display(
                subtitle = m.int(1) == 2,
                textJson = ApolloCommon.text(m, 7, 2),
                scale = m.float(3),
                fadeInMs = m.durationMs(4),
                displayMs = m.durationMs(5),
                fadeOutMs = m.durationMs(6),
                interpolationScale = m.float(8),
                interpolationRate = m.float(9),
            )
        }
        empty("title.v1.ResetTitlesMessage", Title.Reset)
    }

    private fun glow() {
        val override = Schema("glow.v1.OverrideGlowEffectMessage", message(1, "player_uuid", UUID_SCHEMA), message(2, "color", COLOR))
        on("glow.v1.OverrideGlowEffectMessage", override) { Glow.Override(requireUuid(it, 1), color(it, 2)) }
        on("glow.v1.ResetGlowEffectMessage", PLAYER) { Glow.Reset(requireUuid(it, 1)) }
        empty("glow.v1.ResetGlowEffectsMessage", Glow.ResetAll)
    }

    private fun border() {
        val display = Schema(
            "border.v1.DisplayBorderMessage",
            string(1, "id", MAX_KEY_BYTES), string(2, "world", MAX_KEY_BYTES),
            bool(3, "cancel_entry"), bool(4, "cancel_exit"), bool(5, "can_shrink_or_expand"),
            message(6, "color", COLOR), message(7, "bounds", CUBOID_2D), int32(8, "duration_ticks"),
        )
        on("border.v1.DisplayBorderMessage", display) { m ->
            val bounds = m.msg(7) ?: throw IllegalArgumentException("Border without bounds")
            Border.Display(
                id(m), m.string(2), m.bool(3), m.bool(4), m.bool(5), color(m, 6) ?: -1,
                bounds.double(1), bounds.double(2), bounds.double(3), bounds.double(4), maxOf(0, m.int(8)),
            )
        }
        on("border.v1.RemoveBorderMessage", ID) { Border.Remove(id(it)) }
        empty("border.v1.ResetBordersMessage", Border.Reset)
    }

    private fun nametag() {
        val override = Schema(
            "nametag.v1.OverrideNametagMessage",
            message(1, "player_uuid", UUID_SCHEMA),
            message(2, "lines", COMPONENT, repeated = true),
            string(3, "adventure_json_lines", repeated = true),
            enumField(4, "visibility_override", listOf("NAMETAG_VISIBILITY_OVERRIDE_UNSPECIFIED", "NAMETAG_VISIBILITY_OVERRIDE_NONE", "NAMETAG_VISIBILITY_OVERRIDE_SHOWN", "NAMETAG_VISIBILITY_OVERRIDE_HIDDEN")),
        )
        on("nametag.v1.OverrideNametagMessage", override) { m ->
            val visibility = when (m.int(4)) {
                2 -> Nametag.Visibility.SHOWN
                3 -> Nametag.Visibility.HIDDEN
                else -> Nametag.Visibility.DEFAULT
            }
            Nametag.Override(requireUuid(m, 1), ApolloCommon.lines(m, 3, 2), visibility)
        }
        on("nametag.v1.ResetNametagMessage", PLAYER) { Nametag.Reset(requireUuid(it, 1)) }
        empty("nametag.v1.ResetNametagsMessage", Nametag.ResetAll)
    }

    private fun team() {
        val member = Schema(
            "team.v1.TeamMember",
            message(1, "player_uuid", UUID_SCHEMA), message(2, "player_display_name", COMPONENT),
            message(3, "location", LOCATION), message(4, "marker_color", COLOR), string(5, "adventure_json_player_name"),
        )
        val update = Schema("team.v1.UpdateTeamMembersMessage", message(1, "members", member, repeated = true))
        on("team.v1.UpdateTeamMembersMessage", update) { m ->
            Team.Update(
                ApolloCommon.capped(m.msgs(1), Team.MAX_MEMBERS, "team members").map {
                    Team.Member(requireUuid(it, 1), ApolloCommon.text(it, 5, 2).ifEmpty { null }, ApolloCommon.location(it.msg(3)), color(it, 4))
                },
            )
        }
        empty("team.v1.ResetTeamMembersMessage", Team.Reset)
    }

    private fun hologram() {
        val display = Schema(
            "hologram.v1.DisplayHologramMessage",
            string(1, "id", MAX_KEY_BYTES), message(2, "location", LOCATION), message(3, "lines", COMPONENT, repeated = true),
            bool(4, "show_through_walls"), bool(5, "show_shadow"), bool(6, "show_background"), string(7, "adventure_json_lines", repeated = true),
        )
        on("hologram.v1.DisplayHologramMessage", display) { m ->
            val location = ApolloCommon.location(m.msg(2)) ?: throw IllegalArgumentException("Hologram without a location")
            Hologram.Display(id(m), location, ApolloCommon.lines(m, 7, 3), m.bool(4), m.bool(5), m.bool(6))
        }
        on("hologram.v1.RemoveHologramMessage", ID) { Hologram.Remove(id(it)) }
        empty("hologram.v1.ResetHologramsMessage", Hologram.Reset)
    }

    private fun staffMod() {
        val names = listOf("STAFF_MOD_UNSPECIFIED", "STAFF_MOD_XRAY", "STAFF_MOD_BHOP", "STAFF_MOD_NAMETAGS")
        fun mods(m: Msg) = m.ints(1).mapNotNull { StaffMod.Mod.entries.getOrNull(it - 1) }.toSet()
        on("staffmod.v1.EnableStaffModsMessage", Schema("staffmod.v1.EnableStaffModsMessage", enumField(1, "staff_mods", names, repeated = true), bool(2, "enabled_by_default"))) {
            StaffMod.Enable(mods(it), it.bool(2))
        }
        on("staffmod.v1.DisableStaffModsMessage", Schema("staffmod.v1.DisableStaffModsMessage", enumField(1, "staff_mods", names, repeated = true))) {
            StaffMod.Disable(mods(it))
        }
    }

    private fun modSetting() {
        val installed = Schema("modsetting.v1.InstalledModsRequest", bytes(1, "request_id"))
        on("modsetting.v1.InstalledModsRequest", installed) { ModSetting.InstalledModsRequest(Transfer.RequestId(it.bytes(1))) }
        val status = Schema("modsetting.v1.ModStatusRequest", bytes(1, "request_id"))
        on("modsetting.v1.ModStatusRequest", status) { ModSetting.ModStatusRequest(Transfer.RequestId(it.bytes(1))) }
    }

    private fun transfer() {
        val ping = Schema("transfer.v1.PingRequest", bytes(1, "request_id"), string(2, "server_ips", MAX_KEY_BYTES, repeated = true))
        on("transfer.v1.PingRequest", ping) { m ->
            require(m.strings(2).size in 1..Transfer.MAX_PING_SERVERS) { "Ping request needs 1-${Transfer.MAX_PING_SERVERS} servers" }
            Transfer.PingRequest(Transfer.RequestId(m.bytes(1)), m.strings(2))
        }
        val transfer = Schema("transfer.v1.TransferRequest", bytes(1, "request_id"), string(2, "server_ip", MAX_KEY_BYTES))
        on("transfer.v1.TransferRequest", transfer) { m ->
            Transfer.TransferRequest(Transfer.RequestId(m.bytes(1)), m.string(2).also { require(it.isNotEmpty()) { "Transfer without a server" } })
        }
    }

    private fun entity() {
        fun refs(m: Msg) = m.msgs(1).map(ApolloCommon::entityRef)
        on("entity.v1.OverrideRainbowSheepMessage", ENTITIES) { Entity.RainbowSheep(refs(it), true) }
        on("entity.v1.ResetRainbowSheepMessage", ENTITIES) { Entity.RainbowSheep(refs(it), false) }
        on("entity.v1.FlipEntityMessage", ENTITIES) { Entity.Flip(refs(it), true) }
        on("entity.v1.ResetFlipedEntityMessage", ENTITIES) { Entity.Flip(refs(it), false) }
    }

    private fun chat() {
        on("chat.v1.DisplayLiveChatMessageMessage", Schema("chat.v1.DisplayLiveChatMessageMessage", int32(1, "message_id"), string(2, "adventure_json_lines"))) {
            Chat.DisplayLive(it.int(1), it.string(2))
        }
        on("chat.v1.RemoveLiveChatMessageMessage", Schema("chat.v1.RemoveLiveChatMessageMessage", int32(1, "message_id"))) { Chat.RemoveLive(it.int(1)) }

        val size = Schema("button.v1.ButtonSize", float(1, "width"), float(2, "height"))
        val part = Schema("button.v1.ButtonContentPart", string(1, "adventure_json_text"), message(2, "icon", ICON))
        val content = Schema("button.v1.ButtonContent", message(1, "parts", part, repeated = true), float(2, "scale"))
        val tooltip = Schema("button.v1.ButtonTooltip", string(1, "adventure_json_lines", repeated = true))
        val button = Schema(
            "button.v1.Button",
            string(1, "id", MAX_KEY_BYTES), message(2, "position", HUD_POSITION), message(3, "size", size),
            enumField(4, "shape", listOf("BUTTON_SHAPE_UNSPECIFIED", "BUTTON_SHAPE_ROUNDED_SQUARE", "BUTTON_SHAPE_CIRCLE")),
            message(5, "background_color", COLOR), message(6, "border_color", COLOR),
            message(7, "content", content), message(8, "tooltip", tooltip),
            string(9, "run_command"), string(10, "open_url"),
            enumField(11, "client_action", listOf("BUTTON_CLIENT_ACTION_UNSPECIFIED", "BUTTON_CLIENT_ACTION_OPEN_MINIMAP_VIEW", "BUTTON_CLIENT_ACTION_OPEN_WAYPOINTS_MENU")),
            message(12, "hovered_background_color", COLOR), message(13, "hovered_border_color", COLOR),
        )
        fun content(m: Msg?) = m?.let { c ->
            Chat.Content(
                c.msgs(1).map { p -> p.string(1).ifEmpty { null }?.let { Chat.Part.Text(it) } ?: Chat.Part.Icon(ApolloCommon.icon(p.msg(2))) },
                c.float(2),
            )
        }
        fun tooltip(m: Msg?) = m?.strings(1)?.let { ApolloCommon.capped(it, ApolloCommon.MAX_LINES, "tooltip lines") }
        fun button(m: Msg): Chat.Button {
            val action = when {
                m.has(9) -> Chat.Action.RunCommand(m.string(9))
                m.has(10) -> Chat.Action.OpenUrl(m.string(10))
                m.has(11) -> Chat.Action.Client(m.int(11))
                else -> null
            }
            return Chat.Button(
                id(m), ApolloCommon.hudPosition(m.msg(2)), m.msg(3)?.let { it.float(1) to it.float(2) },
                if (m.int(4) == 2) Chat.Shape.CIRCLE else Chat.Shape.ROUNDED_SQUARE,
                color(m, 5), color(m, 6), color(m, 12), color(m, 13), content(m.msg(7)), tooltip(m.msg(8)), action,
            )
        }
        val chatButton = Schema("chat.v1.ChatButton", message(1, "button", button))
        on("chat.v1.DisplayChatButtonsMessage", Schema("chat.v1.DisplayChatButtonsMessage", message(1, "chat_buttons", chatButton, repeated = true))) { m ->
            Chat.DisplayButtons(ApolloCommon.capped(m.msgs(1), Chat.MAX_BUTTONS, "chat buttons").mapNotNull { it.msg(1) }.map(::button))
        }
        val update = Schema("button.v1.ButtonUpdate", message(1, "content", content), message(2, "tooltip", tooltip))
        on("chat.v1.UpdateChatButtonMessage", Schema("chat.v1.UpdateChatButtonMessage", string(1, "id", MAX_KEY_BYTES), message(2, "update", update))) { m ->
            val u = m.msg(2)
            Chat.UpdateButton(id(m), content(u?.msg(1)), tooltip(u?.msg(2)))
        }
        on("chat.v1.RemoveChatButtonMessage", ID) { Chat.RemoveButton(id(it)) }
        empty("chat.v1.ResetChatButtonsMessage", Chat.ResetButtons)
    }

    private fun coloredFire() {
        val override = Schema("coloredfire.v1.OverrideColoredFireMessage", message(1, "player_uuid", UUID_SCHEMA), message(2, "color", COLOR))
        on("coloredfire.v1.OverrideColoredFireMessage", override) { ColoredFire.Override(requireUuid(it, 1), color(it, 2) ?: -1) }
        on("coloredfire.v1.ResetColoredFireMessage", PLAYER) { ColoredFire.Reset(requireUuid(it, 1)) }
        empty("coloredfire.v1.ResetColoredFiresMessage", ColoredFire.ResetAll)
    }

    private fun limb() {
        val armor = listOf("ARMOR_PIECE_UNSPECIFIED", "ARMOR_PIECE_HELMET", "ARMOR_PIECE_CHESTPLATE", "ARMOR_PIECE_LEGGINGS", "ARMOR_PIECE_BOOTS")
        val body = listOf("BODY_PART_UNSPECIFIED", "BODY_PART_HEAD", "BODY_PART_TORSO", "BODY_PART_LEFT_ARM", "BODY_PART_RIGHT_ARM", "BODY_PART_LEFT_LEG", "BODY_PART_RIGHT_LEG")
        val armorSchema = Schema("limb.v1.ArmorPieces", message(1, "player_uuid", UUID_SCHEMA), enumField(2, "armor_pieces", armor, repeated = true))
        val bodySchema = Schema("limb.v1.BodyParts", message(1, "player_uuid", UUID_SCHEMA), enumField(2, "body_parts", body, repeated = true))
        fun pieces(m: Msg) = m.ints(2).mapNotNull { Limb.Armor.entries.getOrNull(it - 1) }.toSet()
        fun parts(m: Msg) = m.ints(2).mapNotNull { Limb.Body.entries.getOrNull(it - 1) }.toSet()
        on("limb.v1.HideArmorPiecesMessage", armorSchema) { Limb.ArmorPieces(requireUuid(it, 1), pieces(it), true) }
        on("limb.v1.ResetArmorPiecesMessage", armorSchema) { Limb.ArmorPieces(requireUuid(it, 1), pieces(it), false) }
        on("limb.v1.HideBodyPartMessage", bodySchema) { Limb.BodyParts(requireUuid(it, 1), parts(it), true) }
        on("limb.v1.ResetBodyPartMessage", bodySchema) { Limb.BodyParts(requireUuid(it, 1), parts(it), false) }
    }

    private fun stopwatch() {
        val stopwatch = Schema(
            "stopwatch.v1.AddStopwatchMessage",
            string(1, "id", MAX_KEY_BYTES), string(2, "name", MAX_KEY_BYTES), bool(3, "reset_on_start"), bool(4, "prevent_modification"),
            bool(5, "hide_when_stopped"), string(6, "display_format", MAX_KEY_BYTES), message(7, "text_color", COLOR), message(8, "hud_position", HUD_POSITION),
        )
        on("stopwatch.v1.AddStopwatchMessage", stopwatch) { m ->
            Stopwatch.AddStopwatch(id(m), m.string(2), m.bool(3), m.bool(4), m.bool(5), m.string(6).ifEmpty { null }, color(m, 7), ApolloCommon.hudPosition(m.msg(8)))
        }
        val timer = Schema(
            "stopwatch.v1.AddTimerMessage",
            string(1, "id", MAX_KEY_BYTES), string(2, "name", MAX_KEY_BYTES), duration(3, "duration"), bool(4, "loop"),
            bool(5, "prevent_modification"), bool(6, "in_game_notification"), bool(7, "hide_when_stopped"),
            string(8, "display_format", MAX_KEY_BYTES), string(9, "title_text_adventure_json_lines"),
            message(10, "text_color", COLOR), message(11, "hud_position", HUD_POSITION),
        )
        on("stopwatch.v1.AddTimerMessage", timer) { m ->
            Stopwatch.AddTimer(
                id(m), m.string(2), m.durationMs(3), m.bool(4), m.bool(5), m.bool(6), m.bool(7), m.string(8).ifEmpty { null },
                m.string(9).ifEmpty { null }, color(m, 10), ApolloCommon.hudPosition(m.msg(11)),
            )
        }
        // An empty id addresses the single stopwatch older servers use.
        on("stopwatch.v1.StartStopwatchMessage", ID) { Stopwatch.Control(Stopwatch.Target.STOPWATCH, it.string(1), Stopwatch.Op.START) }
        on("stopwatch.v1.StopStopwatchMessage", ID) { Stopwatch.Control(Stopwatch.Target.STOPWATCH, it.string(1), Stopwatch.Op.STOP) }
        on("stopwatch.v1.ResetStopwatchMessage", ID) { Stopwatch.Control(Stopwatch.Target.STOPWATCH, it.string(1), Stopwatch.Op.RESET) }
        on("stopwatch.v1.RemoveStopwatchMessage", ID) { Stopwatch.Control(Stopwatch.Target.STOPWATCH, id(it), Stopwatch.Op.REMOVE) }
        empty("stopwatch.v1.ResetStopwatchesMessage", Stopwatch.ResetAll(Stopwatch.Target.STOPWATCH))
        on("stopwatch.v1.StartTimerMessage", ID) { Stopwatch.Control(Stopwatch.Target.TIMER, id(it), Stopwatch.Op.START) }
        on("stopwatch.v1.StopTimerMessage", ID) { Stopwatch.Control(Stopwatch.Target.TIMER, id(it), Stopwatch.Op.STOP) }
        on("stopwatch.v1.ResetTimerMessage", ID) { Stopwatch.Control(Stopwatch.Target.TIMER, id(it), Stopwatch.Op.RESET) }
        on("stopwatch.v1.RemoveTimerMessage", ID) { Stopwatch.Control(Stopwatch.Target.TIMER, id(it), Stopwatch.Op.REMOVE) }
        empty("stopwatch.v1.ResetTimersMessage", Stopwatch.ResetAll(Stopwatch.Target.TIMER))
    }

    private fun marker() {
        val colored = Schema("marker.v1.MarkerColor", message(1, "color", COLOR))
        val flag = Schema("marker.v1.MarkerFlag", message(1, "normal", colored), message(2, "danger", colored), message(3, "info", colored), message(4, "interest", colored))
        val itemTarget = Schema("marker.v1.ItemTarget", message(1, "item_stack", ITEM_STACK_ICON))
        val target = Schema(
            "marker.v1.MarkerTarget",
            message(1, "item", itemTarget), message(2, "block", itemTarget),
            message(3, "entity", Schema("marker.v1.EntityTarget", string(1, "entity_type", MAX_KEY_BYTES))),
            message(4, "player", Schema("marker.v1.PlayerTarget", message(1, "uuid", UUID_SCHEMA), string(2, "name", MAX_KEY_BYTES))),
        )
        val conditions = listOf("UNSPECIFIED", "NEVER", "HOVER", "ALWAYS").map { "MARKER_DISPLAY_CONDITION_$it" }
        val style = Schema(
            "marker.v1.MarkerStyle",
            float(1, "scale"), bool(2, "animate_marker_on_hover"), bool(3, "compact_mode"), bool(4, "text_shadow"),
            string(5, "owner_suffix", MAX_KEY_BYTES),
            enumField(6, "owner_display", listOf("UNSPECIFIED", "HEAD", "NAME").map { "MARKER_OWNER_DISPLAY_$it" }),
            enumField(7, "show_owner", conditions), enumField(8, "show_coordinates", conditions),
            enumField(9, "show_distance", conditions), enumField(10, "show_description", conditions),
            enumField(11, "description_display", listOf("UNSPECIFIED", "ICON", "TEXT").map { "MARKER_DESCRIPTION_DISPLAY_$it" }),
        )
        val display = Schema(
            "marker.v1.DisplayMarkerMessage",
            string(1, "id", MAX_KEY_BYTES), message(2, "location", LOCATION), message(3, "owner_id", UUID_SCHEMA),
            string(4, "owner_name", MAX_KEY_BYTES), message(5, "flag", flag), message(6, "target", target), duration(7, "duration"),
            bool(8, "in_game_notification"), bool(9, "chat_notify"), bool(10, "middle_click_remove"), message(11, "style", style),
        )
        fun show(m: Msg, number: Int) = Marker.Show.entries.getOrElse(m.int(number)) { Marker.Show.DEFAULT }
        fun choice(m: Msg, number: Int): Boolean? = when (m.int(number)) {
            1 -> true
            2 -> false
            else -> null
        }
        on("marker.v1.DisplayMarkerMessage", display) { m ->
            val location = ApolloCommon.location(m.msg(2)) ?: throw IllegalArgumentException("Marker without a location")
            val flagMsg = m.msg(5)
            val kindIndex = (1..4).firstOrNull { flagMsg?.msg(it) != null }
            val kind = kindIndex?.let { Marker.Kind.entries[it - 1] } ?: Marker.Kind.NORMAL
            val color = kindIndex?.let { flagMsg?.msg(it)?.let { c -> color(c, 1) } }
            val targetMsg = m.msg(6)
            val markerTarget = targetMsg?.let { t ->
                t.msg(1)?.let { ApolloCommon.itemStack(it.msg(1))?.let(Marker.Target::Item) }
                    ?: t.msg(2)?.let { ApolloCommon.itemStack(it.msg(1))?.let(Marker.Target::Block) }
                    ?: t.msg(3)?.let { Marker.Target.Entity(it.string(1)) }
                    ?: t.msg(4)?.let { Marker.Target.Player(ApolloCommon.uuid(it.msg(1)), it.string(2)) }
            }
            val markerStyle = m.msg(11)?.let {
                Marker.Style(
                    scale = it.float(1), animateOnHover = it.bool(2), compact = it.bool(3), textShadow = it.bool(4),
                    ownerSuffix = it.string(5), ownerHead = choice(it, 6),
                    showOwner = show(it, 7), showCoordinates = show(it, 8), showDistance = show(it, 9), showDescription = show(it, 10),
                    descriptionIcon = choice(it, 11),
                )
            }
            Marker.Display(
                id(m), location, ApolloCommon.uuid(m.msg(3)), m.string(4), kind, color, markerTarget, m.durationMs(7),
                m.bool(8), m.bool(9), m.bool(10), markerStyle,
            )
        }
        on("marker.v1.RemoveMarkerMessage", ID) { Marker.Remove(id(it)) }
        empty("marker.v1.ResetMarkersMessage", Marker.Reset)
    }

    private fun heightLimit() {
        val override = Schema(
            "heightlimit.v1.OverrideHeightLimitMessage",
            string(1, "world", MAX_KEY_BYTES), int32(2, "limit"), string(3, "display_name_adventure_json_lines"),
        )
        val world = Schema("heightlimit.v1.RemoveHeightLimitMessage", string(1, "world", MAX_KEY_BYTES))
        on("heightlimit.v1.OverrideHeightLimitMessage", override) { HeightLimit.Override(it.string(1), it.int(2), it.string(3)) }
        on("heightlimit.v1.RemoveHeightLimitMessage", world) { HeightLimit.Remove(it.string(1)) }
        empty("heightlimit.v1.ResetHeightLimitsMessage", HeightLimit.Reset)
    }

    private fun pingMarker() {
        val type = Schema("pingmarker.v1.SetPingMarkerTypeMessage", string(1, "id", MAX_KEY_BYTES), message(2, "icon", ICON))
        fun type(m: Msg) = PingMarker.Type(id(m), ApolloCommon.icon(m.msg(2)))
        on("pingmarker.v1.SetPingMarkerTypeMessage", type) { PingMarker.SetTypes(listOf(type(it)), replace = false) }
        val types = Schema("pingmarker.v1.SetPingMarkerTypesMessage", message(1, "types", type, repeated = true))
        on("pingmarker.v1.SetPingMarkerTypesMessage", types) { m ->
            PingMarker.SetTypes(ApolloCommon.capped(m.msgs(1), MAX_PING_TYPES, "ping marker types").map(::type), replace = true)
        }
        on("pingmarker.v1.RemovePingMarkerTypeMessage", ID) { PingMarker.RemoveType(id(it)) }
        empty("pingmarker.v1.ResetPingMarkerTypesMessage", PingMarker.ResetTypes)
        val sound = Schema(
            "common.v1.Sound",
            message(1, "simple_resource_location", Schema("common.v1.SimpleResourceLocationSound", string(1, "resource_location", MAX_KEY_BYTES))),
        )
        val display = Schema(
            "pingmarker.v1.DisplayPlayerPingMessage",
            message(1, "id", UUID_SCHEMA), string(2, "type", MAX_KEY_BYTES), message(3, "location", LOCATION), message(4, "color", COLOR),
            message(5, "icon", ICON), message(6, "sound", sound), duration(7, "duration"), bool(8, "focus"),
        )
        on("pingmarker.v1.DisplayPlayerPingMessage", display) { m ->
            PingMarker.Display(
                requireUuid(m, 1), m.string(2),
                ApolloCommon.location(m.msg(3)) ?: throw IllegalArgumentException("Ping without a location"),
                color(m, 4), ApolloCommon.icon(m.msg(5)), m.msg(6)?.msg(1)?.string(1)?.ifEmpty { null }, m.durationMs(7), m.bool(8),
            )
        }
        val ping = Schema("pingmarker.v1.RemovePlayerPingMessage", message(1, "id", UUID_SCHEMA))
        on("pingmarker.v1.RemovePlayerPingMessage", ping) { PingMarker.Remove(requireUuid(it, 1)) }
        empty("pingmarker.v1.ResetPlayerPingMessage", PingMarker.Reset)
    }

    private fun beam() {
        val blockLocation = Schema(
            "common.v1.BlockLocation",
            string(1, "world", MAX_KEY_BYTES), sint32(2, "x"), sint32(3, "y"), sint32(4, "z"),
        )
        val display = Schema(
            "beam.v1.DisplayBeaconBeamMessage",
            string(1, "id", MAX_KEY_BYTES), message(2, "color", COLOR), message(3, "location", blockLocation),
        )
        on("beam.v1.DisplayBeaconBeamMessage", display) { m ->
            val at = m.msg(3) ?: throw IllegalArgumentException("Beam without a location")
            Beam.Display(id(m), at.string(1), at.int(2), at.int(3), at.int(4), color(m, 2))
        }
        on("beam.v1.RemoveBeaconBeamMessage", ID) { Beam.Remove(id(it)) }
        empty("beam.v1.ResetBeaconBeamsMessage", Beam.Reset)
    }
}
