package org.polyfrost.polyplus.client.gui.screens.settings

import androidx.compose.runtime.SnapshotMutationPolicy

internal interface RowPolicy<T> : SnapshotMutationPolicy<T> {
    /** Makes [shown] act on the options behind [newest], which looks the same */
    fun follow(shown: T, newest: T)
}
