package com.joshuaglenlee.toolkit.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.ui.graphics.vector.ImageVector

object ToolKitRoutes {
    const val HOME = "home"
    const val UNIT_CONVERTER = "unit_converter"
    const val COMPASS = "compass"
    const val LEVEL = "level"
    const val RULER = "ruler"
    const val PROTRACTOR = "protractor"
    const val VIBOMETER = "vibometer"
    const val MAG_DETECTOR = "mag_detector"
    const val ALTIMETER = "altimeter"
    const val TRACKER = "tracker"
    const val HR_MONITOR = "hr_monitor"
    const val DECIBEL_METER = "decibel_meter"
    const val ILLUMINOMETER = "illuminometer"
}

enum class ToolCategory(val label: String) {
    ALL("All"),
    COMPUTE("Measure & Math"),
    ORIENTATION("Orientation"),
    ENVIRONMENT("Environment"),
    LOCATION_HEALTH("GPS & Health")
}

data class ToolDescriptor(
    val route: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val category: ToolCategory,
    val icon: ImageVector
)

val AllToolDescriptors: List<ToolDescriptor> = listOf(
    ToolDescriptor(
        route = ToolKitRoutes.UNIT_CONVERTER,
        title = "Unit Converter",
        subtitle = "24 offline categories & 170+ units",
        badge = "OFFLINE",
        category = ToolCategory.COMPUTE,
        icon = Icons.AutoMirrored.Filled.CompareArrows
    ),
    ToolDescriptor(
        route = ToolKitRoutes.COMPASS,
        title = "Compass",
        subtitle = "True & magnetic north, 5 dial styles",
        badge = "5 STYLES",
        category = ToolCategory.ORIENTATION,
        icon = Icons.Filled.Explore
    ),
    ToolDescriptor(
        route = ToolKitRoutes.LEVEL,
        title = "Level",
        subtitle = "Dual-axis horizontal & vertical plumb",
        badge = "2-AXIS",
        category = ToolCategory.ORIENTATION,
        icon = Icons.Filled.ScreenRotation
    ),
    ToolDescriptor(
        route = ToolKitRoutes.RULER,
        title = "Ruler",
        subtitle = "Edge, caliper, area & diameter modes",
        badge = "4 MODES",
        category = ToolCategory.COMPUTE,
        icon = Icons.Filled.Straighten
    ),
    ToolDescriptor(
        route = ToolKitRoutes.PROTRACTOR,
        title = "Protractor",
        subtitle = "180°, 360°, tilt slope & camera sight",
        badge = "MULTI",
        category = ToolCategory.COMPUTE,
        icon = Icons.Filled.Architecture
    ),
    ToolDescriptor(
        route = ToolKitRoutes.VIBOMETER,
        title = "Vibometer",
        subtitle = "Real-time X, Y, Z vibration waveform",
        badge = "XYZ",
        category = ToolCategory.ORIENTATION,
        icon = Icons.Filled.Vibration
    ),
    ToolDescriptor(
        route = ToolKitRoutes.MAG_DETECTOR,
        title = "Mag Detector",
        subtitle = "Magnetic flux µT & metal proximity",
        badge = "µT EMF",
        category = ToolCategory.ENVIRONMENT,
        icon = Icons.Filled.Sensors
    ),
    ToolDescriptor(
        route = ToolKitRoutes.ALTIMETER,
        title = "Altimeter",
        subtitle = "GPS elevation & barometric pressure",
        badge = "GPS ALT",
        category = ToolCategory.LOCATION_HEALTH,
        icon = Icons.Filled.Landscape
    ),
    ToolDescriptor(
        route = ToolKitRoutes.TRACKER,
        title = "Tracker",
        subtitle = "Record & save GPS routes locally",
        badge = "GPS LOG",
        category = ToolCategory.LOCATION_HEALTH,
        icon = Icons.Filled.Route
    ),
    ToolDescriptor(
        route = ToolKitRoutes.HR_MONITOR,
        title = "H.R Monitor",
        subtitle = "Camera PPG, sensor & tap BPM logs",
        badge = "BPM LOG",
        category = ToolCategory.LOCATION_HEALTH,
        icon = Icons.Filled.Favorite
    ),
    ToolDescriptor(
        route = ToolKitRoutes.DECIBEL_METER,
        title = "Decibel Meter",
        subtitle = "Live acoustic dB SPL gauge & stats",
        badge = "AUDIO",
        category = ToolCategory.ENVIRONMENT,
        icon = Icons.Filled.GraphicEq
    ),
    ToolDescriptor(
        route = ToolKitRoutes.ILLUMINOMETER,
        title = "Illuminometer",
        subtitle = "Ambient Lux, foot-candles & EV100",
        badge = "LUX",
        category = ToolCategory.ENVIRONMENT,
        icon = Icons.Filled.LightMode
    )
)
