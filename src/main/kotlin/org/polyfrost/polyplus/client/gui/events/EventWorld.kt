@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.Chip
import org.polyfrost.oneconfig.api.ui.v1.components.ProgressBar
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.events.theme
import org.polyfrost.polyplus.client.gui.lobbyshell.BackButton
import org.polyfrost.polyplus.client.gui.lobbyshell.pageTitleStyle
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus

private const val TAG_TICK_MS = 30_000L
private val TAG_LIFT = 4.dp
private val TITLE_MAX = 260.dp

@Composable
internal fun WorldHeader(event: PlayerEvent, events: List<PlayerEvent>, now: Instant, onBack: () -> Unit, onPick: (Int) -> Unit) {
    val theme = OneConfigTheme.current
    val total = event.slots.size
    val claimed = event.slots.count { it.statusAt(now) == SlotStatus.Claimed }
    Row(
        Modifier.height(54.dp).panel(16.dp).padding(start = 8.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BackButton(onBack)
        Text(event.name, Modifier.widthIn(max = TITLE_MAX), style = pageTitleStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        if (events.size > 1) {
            Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                events.forEach { option -> Chip(option.name, option.id == event.id, { onPick(option.id) }) }
            }
        }
        Text("$claimed of $total opened", color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
        ProgressBar(if (total == 0) 0f else claimed.toFloat() / total, Modifier.width(96.dp))
        Text("Ends in ${span(now, event.endsAt)}", color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
    }
}
