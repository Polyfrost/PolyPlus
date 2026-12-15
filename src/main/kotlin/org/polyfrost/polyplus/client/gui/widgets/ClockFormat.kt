package org.polyfrost.polyplus.client.gui.widgets

enum class ClockFormat(private val label: String) {
    AUTOMATIC("Automatic"),
    TWELVE_HOUR("12-hour"),
    TWENTY_FOUR_HOUR("24-hour");

    override fun toString(): String = label
}
