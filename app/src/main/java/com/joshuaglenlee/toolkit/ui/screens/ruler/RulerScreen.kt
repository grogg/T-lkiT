package com.joshuaglenlee.toolkit.ui.screens.ruler

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import com.joshuaglenlee.toolkit.ui.components.InstrumentCard
import com.joshuaglenlee.toolkit.ui.components.MetricStatTile
import com.joshuaglenlee.toolkit.ui.components.ToolInstrumentScaffold
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

enum class RulerMode(val label: String) {
    EDGE("Edge"),
    CALIPER("Caliper"),
    AREA("2D Area"),
    CIRCLE("Diameter")
}

@Composable
fun RulerScreen(
    repository: ToolKitRepository,
    onNavigateBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val metrics = LocalResources.current.displayMetrics
    val savedScaleFactor by repository.rulerScaleFactor.collectAsState(initial = 1.0f)
    var scaleFactor by remember(savedScaleFactor) { mutableFloatStateOf(savedScaleFactor) }

    val pxPerMmY = (metrics.ydpi / 25.4f) * scaleFactor
    val pxPerMmX = (metrics.xdpi / 25.4f) * scaleFactor

    var mode by remember { mutableStateOf(RulerMode.EDGE) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

    var edgeLineY by remember { mutableFloatStateOf(pxPerMmY * 35f) }
    var caliperTopY by remember { mutableFloatStateOf(pxPerMmY * 15f) }
    var caliperBottomY by remember { mutableFloatStateOf(pxPerMmY * 55f) }
    var boxWidthPx by remember { mutableFloatStateOf(pxPerMmX * 40f) }
    var boxHeightPx by remember { mutableFloatStateOf(pxPerMmY * 45f) }
    var circleRadiusPx by remember { mutableFloatStateOf(pxPerMmX * 15f) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val tickColor = MaterialTheme.colorScheme.onSurface
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val textMeasurer = rememberTextMeasurer()

    val metricLabelStyle = remember(primaryColor) { TextStyle(color = primaryColor, fontSize = 11.sp) }
    val imperialLabelStyle = remember(secondaryColor) { TextStyle(color = secondaryColor, fontSize = 11.sp) }
    val diagonalDash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) }

    ToolInstrumentScaffold(
        title = "Ruler",
        subtitle = "SCALE ${(scaleFactor * 100).roundToInt()}% • ${metrics.ydpi.roundToInt()} DPI",
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(
                onClick = { showCalibrationDialog = true },
                modifier = Modifier.testTag("ruler_calibrate_button")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = "Calibrate ruler scale")
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RulerMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (mode) {
            RulerMode.EDGE -> {
                val mm = (edgeLineY / pxPerMmY).coerceAtLeast(0f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatTile(label = "Millimeters", value = String.format(Locale.US, "%.1f", mm), modifier = Modifier.weight(1f), unit = "mm", accent = primaryColor)
                    MetricStatTile(label = "Centimeters", value = String.format(Locale.US, "%.2f", mm / 10f), modifier = Modifier.weight(1f), unit = "cm", accent = secondaryColor)
                    MetricStatTile(label = "Inches", value = String.format(Locale.US, "%.3f", mm / 25.4f), modifier = Modifier.weight(1f), unit = "in", accent = tertiaryColor)
                }
            }
            RulerMode.CALIPER -> {
                val mm = abs(caliperBottomY - caliperTopY) / pxPerMmY
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatTile(label = "Span (mm)", value = String.format(Locale.US, "%.1f", mm), modifier = Modifier.weight(1f), unit = "mm", accent = primaryColor)
                    MetricStatTile(label = "Span (cm)", value = String.format(Locale.US, "%.2f", mm / 10f), modifier = Modifier.weight(1f), unit = "cm", accent = secondaryColor)
                    MetricStatTile(label = "Span (in)", value = String.format(Locale.US, "%.3f", mm / 25.4f), modifier = Modifier.weight(1f), unit = "in", accent = tertiaryColor)
                }
            }
            RulerMode.AREA -> {
                val wMm = boxWidthPx / pxPerMmX
                val hMm = boxHeightPx / pxPerMmY
                val diagMm = hypot(wMm, hMm)
                val areaCm2 = (wMm * hMm) / 100f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatTile(label = "W × H", value = String.format(Locale.US, "%.0f×%.0f", wMm, hMm), modifier = Modifier.weight(1f), unit = "mm", accent = primaryColor)
                    MetricStatTile(label = "Diagonal", value = String.format(Locale.US, "%.1f", diagMm), modifier = Modifier.weight(1f), unit = "mm", accent = secondaryColor)
                    MetricStatTile(label = "Area", value = String.format(Locale.US, "%.1f", areaCm2), modifier = Modifier.weight(1f), unit = "cm²", accent = tertiaryColor)
                }
            }
            RulerMode.CIRCLE -> {
                val avgPxPerMm = (pxPerMmX + pxPerMmY) / 2f
                val diaMm = (circleRadiusPx * 2f) / avgPxPerMm
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatTile(label = "Diameter", value = String.format(Locale.US, "%.1f", diaMm), modifier = Modifier.weight(1f), unit = "mm", accent = primaryColor)
                    MetricStatTile(label = "Radius", value = String.format(Locale.US, "%.1f", diaMm / 2f), modifier = Modifier.weight(1f), unit = "mm", accent = secondaryColor)
                    MetricStatTile(label = "Diameter", value = String.format(Locale.US, "%.3f", diaMm / 25.4f), modifier = Modifier.weight(1f), unit = "in", accent = tertiaryColor)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        InstrumentCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val maxW = constraints.maxWidth.toFloat()
                val maxH = constraints.maxHeight.toFloat()

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("ruler_canvas")
                        .pointerInput(mode, maxW, maxH) {
                            var activeCaliperTarget = 0
                            detectDragGestures(
                                onDragStart = { start ->
                                    if (mode == RulerMode.CALIPER) {
                                        activeCaliperTarget =
                                            if (abs(start.y - caliperTopY) < abs(start.y - caliperBottomY)) 0 else 1
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    when (mode) {
                                        RulerMode.EDGE -> {
                                            edgeLineY = (edgeLineY + dragAmount.y).coerceIn(0f, maxH)
                                        }
                                        RulerMode.CALIPER -> {
                                            if (activeCaliperTarget == 0) {
                                                caliperTopY = (caliperTopY + dragAmount.y).coerceIn(0f, maxH)
                                            } else {
                                                caliperBottomY = (caliperBottomY + dragAmount.y).coerceIn(0f, maxH)
                                            }
                                        }
                                        RulerMode.AREA -> {
                                            boxWidthPx = (boxWidthPx + dragAmount.x).coerceIn(30f, maxW - 24f)
                                            boxHeightPx = (boxHeightPx + dragAmount.y).coerceIn(30f, maxH - 24f)
                                        }
                                        RulerMode.CIRCLE -> {
                                            val center = Offset(maxW / 2f, maxH / 2f)
                                            val dist = hypot(change.position.x - center.x, change.position.y - center.y)
                                            circleRadiusPx = dist.coerceIn(12f, min(maxW, maxH) / 2f - 12f)
                                        }
                                    }
                                }
                            )
                        }
                ) {
                    val step10mm = pxPerMmX * 10f
                    var gx = 0f
                    while (gx <= size.width) {
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                        gx += step10mm
                    }
                    var gy = 0f
                    while (gy <= size.height) {
                        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        gy += pxPerMmY * 10f
                    }

                    drawMetricScale(
                        height = size.height,
                        pxPerMm = pxPerMmY,
                        tickColor = tickColor,
                        accentColor = primaryColor,
                        textMeasurer = textMeasurer,
                        labelStyle = metricLabelStyle
                    )

                    drawImperialScale(
                        width = size.width,
                        height = size.height,
                        pxPerInch = pxPerMmY * 25.4f,
                        tickColor = tickColor,
                        accentColor = secondaryColor,
                        textMeasurer = textMeasurer,
                        labelStyle = imperialLabelStyle
                    )

                    when (mode) {
                        RulerMode.EDGE -> {
                            val y = edgeLineY.coerceIn(0f, size.height)
                            drawLine(
                                color = secondaryColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 2.5.dp.toPx()
                            )
                            drawCircle(
                                color = secondaryColor,
                                radius = 10.dp.toPx(),
                                center = Offset(size.width / 2f, y)
                            )
                        }
                        RulerMode.CALIPER -> {
                            val y1 = caliperTopY.coerceIn(0f, size.height)
                            val y2 = caliperBottomY.coerceIn(0f, size.height)
                            drawRect(
                                color = primaryColor.copy(alpha = 0.14f),
                                topLeft = Offset(48.dp.toPx(), min(y1, y2)),
                                size = Size(size.width - 96.dp.toPx(), abs(y2 - y1))
                            )
                            drawLine(primaryColor, Offset(0f, y1), Offset(size.width, y1), strokeWidth = 2.5.dp.toPx())
                            drawCircle(primaryColor, radius = 9.dp.toPx(), center = Offset(size.width / 2f, y1))
                            drawLine(secondaryColor, Offset(0f, y2), Offset(size.width, y2), strokeWidth = 2.5.dp.toPx())
                            drawCircle(secondaryColor, radius = 9.dp.toPx(), center = Offset(size.width / 2f, y2))
                        }
                        RulerMode.AREA -> {
                            val left = 52.dp.toPx()
                            val top = 16.dp.toPx()
                            val w = boxWidthPx.coerceIn(30f, size.width - left - 16f)
                            val h = boxHeightPx.coerceIn(30f, size.height - top - 16f)
                            drawRect(
                                color = primaryColor.copy(alpha = 0.16f),
                                topLeft = Offset(left, top),
                                size = Size(w, h)
                            )
                            drawRect(
                                color = primaryColor,
                                topLeft = Offset(left, top),
                                size = Size(w, h),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawLine(
                                color = secondaryColor,
                                start = Offset(left, top),
                                end = Offset(left + w, top + h),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = diagonalDash
                            )
                            drawCircle(
                                color = secondaryColor,
                                radius = 11.dp.toPx(),
                                center = Offset(left + w, top + h)
                            )
                        }
                        RulerMode.CIRCLE -> {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val r = circleRadiusPx.coerceIn(12f, min(size.width, size.height) / 2f - 12f)
                            drawCircle(color = primaryColor.copy(alpha = 0.15f), radius = r, center = center)
                            drawCircle(color = primaryColor, radius = r, center = center, style = Stroke(width = 2.5.dp.toPx()))
                            drawLine(secondaryColor, Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1.5.dp.toPx())
                            drawCircle(color = secondaryColor, radius = 4.dp.toPx(), center = center)
                        }
                    }
                }
            }
        }
    }

    if (showCalibrationDialog) {
        AlertDialog(
            onDismissRequest = { showCalibrationDialog = false },
            title = { Text("Calibrate Physical Scale") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Place a standard credit card (85.6 mm tall) or ruler against the screen and adjust the scale slider until the calibration bar matches.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Scale Factor: ${(scaleFactor * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = scaleFactor,
                        onValueChange = { scaleFactor = it },
                        onValueChangeFinished = { scope.launch { repository.setRulerScaleFactor(scaleFactor) } },
                        valueRange = 0.80f..1.20f
                    )
                    val barWidthDp = ((50f * pxPerMmX) / metrics.density)
                    Text("50 mm reference bar:", style = MaterialTheme.typography.labelSmall)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                    ) {
                        val barPx = 50f * pxPerMmX
                        drawRect(
                            color = primaryColor,
                            topLeft = Offset.Zero,
                            size = Size(barPx.coerceAtMost(size.width), size.height)
                        )
                    }
                    Text(
                        "Calculated 50 mm width (~${barWidthDp.roundToInt()} dp)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalibrationDialog = false }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = {
                    scaleFactor = 1.0f
                    scope.launch { repository.setRulerScaleFactor(1.0f) }
                }) {
                    Text("Reset 100%")
                }
            }
        )
    }
}

private fun DrawScope.drawMetricScale(
    height: Float,
    pxPerMm: Float,
    tickColor: Color,
    accentColor: Color,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle
) {
    if (pxPerMm <= 0f) return
    val totalMm = (height / pxPerMm).toInt()
    val majorStroke = 1.8.dp.toPx()
    val minorStroke = 1.dp.toPx()
    val cmLen = 26.dp.toPx()
    val halfCmLen = 18.dp.toPx()
    val mmLen = 11.dp.toPx()
    val labelOffsetY = 8.dp.toPx()
    val labelOffsetX = cmLen + 4.dp.toPx()
    val minorColor = tickColor.copy(alpha = 0.65f)

    for (mm in 0..totalMm) {
        val y = mm * pxPerMm
        val isCm = mm % 10 == 0
        val tickLen = when {
            isCm -> cmLen
            mm % 5 == 0 -> halfCmLen
            else -> mmLen
        }
        drawLine(
            color = if (isCm) accentColor else minorColor,
            start = Offset(0f, y),
            end = Offset(tickLen, y),
            strokeWidth = if (isCm) majorStroke else minorStroke
        )
        if (isCm && mm > 0) {
            drawText(
                textMeasurer = textMeasurer,
                text = "${mm / 10}",
                topLeft = Offset(labelOffsetX, y - labelOffsetY),
                style = labelStyle
            )
        }
    }
}

private fun DrawScope.drawImperialScale(
    width: Float,
    height: Float,
    pxPerInch: Float,
    tickColor: Color,
    accentColor: Color,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle
) {
    if (pxPerInch <= 0f) return
    val pxPerSixteenth = pxPerInch / 16f
    val totalSixteenths = (height / pxPerSixteenth).toInt()
    val majorStroke = 1.8.dp.toPx()
    val minorStroke = 1.dp.toPx()
    val inLen = 26.dp.toPx()
    val halfInLen = 20.dp.toPx()
    val qtrInLen = 15.dp.toPx()
    val eighthInLen = 11.dp.toPx()
    val sixteenthLen = 7.dp.toPx()
    val labelOffsetX = width - inLen - 22.dp.toPx()
    val labelOffsetY = 8.dp.toPx()
    val minorColor = tickColor.copy(alpha = 0.6f)

    for (s in 0..totalSixteenths) {
        val y = s * pxPerSixteenth
        val isInch = s % 16 == 0
        val tickLen = when {
            isInch -> inLen
            s % 8 == 0 -> halfInLen
            s % 4 == 0 -> qtrInLen
            s % 2 == 0 -> eighthInLen
            else -> sixteenthLen
        }
        drawLine(
            color = if (isInch) accentColor else minorColor,
            start = Offset(width, y),
            end = Offset(width - tickLen, y),
            strokeWidth = if (isInch) majorStroke else minorStroke
        )
        if (isInch && s > 0) {
            drawText(
                textMeasurer = textMeasurer,
                text = "${s / 16}\"",
                topLeft = Offset(labelOffsetX, y - labelOffsetY),
                style = labelStyle
            )
        }
    }
}
