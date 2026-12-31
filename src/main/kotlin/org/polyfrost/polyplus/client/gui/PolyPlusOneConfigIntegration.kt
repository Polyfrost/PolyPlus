@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import net.minecraft.client.gui.screens.TitleScreen
import org.polyfrost.oneconfig.api.ui.v1.ChangelogSources
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.oneconfig.api.ui.v1.ModCardIcons
import org.polyfrost.oneconfig.api.ui.v1.ModSortModes
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.design.ui.components.ProvidePopupSounds
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPage
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPages
import org.polyfrost.oneconfig.api.ui.v1.page.PageGroup
import org.polyfrost.oneconfig.api.ui.v1.page.PageText
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.internal.ui.api.ConfigRegistry
import org.polyfrost.oneconfig.internal.ui.screens.ConfigScreen
import org.polyfrost.polyplus.client.features.DefaultModOrder
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsMemory
import org.polyfrost.polyplus.client.utils.ClientPlatform

object PolyPlusOneConfigIntegration {
    private const val MODS_PAGE = "oneconfig:mods"
    private const val BRAND_LOGO = "assets/polyplus/brand/oneclient.svg"
    private const val BRAND_ICON = "/assets/polyplus/mainmenu/logo.svg"
    private const val MOD_ICONS = "assets/polyplus/modicons/"
    private const val SETTINGS_GROUP_ORDER = 400
    private const val ACCOUNT_GROUP_ORDER = 500

    private val modIcons = setOf(
        "betterhurtcam", "betternightvision", "betterscreens", "blur", "confirmdisconnect", "countdown", "crosshairtweaks",
        "custom-block-highlight", "droppeditemtweaks", "fastquit", "fovchanger", "freelook", "gammautils", "hotwire",
        "itemphysiclite", "lambdynlights", "lootbeams", "mountopacity", "numericalenchantments", "overlaytweaks", "polydium",
        "rendertweaks", "sciophobia", "scrolltweaks", "shaketweaks", "shieldstatus", "simplenickhider", "smoothskies", "tipper",
        "tooltipscroll", "waveycapes", "zoomify",
    )

    // Groups are matched by id. These two are newer than the OneConfig we compile against. They are PageGroup.ACCOUNT,
    // opened from the player head, and PageGroup.SETTINGS.
    private val accountGroup = PageGroup.create(
        "oneconfig:account",
        PageText.translatable("polyplus.pagegroup.oneclient", "OneClient"),
        ACCOUNT_GROUP_ORDER,
    )

    private val settingsGroup = PageGroup.create(
        "oneconfig:settings",
        PageText.translatable("polyplus.pagegroup.oneclient", "OneClient"),
        SETTINGS_GROUP_ORDER,
    )

    private val wardrobePage = object : OneConfigPage(
        "polyplus:wardrobe",
        PageText.translatable("polyplus.page.wardrobe", "Wardrobe"),
        "assets/polyplus/ico/hanger.svg",
        accountGroup,
    ) {
        @Composable
        override fun Content() = ProvidePopupSounds(false) { PolyPlusCosmeticsScreen() }
    }

    internal class SettingsPage(val slug: String, val name: String, icon: String, override val order: Int, private val shows: String = slug) :
        OneConfigPage(settingsPageId(slug), PageText.translatable("polyplus.page.oneclient.$slug", name), icon, settingsGroup) {
        // a page that was merged into another keeps opening, for anything that still opens it by id
        override val showInSidebar: Boolean get() = shows == slug

        @Composable
        override fun Content() {
            val revision = ConfigRegistry.revision
            val tree = remember(revision) { OneClientSettingsLayout.tree(shows) }
            if (tree != null) key(tree) { ConfigScreen(tree, pageKey = settingsPageId(shows)) }
        }
    }

    internal fun settingsPageId(slug: String) = "polyplus:oneclient/$slug"

    // OneConfig's own pages of Settings sit at 200 and 250
    private val generalPage = SettingsPage("general", "General", "settings", 100)

    private val mainMenuPage = SettingsPage("mainmenu", "Main Menu", "layers", 300)

    private val settingsPages = listOf(
        generalPage,
        mainMenuPage,
        SettingsPage("pause", "Pause Screen", SOCIAL_ASSETS + "pause-circle.svg", 400),
        SettingsPage("servers", "Servers", SOCIAL_ASSETS + "globe-01.svg", 450),
        SettingsPage("party", "Party", SOCIAL_ASSETS + "users-01.svg", 500),
        SettingsPage("voice", "Voice", SOCIAL_ASSETS + "microphone-01.svg", 600),
        SettingsPage("cosmetics", "Cosmetics", "assets/polyplus/ico/hanger.svg", 700),
        SettingsPage("privacy", "Privacy", "lock", 800),
        SettingsPage("lobby", "Lobby", SOCIAL_ASSETS + "minecraft-block.svg", 900, shows = "mainmenu"),
        SettingsPage("screens", "Screens", "cog", 900, shows = "mainmenu"),
    )

    /** The pages of OneClient's settings, which its own options screen lists too */
    internal fun shownSettingsPages(): List<SettingsPage> = settingsPages.filter { it.showInSidebar }

    fun register() {
        if (OneConfigPages.byId(wardrobePage.id) == null) OneConfigPages.register(wardrobePage)
        settingsPages.forEach { OneConfigPages.registerIfAbsent(it) }
        OneClientSettingsLayout.initialize()
        ModCardIcons.register { modId, defaultIcon -> modCardIcon(modId, defaultIcon) }
        ModSortModes.register(DefaultModOrder.recommendedMode)
        ChangelogSources.register(ModpackChangelog)
        PolyTheme.overrideLogo(BRAND_LOGO)
        // Newer than the OneConfig we compile against; it brands the HUD editor's centre mark
        val _ = runCatching {
            PolyTheme::class.java.getMethod("overrideBrandIcon", String::class.java).invoke(null, BRAND_ICON)
        }
    }

    @JvmStatic
    fun openCosmetics() = OneConfigUI.open(wardrobePage)

    fun openCosmeticsFromKeybind() {
        val screen = ClientPlatform.currentScreen()
        if (screen is PolyPlusLobbyScreen) {
            screen.showPage(LobbyPage.Wardrobe)
        } else if (screen == null || screen is TitleScreen || MainMenuReplacement.isMenu(screen)) {
            openCosmetics()
        }
    }

    @JvmStatic
    fun openMods() = OneConfigUI.open(MODS_PAGE)

    @JvmStatic
    fun openSettings() = OneConfigUI.open()

    @JvmStatic
    fun openOneClientSettings() = openReturning { OneConfigUI.open(generalPage) }

    @JvmStatic
    fun openScreensSettings() = openReturning { OneConfigUI.open(mainMenuPage) }

    fun openSettingsReturning() = openReturning { OneConfigUI.open() }

    private fun openReturning(open: () -> Unit) {
        val host = ClientPlatform.currentScreen()?.takeUnless { OneConfigUI.isOneConfigScreen(it) }
        SettingsMemory.openReturningTo(host, open)
    }

    private fun modCardIcon(modId: String, defaultIcon: String?): String? {
        val id = when (val base = modId.replaceFirst(Regex("(v\\d+)?\\.(json|toml)$"), "")) {
            "fullbright", "polyfullbright" -> "gammautils"
            "legacy_waveycapes" -> "waveycapes"
            "tntcountdown" -> "countdown"
            "itemphysicliteconfig.mixins", "oitemphysic" -> "itemphysiclite"
            "hypixelautotip" -> "tipper"
            "lootbeams-oneconfig" -> "lootbeams"
            else -> base
        }
        if (id.startsWith("polyplus")) return MOD_ICONS + "polyplus.svg"
        return if (id in modIcons) "$MOD_ICONS$id.svg" else defaultIcon
    }
}
