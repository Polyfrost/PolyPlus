@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogButtonLayout
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS

internal fun memberCount(count: Int): String = if (count == 1) "1 member" else "$count members"

@Composable
internal fun GroupMembersDialog(members: List<SocialPerson>, self: String, onDismiss: () -> Unit) {
    val sorted = members.sortedWith(
        compareByDescending<SocialPerson> { it.id == self }
            .thenByDescending { it.online }
            .thenBy { it.name.lowercase() },
    )
    ModalDialog(
        onDismiss,
        title = { DialogTitle("Members · ${members.size}") },
        buttonLayout = DialogButtonLayout.Fill,
        buttons = {
            TextButton(text = "Done", icon = SOCIAL_ASSETS + "x-close.svg", onClick = onDismiss, modifier = Modifier.weight(1f), style = ControlStyle.Primary, size = ControlSize.Large)
        },
    ) {
        val scroll = rememberScrollState()
        ScrollContainer(scroll, Modifier.fillMaxWidth().heightIn(max = 280.dp), scrollbar = false) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                sorted.forEach { person -> MemberRow(person, person.id == self) }
            }
        }
    }
}

@Composable
private fun MemberRow(person: SocialPerson, you: Boolean) {
    val theme = PolyTheme.current
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PersonHead(person, 30.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (you) "${person.name} (you)" else person.name, style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            if (!you && person.presenceKnown) {
                Text(person.status, color = theme.mutedText, style = theme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        }
    }
}
