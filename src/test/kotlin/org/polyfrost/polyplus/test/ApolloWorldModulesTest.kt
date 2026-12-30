package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.Duration
import com.google.protobuf.Message
import com.google.protobuf.util.JsonFormat
import com.lunarclient.apollo.beam.v1.DisplayBeaconBeamMessage
import com.lunarclient.apollo.beam.v1.RemoveBeaconBeamMessage
import com.lunarclient.apollo.beam.v1.ResetBeaconBeamsMessage
import com.lunarclient.apollo.common.v1.BlockLocation
import com.lunarclient.apollo.common.v1.Color
import com.lunarclient.apollo.common.v1.ItemStackIcon
import com.lunarclient.apollo.common.v1.Location
import com.lunarclient.apollo.common.v1.PlayerLocation
import com.lunarclient.apollo.common.v1.Uuid
import com.lunarclient.apollo.heightlimit.v1.OverrideHeightLimitMessage
import com.lunarclient.apollo.heightlimit.v1.RemoveHeightLimitMessage
import com.lunarclient.apollo.heightlimit.v1.ResetHeightLimitsMessage
import com.lunarclient.apollo.marker.v1.BlockTarget
import com.lunarclient.apollo.marker.v1.DangerMarker
import com.lunarclient.apollo.marker.v1.DisplayMarkerMessage
import com.lunarclient.apollo.marker.v1.InterestMarker
import com.lunarclient.apollo.marker.v1.MarkerDescriptionDisplay
import com.lunarclient.apollo.marker.v1.MarkerDisplayCondition
import com.lunarclient.apollo.marker.v1.MarkerFlag
import com.lunarclient.apollo.marker.v1.MarkerOwnerDisplay
import com.lunarclient.apollo.marker.v1.MarkerStyle
import com.lunarclient.apollo.marker.v1.MarkerTarget
import com.lunarclient.apollo.marker.v1.PlayerTarget
import com.lunarclient.apollo.marker.v1.RemoveMarkerMessage
import com.lunarclient.apollo.marker.v1.ResetMarkersMessage
import com.lunarclient.apollo.packetenrichment.v1.BlockHit
import com.lunarclient.apollo.packetenrichment.v1.Direction
import com.lunarclient.apollo.packetenrichment.v1.Miss
import com.lunarclient.apollo.packetenrichment.v1.PacketInfo
import com.lunarclient.apollo.packetenrichment.v1.PlayerAttackMessage
import com.lunarclient.apollo.packetenrichment.v1.PlayerChatCloseMessage
import com.lunarclient.apollo.packetenrichment.v1.PlayerChatOpenMessage
import com.lunarclient.apollo.packetenrichment.v1.PlayerInfo
import com.lunarclient.apollo.packetenrichment.v1.PlayerInventoryCloseMessage
import com.lunarclient.apollo.packetenrichment.v1.PlayerInventoryOpenMessage
import com.lunarclient.apollo.packetenrichment.v1.PlayerUseItemBucketMessage
import com.lunarclient.apollo.packetenrichment.v1.PlayerUseItemMessage
import com.lunarclient.apollo.packetenrichment.v1.RayTraceResult
import com.google.protobuf.Timestamp
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloBeams
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimits
import org.polyfrost.polyplus.client.apollo.ApolloWorld
import org.polyfrost.polyplus.compat.WWaypointsServerRestrictions
import org.polyfrost.polyplus.client.apollo.ApolloMarkers
import org.polyfrost.polyplus.client.apollo.ApolloOverlay
import org.polyfrost.polyplus.server.apollo.Team
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.ServerWaypoint
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment
import org.polyfrost.polyplus.server.apollo.ApolloEnrichment.Kind
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.ApolloLocation
import org.polyfrost.polyplus.server.apollo.ApolloMessage
import org.polyfrost.polyplus.server.apollo.Beam
import org.polyfrost.polyplus.server.apollo.HeightLimit
import org.polyfrost.polyplus.server.apollo.Marker
import java.util.UUID

/** Apollo's marker, height limit and packet enrichment modules: one test per message, plus what the client does with them. */
class ApolloWorldModulesTest {
    private val support = ApolloTestSupport(
        emptyList(),
        DisplayMarkerMessage.getDefaultInstance(), RemoveMarkerMessage.getDefaultInstance(), ResetMarkersMessage.getDefaultInstance(),
        OverrideHeightLimitMessage.getDefaultInstance(), RemoveHeightLimitMessage.getDefaultInstance(), ResetHeightLimitsMessage.getDefaultInstance(),
        DisplayBeaconBeamMessage.getDefaultInstance(), RemoveBeaconBeamMessage.getDefaultInstance(), ResetBeaconBeamsMessage.getDefaultInstance(),
    )
    private val enrichmentTypes = JsonFormat.TypeRegistry.newBuilder().add(
        listOf(
            PlayerAttackMessage.getDescriptor(), PlayerChatOpenMessage.getDescriptor(), PlayerChatCloseMessage.getDescriptor(),
            PlayerInventoryOpenMessage.getDescriptor(), PlayerInventoryCloseMessage.getDescriptor(),
            PlayerUseItemMessage.getDescriptor(), PlayerUseItemBucketMessage.getDescriptor(),
        ),
    ).build()

    private val owner = UUID.fromString("b2c6a8f1-0f4e-4c1c-9d3a-8e2f7a6b5c4d")
    private fun uuid(uuid: UUID) = Uuid.newBuilder().setHigh64(uuid.mostSignificantBits).setLow64(uuid.leastSignificantBits).build()
    private fun check(expected: ApolloMessage, message: Message) = support.assertCommands(listOf(ServerCommand.Apollo(expected)), message)

    private val viewerId = UUID.fromString("0f8c2d6e-3b1a-4e7f-9a2c-5d4b3e2f1a0c")

    @BeforeEach
    fun place() {
        ApolloMarkers.viewer = { ApolloMarkers.Viewer(viewerId, 10.5, 64.0, 6.5) }
    }

    @AfterEach
    fun clear() {
        ApolloMarkers.clear()
        ApolloMarkers.viewer = { null }
        ApolloOverlay.updateTeam(emptyList(), 0)
    }

    // markers

    private val fullMarker = Marker.Display(
        id = "bed", location = ApolloLocation("world", 10.5, 64.0, -3.5), ownerId = owner, ownerName = "Steve",
        kind = Marker.Kind.DANGER, color = 0xFFFF2020.toInt(), target = Marker.Target.Block(ApolloIcon.Item("minecraft:red_bed", 0, 0)),
        durationMs = 30_000, notify = true, chatNotify = true, middleClickRemove = true,
        style = Marker.Style(
            scale = 1.5f, animateOnHover = true, compact = false, textShadow = true, ownerSuffix = " (team)", ownerHead = false,
            showOwner = Marker.Show.ALWAYS, showCoordinates = Marker.Show.HOVER, showDistance = Marker.Show.NEVER,
            showDescription = Marker.Show.ALWAYS, descriptionIcon = false,
        ),
    )

    @Test
    fun `display marker`() {
        val message = DisplayMarkerMessage.newBuilder().setId("bed")
            .setLocation(Location.newBuilder().setWorld("world").setX(10.5).setY(64.0).setZ(-3.5))
            .setOwnerId(uuid(owner)).setOwnerName("Steve")
            .setFlag(MarkerFlag.newBuilder().setDanger(DangerMarker.newBuilder().setColor(Color.newBuilder().setColor(0xFFFF2020.toInt()))))
            .setTarget(MarkerTarget.newBuilder().setBlock(BlockTarget.newBuilder().setItemStack(ItemStackIcon.newBuilder().setItemName("minecraft:red_bed"))))
            .setDuration(Duration.newBuilder().setSeconds(30))
            .setInGameNotification(true).setChatNotify(true).setMiddleClickRemove(true)
            .setStyle(
                MarkerStyle.newBuilder().setScale(1.5f).setAnimateMarkerOnHover(true).setTextShadow(true).setOwnerSuffix(" (team)")
                    .setOwnerDisplay(MarkerOwnerDisplay.MARKER_OWNER_DISPLAY_NAME)
                    .setShowOwner(MarkerDisplayCondition.MARKER_DISPLAY_CONDITION_ALWAYS)
                    .setShowCoordinates(MarkerDisplayCondition.MARKER_DISPLAY_CONDITION_HOVER)
                    .setShowDistance(MarkerDisplayCondition.MARKER_DISPLAY_CONDITION_NEVER)
                    .setShowDescription(MarkerDisplayCondition.MARKER_DISPLAY_CONDITION_ALWAYS)
                    .setDescriptionDisplay(MarkerDescriptionDisplay.MARKER_DESCRIPTION_DISPLAY_TEXT),
            ).build()
        check(fullMarker, message)
    }

    @Test
    fun `display marker with nothing but a place`() {
        // no flag, target or style: a normal marker in the client's colours
        val message = DisplayMarkerMessage.newBuilder().setId("m").setLocation(Location.newBuilder().setWorld("world").setX(1.0)).build()
        check(Marker.Display("m", ApolloLocation("world", 1.0, 0.0, 0.0), null, "", Marker.Kind.NORMAL, null, null, 0, false, false, false, null), message)
        val player = message.toBuilder()
            .setFlag(MarkerFlag.newBuilder().setInterest(InterestMarker.getDefaultInstance()))
            .setTarget(MarkerTarget.newBuilder().setPlayer(PlayerTarget.newBuilder().setUuid(uuid(owner)).setName("Alex"))).build()
        check(Marker.Display("m", ApolloLocation("world", 1.0, 0.0, 0.0), null, "", Marker.Kind.INTEREST, null, Marker.Target.Player(owner, "Alex"), 0, false, false, false, null), player)
    }

    @Test
    fun `remove and reset markers`() {
        check(Marker.Remove("bed"), RemoveMarkerMessage.newBuilder().setId("bed").build())
        check(Marker.Reset, ResetMarkersMessage.getDefaultInstance())
    }

    @Test
    fun `marker text follows the server's style`() {
        assertEquals(listOf("Steve (team)", "Red Bed"), ApolloMarkers.labelLines(fullMarker, hovered = false, distance = 12.4))
        assertEquals(listOf("Steve (team)", "Red Bed", "10, 64, -4"), ApolloMarkers.labelLines(fullMarker, hovered = true, distance = 12.4))
        // no style: Apollo's defaults (owner always, distance on hover, description as the icon, no coordinates)
        val plain = fullMarker.copy(style = null)
        assertEquals(emptyList<String>(), ApolloMarkers.labelLines(plain, hovered = false, distance = 12.4))
        assertEquals(listOf("12m"), ApolloMarkers.labelLines(plain, hovered = true, distance = 12.4))
        assertEquals(listOf("Steve's Marker"), ApolloMarkers.labelLines(plain.copy(ownerId = null), hovered = false, distance = 12.4))
        assertTrue(ApolloMarkers.descriptionAsIcon(plain))
        // compact markers always use the owner's head and the description icon, and drop the owner suffix
        val compact = fullMarker.copy(style = fullMarker.style!!.copy(compact = true, showDistance = Marker.Show.ALWAYS, descriptionIcon = false))
        assertTrue(ApolloMarkers.ownerAsHead(compact))
        assertTrue(ApolloMarkers.descriptionAsIcon(compact))
        assertEquals(listOf("12m"), ApolloMarkers.labelLines(compact, hovered = false, distance = 12.4))
        assertEquals(listOf("10, 64, -4", "12m"), ApolloMarkers.labelLines(compact, hovered = true, distance = 12.4))
        assertEquals(listOf("Steve", "12m"), ApolloMarkers.labelLines(compact.copy(ownerId = null), hovered = false, distance = 12.4))
    }

    @Test
    fun `marker description follows its display condition`() {
        fun shown(show: Marker.Show, hovered: Boolean) =
            ApolloMarkers.showsDescription(fullMarker.copy(style = fullMarker.style!!.copy(showDescription = show)), hovered)
        assertFalse(shown(Marker.Show.NEVER, hovered = true))
        assertFalse(shown(Marker.Show.HOVER, hovered = false))
        assertTrue(shown(Marker.Show.HOVER, hovered = true))
        assertTrue(shown(Marker.Show.ALWAYS, hovered = false))
    }

    @Test
    fun `marker owner shows as a head when the server asks`() {
        val head = fullMarker.copy(style = fullMarker.style!!.copy(ownerHead = true))
        assertTrue(ApolloMarkers.ownerAsHead(head))
        assertTrue(ApolloMarkers.showsOwner(head, hovered = false))
        // the head takes the owner's line
        assertEquals(listOf("Red Bed"), ApolloMarkers.labelLines(head, hovered = false, distance = 12.4))
        // without an owner UUID there is no head to show, so the name stays
        assertFalse(ApolloMarkers.ownerAsHead(head.copy(ownerId = null)))
        assertEquals(listOf("Steve (team)", "Red Bed"), ApolloMarkers.labelLines(head.copy(ownerId = null), hovered = false, distance = 12.4))
        // the owner's display condition applies to the head too
        val onHover = head.copy(style = head.style!!.copy(showOwner = Marker.Show.HOVER))
        assertFalse(ApolloMarkers.showsOwner(onHover, hovered = false))
        assertTrue(ApolloMarkers.showsOwner(onHover, hovered = true))
        // no style: the Markers mod shows the owner's head
        assertTrue(ApolloMarkers.ownerAsHead(fullMarker.copy(style = null)))
        assertTrue(ApolloMarkers.ownerAsHead(fullMarker.copy(style = fullMarker.style.copy(ownerHead = null))))
    }

    @Test
    fun `marker size follows Lunar's scale, hover and distance`() {
        // no style: scale 1
        assertEquals(1.05f, ApolloMarkers.size(fullMarker.copy(style = null), 0f, 0.0), 1e-5f)
        // the server's scale as sent, no clamp, 0 stays 0
        assertEquals(1.55f, ApolloMarkers.size(fullMarker, 0f, 0.0), 1e-5f)
        assertEquals(5.05f, ApolloMarkers.size(fullMarker.copy(style = fullMarker.style!!.copy(scale = 5f)), 0f, 0.0), 1e-5f)
        assertEquals(0.05f, ApolloMarkers.size(fullMarker.copy(style = fullMarker.style.copy(scale = 0f)), 0f, 0.0), 1e-5f)
        // fully hovered: 25% bigger
        assertEquals(1.55f * 1.25f, ApolloMarkers.size(fullMarker, 1f, 0.0), 1e-5f)
        // shrinks with distance and is gone about 341 blocks away
        assertEquals(1.05f - 1f, ApolloMarkers.size(fullMarker.copy(style = null), 0f, 325.0), 1e-5f)
        assertTrue(ApolloMarkers.size(fullMarker.copy(style = null), 0f, 342.0) < 0f)
        assertTrue(ApolloMarkers.animates(fullMarker.copy(style = null)))
        assertFalse(ApolloMarkers.animates(fullMarker.copy(style = fullMarker.style.copy(animateOnHover = false))))
    }

    @Test
    fun `markers far from the player are dropped on arrival, whatever their world`() {
        val quiet = fullMarker.copy(notify = false, chatNotify = false)
        ApolloMarkers.display(quiet.copy(id = "near", location = ApolloLocation("elsewhere", 1000.0, 64.0, 6.0)), now = 0)
        ApolloMarkers.display(quiet.copy(id = "far", location = ApolloLocation("world", 1040.0, 64.0, 6.0)), now = 0)
        assertEquals(listOf("near"), ApolloMarkers.shown(now = 0).map { it.marker.id })
        // no player: nothing is placed
        ApolloMarkers.viewer = { null }
        ApolloMarkers.display(quiet.copy(id = "none"), now = 0)
        assertEquals(listOf("near"), ApolloMarkers.shown(now = 0).map { it.marker.id })
    }

    @Test
    fun `markers expire, and players remove them only when allowed`() {
        val quiet = fullMarker.copy(notify = false, chatNotify = false)
        ApolloMarkers.display(quiet, now = 1_000)
        ApolloMarkers.display(quiet.copy(id = "default", durationMs = 0, middleClickRemove = false), now = 1_000)
        // an unset duration is the Markers mod's 20 seconds
        assertEquals(2, ApolloMarkers.shown(now = 20_999).size)
        assertFalse(ApolloMarkers.removeByPlayer("default"))
        assertEquals(listOf("bed"), ApolloMarkers.shown(now = 21_000).map { it.marker.id })
        assertTrue(ApolloMarkers.shown(now = 31_000).isEmpty())
        ApolloMarkers.display(quiet, now = 40_000)
        assertTrue(ApolloMarkers.removeByPlayer("bed"))
        assertEquals(0, ApolloMarkers.count())
    }

    @Test
    fun `marker notices and colours`() {
        var chat: String? = null
        var popup: Pair<String, String>? = null
        val sounds = ArrayList<FloatArray>()
        ApolloMarkers.chat = { chat = it }
        ApolloMarkers.popup = { title, body -> popup = title to body }
        ApolloMarkers.sound = { x, y, z, pitch -> sounds += floatArrayOf(x.toFloat(), y.toFloat(), z.toFloat(), pitch) }
        try {
            ApolloMarkers.display(fullMarker, now = 0)
            assertEquals("\u00A77Steve\u00A77 marked \u00A7aRed Bed \u00A7c(danger) \u00A7710.0 blocks away\u00A78 (10.5 64.0 -3.5)", chat)
            assertEquals("Markers" to "Steve marked Red Bed (danger) 10.0 blocks away (10.5 64.0 -3.5)", popup)
            // pitch 0.5 for danger, from pi blocks toward the marker
            assertEquals(listOf(10.5f, 64f, 6.5f - Math.PI.toFloat(), 0.5f), sounds.single().toList())
            // sent again after it expired, while nothing drew the markers
            chat = null
            ApolloMarkers.display(fullMarker.copy(notify = false), now = 1_000_000)
            assertEquals("\u00A77Steve\u00A77 marked \u00A7aRed Bed \u00A7c(danger) \u00A7710.0 blocks away\u00A78 (10.5 64.0 -3.5)", chat)
            // the player's own normal marker, with nothing marked; pitch 2
            val own = fullMarker.copy(id = "own", ownerId = viewerId, kind = Marker.Kind.NORMAL, target = null, notify = false)
            ApolloMarkers.display(own, now = 0)
            assertEquals("\u00A7aYou\u00A77 marked \u00A7aUnknown \u00A7710.0 blocks away\u00A78 (10.5 64.0 -3.5)", chat)
            assertEquals(2f, sounds.last()[3])
        } finally {
            ApolloMarkers.chat = {}
            ApolloMarkers.popup = { _, _ -> }
            ApolloMarkers.sound = { _, _, _, _ -> }
        }
        assertEquals(0xFFFF2020.toInt(), ApolloMarkers.argb(fullMarker))
        assertEquals(0x80FF2020.toInt(), ApolloMarkers.argb(fullMarker.copy(color = 0x80FF2020.toInt())))
        assertEquals(0xFFFF2020.toInt(), ApolloMarkers.argb(fullMarker.copy(color = 0xFF2020)))
        assertEquals(0xBEAEE1FC.toInt(), ApolloMarkers.argb(fullMarker.copy(kind = Marker.Kind.NORMAL, color = null)))
        assertEquals("Iron Golem", ApolloMarkers.targetName(Marker.Target.Entity("minecraft:iron_golem")))
        assertNull(ApolloMarkers.targetName(Marker.Target.Entity("minecraft:")))
    }

    // holograms and team markers

    @Test
    fun `hologram lines stack up from a block above the spot`() {
        assertEquals(listOf(1.5, 1.25, 1.0), (0 until 3).map { ApolloOverlay.hologramLineY(it, 3) })
        assertEquals(1.6f / 60f, ApolloOverlay.HOLOGRAM_SCALE)
    }

    @Test
    fun `team markers grow with distance up to 128 blocks`() {
        assertEquals(1f / 60f, ApolloOverlay.teamScale(0.0), 1e-7f)
        assertEquals((1f / 60f) * (1f + 32 * 0.15f), ApolloOverlay.teamScale(32.0), 1e-6f)
        // past 128 blocks it keeps the same size on screen
        val at128 = ApolloOverlay.teamScale(128.0)
        assertEquals(at128 * 2f, ApolloOverlay.teamScale(256.0), 1e-5f)
    }

    @Test
    fun `team members out of sight glide between updates`() {
        val id = UUID.randomUUID()
        fun member(x: Double) = Team.Member(id, null, ApolloLocation("world", x, 64.0, 0.0), null)
        ApolloOverlay.updateTeam(listOf(member(0.0)), now = 1_000)
        assertEquals(0.0, ApolloOverlay.memberLocation(id, now = 1_500)!!.x)
        ApolloOverlay.updateTeam(listOf(member(10.0)), now = 2_000)
        // halfway through the last update's interval: halfway there
        assertEquals(5.0, ApolloOverlay.memberLocation(id, now = 2_500)!!.x, 1e-9)
        assertEquals(10.0, ApolloOverlay.memberLocation(id, now = 9_000)!!.x, 1e-9)
        ApolloOverlay.updateTeam(emptyList(), now = 3_000)
        assertNull(ApolloOverlay.memberLocation(id, now = 3_000))
    }

    // height limit

    @Test
    fun `override, remove and reset height limits`() {
        check(
            HeightLimit.Override("world", 200, """{"text":"Overworld"}"""),
            OverrideHeightLimitMessage.newBuilder().setWorld("world").setLimit(200).setDisplayNameAdventureJsonLines("""{"text":"Overworld"}""").build(),
        )
        check(HeightLimit.Remove("world"), RemoveHeightLimitMessage.newBuilder().setWorld("world").build())
        check(HeightLimit.Reset, ResetHeightLimitsMessage.getDefaultInstance())
    }

    @Test
    fun `height limit counter shows near the limit`() {
        assertEquals(10, ApolloHeightLimits.blocksLeft(100, 90.0))
        assertEquals(10, ApolloHeightLimits.blocksLeft(100, 90.9))
        assertEquals(0, ApolloHeightLimits.blocksLeft(100, 120.0))
        assertEquals("limit reached", ApolloHeightLimits.status(0))
        assertEquals("1 block left", ApolloHeightLimits.status(1))
        assertEquals("7 blocks left", ApolloHeightLimits.status(7))
        assertEquals(0xFFFF5555.toInt(), ApolloHeightLimits.argb(2))
        assertEquals(0xFFFFD23F.toInt(), ApolloHeightLimits.argb(5))
        assertEquals(0xFF55FF55.toInt(), ApolloHeightLimits.argb(9))
    }

    @Test
    fun `height limit plane sits above the last buildable block and fades out`() {
        assertEquals(200.0, ApolloHeightLimits.planeY(200))
        // stronger the closer the player is to the limit
        assertTrue(ApolloHeightLimits.planeAlpha(0) > ApolloHeightLimits.planeAlpha(5))
        assertTrue(ApolloHeightLimits.planeAlpha(5) > ApolloHeightLimits.planeAlpha(ApolloHeightLimits.WARN_BLOCKS))
        assertEquals(ApolloHeightLimits.planeAlpha(ApolloHeightLimits.WARN_BLOCKS), ApolloHeightLimits.planeAlpha(500))
        // full under the player, gone at the edge of the plane
        assertEquals(1f, ApolloHeightLimits.planeFade(0.0, 0.0))
        assertEquals(0f, ApolloHeightLimits.planeFade(ApolloHeightLimits.PLANE_RADIUS.toDouble(), 0.0))
        assertEquals(0f, ApolloHeightLimits.planeFade(100.0, 100.0))
        assertEquals(0.5f, ApolloHeightLimits.planeFade(0.0, ApolloHeightLimits.PLANE_RADIUS / 2.0), 1e-6f)
    }

    // beams

    @Test
    fun `display beam`() {
        val message = DisplayBeaconBeamMessage.newBuilder().setId("spawn")
            .setColor(Color.newBuilder().setColor(0xFF00FF00.toInt()))
            .setLocation(BlockLocation.newBuilder().setWorld("world").setX(-12).setY(64).setZ(300)).build()
        check(Beam.Display("spawn", "world", -12, 64, 300, 0xFF00FF00.toInt()), message)
        // no colour: the client's default
        val plain = DisplayBeaconBeamMessage.newBuilder().setId("b").setLocation(BlockLocation.newBuilder().setWorld("world")).build()
        check(Beam.Display("b", "world", 0, 0, 0, null), plain)
    }

    @Test
    fun `remove and reset beams`() {
        check(Beam.Remove("spawn"), RemoveBeaconBeamMessage.newBuilder().setId("spawn").build())
        check(Beam.Reset, ResetBeaconBeamsMessage.getDefaultInstance())
    }

    private fun waypoint(name: String, showBeam: Boolean, hidden: Boolean = false) = ServerWaypoint(
        name, "world", 5, 70, -5, 0xFF2040FF.toInt(), preventRemoval = false, hidden = hidden, showBeam = showBeam,
        highlightBlock = true, lineWidth = null, showText = true, showDistance = null, iconScale = null, labelScale = null, textShadow = true,
    )

    @Test
    fun `beams come from the beam module and from waypoints that ask for one`() {
        ApolloWorld.current = "world"
        try {
            val module = listOf(
                Beam.Display("here", "world", 1, 64, 1, 0xFFFF0000.toInt()),
                Beam.Display("default", "", 2, 64, 2, null),
                Beam.Display("elsewhere", "the_nether", 3, 64, 3, 0xFF00FF00.toInt()),
            )
            val waypoints = listOf(waypoint("beam", true), waypoint("plain", false), waypoint("hidden", true, hidden = true))
            assertEquals(
                listOf(
                    ApolloBeams.Shown(1, 64, 1, 0xFFFF0000.toInt()),
                    ApolloBeams.Shown(2, 64, 2, -1),
                    // Lunar Client draws module beams whatever world they name
                    ApolloBeams.Shown(3, 64, 3, 0xFF00FF00.toInt()),
                    ApolloBeams.Shown(5, 70, -5, 0xFF2040FF.toInt()),
                ),
                ApolloBeams.merge(module, waypoints, waypointsShown = true),
            )
            // the server switched waypoints off: their beams go too, the module's stay
            assertEquals(3, ApolloBeams.merge(module, waypoints, waypointsShown = false).size)
            // a flood is capped
            val many = (0 until 1000).map { Beam.Display("b$it", "world", it, 64, 0, null) }
            assertEquals(256, ApolloBeams.merge(many, emptyList(), true).size)
            // Lunar's waypoint-beams setting off: no waypoint beams, while the waypoints themselves stay
            ApolloBeams.waypoints = { waypoints }
            assertEquals(1, ApolloBeams.shown().count { it.x == 5 })
            ApolloBeams.waypointBeams = false
            assertEquals(0, ApolloBeams.shown().count { it.x == 5 })
            ApolloBeams.waypointBeams = true
            ApolloBeams.waypointVisible = { it != "beam" }
            ApolloBeams.tick()
            assertEquals(1, ApolloBeams.shown().count { it.x == 5 })
            ApolloBeams.tick()
            assertEquals(0, ApolloBeams.shown().count { it.x == 5 })
            ApolloBeams.waypointVisible = { true }
            ApolloBeams.tick()
            assertEquals(1, ApolloBeams.shown().count { it.x == 5 })
            // a hidden waypoint that turns its beam on stays beamless
            ApolloBeams.waypointVisible = { it != "beam" }
            ApolloBeams.waypoints = { waypoints.map { if (it.name == "beam") it.copy(showBeam = false) else it } }
            ApolloBeams.tick()
            ApolloBeams.tick()
            ApolloBeams.waypoints = { waypoints }
            assertEquals(0, ApolloBeams.shown().count { it.x == 5 })
        } finally {
            ApolloWorld.current = ""
            ApolloBeams.waypoints = { emptyList() }
            ApolloBeams.waypointVisible = { true }
            ApolloBeams.tick()
            ApolloBeams.waypointBeams = true
        }
    }

    @Test
    fun `Lunar's death waypoint limit settings become one wWaypoints limit`() {
        // nothing sent: the player's own limit
        assertNull(WWaypointsServerRestrictions.deathLimit(null, null))
        // Lunar's defaults: limiting on, three
        assertEquals(3, WWaypointsServerRestrictions.deathLimit(true, null))
        assertEquals(3, WWaypointsServerRestrictions.deathLimit(null, 3))
        assertEquals(12, WWaypointsServerRestrictions.deathLimit(null, 12))
        // limiting off: back to the player's limit, whatever the maximum
        assertNull(WWaypointsServerRestrictions.deathLimit(false, 12))
    }

    // packet enrichment

    private val time = 1_700_000_000_123L
    private val packetInfo = PacketInfo.newBuilder().setInstantiationTime(Timestamp.newBuilder().setSeconds(1_700_000_000).setNanos(123_000_000)).build()
    private val self = ApolloEnrichment.PlayerState(owner, "world", 1.5, 64.0, -2.25, 90f, -15f, sneaking = true, sprinting = false, jumping = true, forward = 1f, strafe = -0.5f)
    private val selfInfo = PlayerInfo.newBuilder().setPlayerUuid(uuid(owner))
        .setLocation(PlayerLocation.newBuilder().setLocation(Location.newBuilder().setWorld("world").setX(1.5).setY(64.0).setZ(-2.25)).setYaw(90f).setPitch(-15f))
        .setSneaking(true).setJumping(true).setForwardSpeed(1f).setStrafeSpeed(-0.5f).build()

    private fun <T : Message> parses(expected: T, bytes: ByteArray, json: ByteArray) {
        val type = expected.javaClass
        assertEquals(expected, Any.parseFrom(bytes).unpack(type))
        val any = Any.newBuilder()
        JsonFormat.parser().usingTypeRegistry(enrichmentTypes).merge(json.toString(Charsets.UTF_8), any)
        assertEquals(expected, any.build().unpack(type))
    }

    @Test
    fun `player attack parses with the generated classes`() {
        val target = self.copy(uuid = UUID(-1L, Long.MIN_VALUE), sneaking = false, jumping = false, forward = 0f, strafe = 0f)
        val targetInfo = selfInfo.toBuilder().setPlayerUuid(uuid(target.uuid)).setSneaking(false).setJumping(false).setForwardSpeed(0f).setStrafeSpeed(0f).build()
        val expected = PlayerAttackMessage.newBuilder().setPacketInfo(packetInfo).setTargetInfo(targetInfo).setAttackerInfo(selfInfo).setDistance(2.75).build()
        parses(expected, ApolloEnrichment.attack(time, target, self, 2.75, false), ApolloEnrichment.attack(time, target, self, 2.75, true))
    }

    @Test
    fun `chat and inventory open and close parse with the generated classes`() {
        parses(PlayerChatOpenMessage.newBuilder().setPlayerInfo(selfInfo).setPacketInfo(packetInfo).build(),
            ApolloEnrichment.screen(Kind.CHAT_OPEN, time, self, false), ApolloEnrichment.screen(Kind.CHAT_OPEN, time, self, true))
        parses(PlayerChatCloseMessage.newBuilder().setPlayerInfo(selfInfo).setPacketInfo(packetInfo).build(),
            ApolloEnrichment.screen(Kind.CHAT_CLOSE, time, self, false), ApolloEnrichment.screen(Kind.CHAT_CLOSE, time, self, true))
        parses(PlayerInventoryOpenMessage.newBuilder().setPlayerInfo(selfInfo).setPacketInfo(packetInfo).build(),
            ApolloEnrichment.screen(Kind.INVENTORY_OPEN, time, self, false), ApolloEnrichment.screen(Kind.INVENTORY_OPEN, time, self, true))
        parses(PlayerInventoryCloseMessage.newBuilder().setPlayerInfo(selfInfo).setPacketInfo(packetInfo).build(),
            ApolloEnrichment.screen(Kind.INVENTORY_CLOSE, time, self, false), ApolloEnrichment.screen(Kind.INVENTORY_CLOSE, time, self, true))
    }

    @Test
    fun `use item parses with the generated classes`() {
        for (mainHand in listOf(true, false)) {
            parses(PlayerUseItemMessage.newBuilder().setPacketInfo(packetInfo).setPlayerInfo(selfInfo).setMainHand(mainHand).build(),
                ApolloEnrichment.useItem(time, self, mainHand, false), ApolloEnrichment.useItem(time, self, mainHand, true))
        }
    }

    @Test
    fun `use bucket parses with the generated classes`() {
        val block = ApolloEnrichment.Hit.Block("world", 3.5, 63.0, -1.5, 3, 62, -2, 1)
        val blockHit = RayTraceResult.newBuilder().setBlock(
            BlockHit.newBuilder().setHitLocation(Location.newBuilder().setWorld("world").setX(3.5).setY(63.0).setZ(-1.5))
                .setBlockLocation(BlockLocation.newBuilder().setWorld("world").setX(3).setY(62).setZ(-2)).setDirection(Direction.DIRECTION_UP),
        ).build()
        val missHit = RayTraceResult.newBuilder().setMiss(Miss.getDefaultInstance()).build()
        for ((hit, proto) in listOf(block to blockHit, ApolloEnrichment.Hit.Miss to missHit)) {
            parses(PlayerUseItemBucketMessage.newBuilder().setPacketInfo(packetInfo).setPlayerInfo(selfInfo).setRayTraceResult(proto).build(),
                ApolloEnrichment.useBucket(time, self, hit, false), ApolloEnrichment.useBucket(time, self, hit, true))
        }
    }

    @Test
    fun `the server switches each enrichment message on and off`() {
        val on = ApolloEnrichment.enabled(emptySet(), true, mapOf("player-attack.send-packet" to JsonPrimitive(true), "player-chat-open.send-packet" to JsonPrimitive(true)))
        assertEquals(setOf(Kind.ATTACK, Kind.CHAT_OPEN), on)
        // later updates merge; unrelated or malformed options change nothing
        val merged = ApolloEnrichment.enabled(on, true, mapOf("player-attack.send-packet" to JsonPrimitive(false), "player-attack.fire-apollo-event" to JsonPrimitive(true), "player-use-item.send-packet" to JsonPrimitive("yes")))
        assertEquals(setOf(Kind.CHAT_OPEN), merged)
        assertEquals(emptySet<Kind>(), ApolloEnrichment.enabled(merged, false, emptyMap()))
    }
}
