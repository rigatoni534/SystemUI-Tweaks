package local.rigatoni.tweaks

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

internal sealed interface Option
internal data class Toggle(val key: String, val title: String, val summary: String? = null) : Option
internal data class Slide(val key: String, val title: String, val unit: String = "") : Option
internal data class Pick(val key: String, val title: String, val names: List<String>, val swatches: List<List<Int>>) : Option
internal data class Field(val key: String, val title: String, val hint: String) : Option

internal class Group(val title: String, val options: List<Option>)
internal class Page(val title: String, val label: String, val icon: ImageVector, val groups: List<Group>)

private val accentNames = listOf("System", "Lavender", "Blue", "Green", "Pink", "Orange", "Coral")
private val accentSwatches = Config.ACCENTS.map { listOf(if (it == 0) 0xFFDBE2FF.toInt() else it) }

/** Controls that only work through the fabricated size overlay are hidden on Android 15+. */
private fun overlayOnly(option: Option): Option? =
    if (Config.supportsSizeOverlays()) option else null

private fun overlayOnlyGroup(title: String, options: List<Option>): Group? =
    if (Config.supportsSizeOverlays()) Group(title, options) else null

internal val pages = listOf(
    Page("Status bar", "Status", Icons.Rounded.SignalCellularAlt, listOf(
        Group("Clock", listOfNotNull(
            overlayOnly(Slide("clock", "Clock size", " sp")),
            Toggle("seconds", "Show seconds"),
            Toggle("clockDate", "Show the date next to the clock"),
            Toggle("hideClock", "Hide the clock"),
        )),
        Group("Battery", listOf(
            Toggle("pill", "Android 16 battery"),
            Toggle("number", "Percentage inside the battery"),
            Pick("chargeColor", "Charging color", listOf("Green", "Blue", "Purple", "Pink", "Orange"), Config.CHARGE_COLORS.map { listOf(it) }),
            Toggle("aura", "Aura when plugging in"),
            Pick("auraStyle", "Aura style", listOf("Prism", "Matcha", "Grape", "Bubblegum", "Gold", "Ice"), Config.AURAS.map { it.toList() }),
        )),
        Group("Icons", listOf(
            Toggle("icons", "Android 16 style icons"),
            Toggle("font", "Android 16 font", "Google Sans Flex in the status bar and shade"),
            Toggle("hideNotifIcons", "Hide notification icons"),
            Toggle("hideAlarm", "Hide the alarm icon"),
            Toggle("hideBluetooth", "Hide the Bluetooth icon"),
            Toggle("hideVpn", "Hide the VPN icon"),
        )),
        Group("Layout", listOfNotNull(
            overlayOnly(Slide("height", "Height", " dp")),
            Slide("scale", if (Config.supportsSizeOverlays()) "Icon size" else "Battery pill size", "%"),
            overlayOnly(Slide("gap", "Gap between icons", " dp")),
            overlayOnly(Slide("padding", "Left padding", " dp")),
            overlayOnly(Slide("edge", "Battery distance from edge", " dp")),
        )),
        Group("Gestures", listOf(
            Toggle("doubleTapSleep", "Double tap to sleep", "Double tap the status bar to turn the screen off"),
        )),
    )),
    Page("Shade", "Shade", Icons.Rounded.Widgets, listOfNotNull(
        Group("Quick Settings", listOfNotNull(
            Pick("tileColor", "Active tile color", accentNames, accentSwatches),
            Slide("tileRadius", "Tile corner radius", " dp"),
            overlayOnly(Slide("qsColumns", "Columns")),
            Toggle("rightPullQs", "Quick Settings only from a right pull"),
            Toggle("hideTileLabels", "Hide tile labels"),
            Toggle("noTileAnim", "Disable tile animations"),
        )),
        Group("Panel", listOf(
            Slide("shadeOpacity", "Background opacity", "%"),
            Field("carrierName", "Carrier name", "Leave empty for default"),
            Toggle("hideQsDate", "Hide the date"),
            Toggle("hideBrightness", "Hide the brightness slider"),
            Slide("brightnessHeight", "Brightness slider thickness", "%"),
            Toggle("hideQsFooter", "Hide the bottom buttons", "Edit, power and settings"),
        )),
        overlayOnlyGroup("Notifications", listOf(
            Slide("notifRadius", "Notification corner radius", " dp"),
            Slide("headsUpTime", "Heads-up popup time", " s"),
        )),
    )),
    Page("Lock screen", "Lock", Icons.Rounded.Lock, listOf(
        Group("Clock", listOf(
            Pick("lockClockColor", "Clock color", accentNames, accentSwatches),
            Toggle("lockClockFont", "Google Sans Flex clock"),
            Slide("keyguardClockSize", "Clock size", "%"),
            Toggle("hideSmartspace", "Hide the date"),
        )),
        Group("Everything else", listOf(
            Field("lockMessage", "Lock screen message", "if found, return to..."),
            Toggle("hideLockIcon", "Hide the lock icon"),
            Toggle("hideShortcuts", "Hide the corner shortcuts"),
            Toggle("hideKeyguardStatusBar", "Hide the status bar"),
        )),
    )),
    Page("Settings app", "Settings", Icons.Rounded.Settings, listOf(
        Group("Look", listOf(
            Toggle("settingsFont", "Google Sans Flex", "All text in the Settings app"),
            Field("settingsTitle", "Homepage title", "Settings"),
        )),
        Group("Homepage", listOf(
            Toggle("hideSearch", "Hide the search bar"),
            Toggle("hideSuggestions", "Hide suggestions"),
        )),
    )),
    Page("More", "More", Icons.Rounded.MoreHoriz, listOf(
        Group("System", listOf(
            Toggle("powerTorch", "Double press power for flashlight", "Replaces the camera shortcut"),
            Toggle("hidePill", "Hide the gesture bar"),
            Slide("animSpeed", "SystemUI animation duration", "%"),
        )),
    )),
)
