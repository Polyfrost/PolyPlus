@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Visualizer
import org.polyfrost.oneconfig.api.config.v1.annotations.Option
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPages
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellIcon

@Option(display = NotificationLookVisualizer::class)
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class NotificationLookOption(
    val title: String,
    val description: String = "",
    val category: String = "General",
    val subcategory: String = "General",
)

class NotificationLookVisualizer : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        val page = OneConfigPages.byId(NOTIFICATIONS_PAGE) ?: return
        val theme = PolyTheme.current
        Row(
            Modifier.control("Notifications", { OneConfigUI.open(page) }, indication = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Notifications", color = theme.textColorSecondary, style = theme.typography.body)
            ShellIcon("chevron-right", theme.textColorSecondary, 16.dp)
        }
    }

    private companion object {
        const val NOTIFICATIONS_PAGE = "oneconfig:notifications"
    }
}
