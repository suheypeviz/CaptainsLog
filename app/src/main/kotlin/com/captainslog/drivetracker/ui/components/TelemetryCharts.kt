package com.captainslog.drivetracker.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.GForceSnapshot
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.model.StartFinishGate
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.theme.CockpitTheme
import com.captainslog.drivetracker.ui.util.DriveFormatters
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun SpeedometerGauge(
    speedKmh: Double,
    distanceKm: Double,
    status: DriveStatus,
    speedLimitKmh: Double,
    isOverspeed: Boolean,
    modifier: Modifier = Modifier,
    maxDialKmh: Float = 180f,
) {
    val palette = CockpitTheme.palette
    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.toFloat().coerceIn(0f, maxDialKmh),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "speedometer_sweep",
    )

    val activeColor = when {
        isOverspeed -> palette.crimson
        status == DriveStatus.IN_TRAFFIC -> palette.amber
        status == DriveStatus.PAUSED -> palette.textSecondary
        status == DriveStatus.MOVING -> palette.primaryAccent
        else -> palette.primaryAccent.copy(alpha = 0.72f)
    }

    Box(
        modifier = modifier.size(246.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 15.dp.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcDiameter = size.minDimension - inset * 2f
            val topLeft = Offset(
                x = (size.width - arcDiameter) / 2f,
                y = (size.height - arcDiameter) / 2f,
            )
            val arcSize = Size(arcDiameter, arcDiameter)
            val startAngle = 150f
            val totalSweep = 240f

            drawArc(
                color = activeColor.copy(alpha = if (palette.isDark) 0.12f else 0.08f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 1.8f, cap = StrokeCap.Round),
            )

            drawArc(
                color = palette.border,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            val center = Offset(size.width / 2f, size.height / 2f)
            val outerTickR = arcDiameter / 2f - strokePx * 0.85f
            val innerTickR = outerTickR - 7.dp.toPx()
            val tickSteps = 9
            for (i in 0..tickSteps) {
                val frac = i / tickSteps.toFloat()
                val deg = startAngle + totalSweep * frac
                val rad = Math.toRadians(deg.toDouble())
                val p1 = Offset(
                    x = center.x + (innerTickR * cos(rad)).toFloat(),
                    y = center.y + (innerTickR * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    x = center.x + (outerTickR * cos(rad)).toFloat(),
                    y = center.y + (outerTickR * sin(rad)).toFloat(),
                )
                drawLine(
                    color = palette.textSecondary.copy(alpha = if (i % 3 == 0) 0.7f else 0.35f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            val limitFrac = (speedLimitKmh.toFloat() / maxDialKmh).coerceIn(0f, 1f)
            val limitRad = Math.toRadians((startAngle + totalSweep * limitFrac).toDouble())
            val notchInner = arcDiameter / 2f - strokePx * 0.65f
            val notchOuter = arcDiameter / 2f + strokePx * 0.65f
            drawLine(
                color = palette.crimson.copy(alpha = 0.88f),
                start = Offset(
                    center.x + (notchInner * cos(limitRad)).toFloat(),
                    center.y + (notchInner * sin(limitRad)).toFloat(),
                ),
                end = Offset(
                    center.x + (notchOuter * cos(limitRad)).toFloat(),
                    center.y + (notchOuter * sin(limitRad)).toFloat(),
                ),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )

            val progress = (animatedSpeed / maxDialKmh).coerceIn(0f, 1f)
            if (progress > 0.004f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(palette.emerald, activeColor, activeColor),
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = totalSweep * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = DriveFormatters.formatSpeedWhole(speedKmh),
                style = MaterialTheme.typography.displayLarge,
                color = if (isOverspeed) palette.crimson else palette.textPrimary,
            )
            Text(
                text = "KM/H",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(activeColor.copy(alpha = 0.12f))
                    .border(1.dp, activeColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${DriveFormatters.formatDistanceKm(distanceKm)} km",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = activeColor,
                )
            }
        }
    }
}

/**
 * True circular live G-Meter bullseye graph (Friction Circle / Kamm's Circle) for Petrolhead Mode.
 * Plots concentric 0.25G, 0.50G, 0.75G, 1.00G, and 1.25G circular rings, orthogonal & 45-degree
 * axes, peak quadrant indicators, a 36-sample fading G-comet trail, live force vector, and puck.
 */
@Composable
fun GMeterCircleGraph(
    gForce: GForceSnapshot,
    modifier: Modifier = Modifier,
    maxScaleG: Float = 1.25f,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    val animLat by animateFloatAsState(
        targetValue = gForce.lateralG.toFloat().coerceIn(-maxScaleG, maxScaleG),
        animationSpec = tween(durationMillis = 100),
        label = "g_circle_lat",
    )
    val animLon by animateFloatAsState(
        targetValue = gForce.longitudinalG.toFloat().coerceIn(-maxScaleG, maxScaleG),
        animationSpec = tween(durationMillis = 100),
        label = "g_circle_lon",
    )

    Box(
        modifier = modifier
            .size(236.dp)
            .clip(CircleShape)
            .background(palette.chartCanvas)
            .border(2.dp, palette.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = (size.minDimension / 2f) - 20.dp.toPx()

            // Subtle radial background tint
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primaryAccent.copy(alpha = if (palette.isDark) 0.08f else 0.04f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxRadius,
                ),
                radius = maxRadius,
                center = center,
            )

            // Concentric circular G-force rings: 0.25G, 0.50G, 0.75G, 1.00G (highlighted!), 1.25G
            val rings = listOf(0.25f, 0.50f, 0.75f, 1.00f, 1.25f)
            rings.forEach { gRing ->
                val r = maxRadius * (gRing / maxScaleG)
                val isOneG = kotlin.math.abs(gRing - 1.00f) < 0.01f
                val isHalfG = kotlin.math.abs(gRing - 0.50f) < 0.01f
                drawCircle(
                    color = when {
                        isOneG -> palette.amber.copy(alpha = 0.65f)
                        isHalfG -> palette.primaryAccent.copy(alpha = 0.38f)
                        else -> palette.border
                    },
                    radius = r,
                    center = center,
                    style = Stroke(
                        width = if (isOneG) 1.8.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (isOneG) PathEffect.dashPathEffect(floatArrayOf(10f, 7f)) else null,
                    ),
                )
            }

            // Diagonal 45-degree reference spokes
            val diag = (maxRadius * 0.7071f)
            drawLine(
                color = palette.gridLine,
                start = Offset(center.x - diag, center.y - diag),
                end = Offset(center.x + diag, center.y + diag),
                strokeWidth = 1f,
            )
            drawLine(
                color = palette.gridLine,
                start = Offset(center.x - diag, center.y + diag),
                end = Offset(center.x + diag, center.y - diag),
                strokeWidth = 1f,
            )

            // Primary orthogonal crosshairs
            drawLine(
                color = palette.border,
                start = Offset(center.x - maxRadius, center.y),
                end = Offset(center.x + maxRadius, center.y),
                strokeWidth = 1.3.dp.toPx(),
            )
            drawLine(
                color = palette.border,
                start = Offset(center.x, center.y - maxRadius),
                end = Offset(center.x, center.y + maxRadius),
                strokeWidth = 1.3.dp.toPx(),
            )

            fun mapG(lat: Float, lon: Float): Offset {
                val x = center.x + (lat / maxScaleG).coerceIn(-1f, 1f) * maxRadius
                // Braking (-lon) pitches forward (up), Acceleration (+lon) squats rear (down)
                val y = center.y + (lon / maxScaleG).coerceIn(-1f, 1f) * maxRadius
                return Offset(x, y)
            }

            // Peak directional markers on axes
            if (gForce.peakBrakeG > 0.05) {
                drawCircle(
                    color = palette.crimson.copy(alpha = 0.7f),
                    radius = 3.dp.toPx(),
                    center = mapG(0f, -gForce.peakBrakeG.toFloat()),
                )
            }
            if (gForce.peakAccelG > 0.05) {
                drawCircle(
                    color = palette.emerald.copy(alpha = 0.7f),
                    radius = 3.dp.toPx(),
                    center = mapG(0f, gForce.peakAccelG.toFloat()),
                )
            }
            if (gForce.peakLeftG > 0.05) {
                drawCircle(
                    color = palette.amber.copy(alpha = 0.7f),
                    radius = 3.dp.toPx(),
                    center = mapG(-gForce.peakLeftG.toFloat(), 0f),
                )
            }
            if (gForce.peakRightG > 0.05) {
                drawCircle(
                    color = palette.amber.copy(alpha = 0.7f),
                    radius = 3.dp.toPx(),
                    center = mapG(gForce.peakRightG.toFloat(), 0f),
                )
            }

            // Fading G-trail comet tail
            val trail = gForce.trail
            for (i in 1 until trail.size) {
                val alpha = (i.toFloat() / trail.size.toFloat()) * 0.60f
                drawLine(
                    color = palette.purple.copy(alpha = alpha),
                    start = mapG(trail[i - 1].lateralG, trail[i - 1].longitudinalG),
                    end = mapG(trail[i].lateralG, trail[i].longitudinalG),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Live G-vector stem from center (0,0) to active puck
            val puckPos = mapG(animLat, animLon)
            val puckColor = when {
                gForce.combinedG >= 0.90 -> palette.crimson
                gForce.combinedG >= 0.50 -> palette.amber
                else -> palette.primaryAccent
            }
            drawLine(
                color = puckColor.copy(alpha = 0.55f),
                start = center,
                end = puckPos,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Center origin pin
            drawCircle(
                color = palette.textSecondary.copy(alpha = 0.5f),
                radius = 2.5.dp.toPx(),
                center = center,
            )

            // Active glowing G-puck
            drawCircle(
                color = puckColor.copy(alpha = 0.26f),
                radius = 14.dp.toPx(),
                center = puckPos,
            )
            drawCircle(
                color = puckColor,
                radius = 6.8.dp.toPx(),
                center = puckPos,
            )
        }

        // Perimeter directional labels inside the circular dial
        Text(
            text = strings.gBrake,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
        )
        Text(
            text = strings.gAccel,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
        )
        Text(
            text = strings.gLeft,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp),
        )
        Text(
            text = strings.gRight,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
        )
        // 1.0G ring callout
        Text(
            text = "1.0G",
            style = MaterialTheme.typography.labelSmall,
            color = palette.amber.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 38.dp, end = 34.dp),
        )
    }
}

@Composable
fun RoutePathCanvas(
    points: List<RoutePoint>,
    modifier: Modifier = Modifier,
    startFinishGate: StartFinishGate? = null,
    trackModeOnly: Boolean = false,
    emptyMessage: String = "",
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.chartCanvas)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 6
            val rows = 4
            for (c in 1 until cols) {
                val x = size.width * (c / cols.toFloat())
                drawLine(
                    color = palette.gridLine,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f,
                )
            }
            for (r in 1 until rows) {
                val y = size.height * (r / rows.toFloat())
                drawLine(
                    color = palette.gridLine,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f,
                )
            }

            if (points.size < 2) return@Canvas

            val minLat = points.minOf { it.latitude }
            val maxLat = points.maxOf { it.latitude }
            val minLon = points.minOf { it.longitude }
            val maxLon = points.maxOf { it.longitude }

            val pad = 22.dp.toPx()
            val availW = (size.width - pad * 2f).coerceAtLeast(1f)
            val availH = (size.height - pad * 2f).coerceAtLeast(1f)

            val meanLatRad = Math.toRadians((minLat + maxLat) / 2.0)
            val lonScale = cos(meanLatRad).coerceAtLeast(0.2)
            val spanLon = max((maxLon - minLon) * lonScale, 0.00025)
            val spanLat = max(maxLat - minLat, 0.00025)

            val scale = minOf(availW / spanLon.toFloat(), availH / spanLat.toFloat())
            val drawnW = (spanLon * scale).toFloat()
            val drawnH = (spanLat * scale).toFloat()
            val offsetX = pad + (availW - drawnW) / 2f
            val offsetY = pad + (availH - drawnH) / 2f

            fun mapLatLon(lat: Double, lon: Double): Offset {
                val nx = (((lon - minLon) * lonScale) * scale).toFloat()
                val ny = ((maxLat - lat) * scale).toFloat()
                return Offset(offsetX + nx, offsetY + ny)
            }

            val mapped = points.map { mapLatLon(it.latitude, it.longitude) }

            val lineStroke = 3.6.dp.toPx()
            for (i in 0 until mapped.lastIndex) {
                val p1 = mapped[i]
                val p2 = mapped[i + 1]
                val targetPt = points[i + 1]
                val segColor = if (trackModeOnly) {
                    when {
                        targetPt.combinedG >= 0.80 -> palette.crimson
                        targetPt.combinedG >= 0.45 -> palette.amber
                        else -> palette.primaryAccent
                    }
                } else {
                    when {
                        targetPt.isOverspeed -> palette.crimson
                        targetPt.isTrafficStop || targetPt.speedKmh < 12.0 -> palette.amber
                        targetPt.isCoasting -> palette.emerald
                        else -> palette.primaryAccent
                    }
                }
                drawLine(
                    color = segColor,
                    start = p1,
                    end = p2,
                    strokeWidth = lineStroke,
                    cap = StrokeCap.Round,
                )
            }

            // Saved GPS Start Point / Start-Finish Gate marker
            if (startFinishGate != null) {
                val gateCenter = mapLatLon(startFinishGate.latitude, startFinishGate.longitude)
                val rad = Math.toRadians(startFinishGate.headingDegrees.toDouble())
                val perpX = cos(rad).toFloat()
                val perpY = sin(rad).toFloat()
                val halfLen = 12.dp.toPx()
                drawLine(
                    color = palette.purple,
                    start = Offset(gateCenter.x - perpX * halfLen, gateCenter.y - perpY * halfLen),
                    end = Offset(gateCenter.x + perpX * halfLen, gateCenter.y + perpY * halfLen),
                    strokeWidth = 4.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = palette.purple,
                    radius = 5.dp.toPx(),
                    center = gateCenter,
                )
            }

            if (!trackModeOnly) {
                var lastStopDrawn: Offset? = null
                points.forEachIndexed { index, pt ->
                    if (pt.isTrafficStop && index > 0 && index < points.lastIndex) {
                        val pos = mapped[index]
                        val farEnough = lastStopDrawn?.let {
                            (pos - it).getDistance() > 14.dp.toPx()
                        } ?: true
                        if (farEnough) {
                            lastStopDrawn = pos
                            drawCircle(
                                color = palette.amber.copy(alpha = 0.25f),
                                radius = 7.dp.toPx(),
                                center = pos,
                            )
                            drawCircle(
                                color = palette.amber,
                                radius = 3.2.dp.toPx(),
                                center = pos,
                            )
                        }
                    }
                }
            }

            val first = mapped.first()
            val last = mapped.last()
            drawCircle(color = palette.emerald, radius = 5.5.dp.toPx(), center = first)
            drawCircle(color = palette.chartCanvas, radius = 2.2.dp.toPx(), center = first)

            drawCircle(
                color = palette.primaryAccent.copy(alpha = 0.26f),
                radius = 10.dp.toPx(),
                center = last,
            )
            drawCircle(color = palette.primaryAccent, radius = 4.5.dp.toPx(), center = last)
        }

        if (points.size < 2) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.card.copy(alpha = 0.92f))
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (trackModeOnly) {
                    LegendDot(color = palette.primaryAccent, label = strings.legendTrackLine)
                    LegendDot(color = palette.purple, label = strings.legendStartPoint)
                } else {
                    LegendDot(color = palette.primaryAccent, label = strings.legendCruise)
                    LegendDot(color = palette.emerald, label = strings.legendCoast)
                    LegendDot(color = palette.amber, label = strings.legendTraffic)
                    LegendDot(color = palette.crimson, label = strings.legendLimitPlus)
                }
            }
        }
    }
}

@Composable
fun SpeedTimelineChart(
    points: List<RoutePoint>,
    speedLimitKmh: Double,
    modifier: Modifier = Modifier,
) {
    val palette = CockpitTheme.palette
    val strings = appStrings()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.chartCanvas)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (points.size < 2) {
            Text(
                text = strings.speedGraphEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            return@Box
        }

        val peakKmh = max(points.maxOf { it.speedKmh }, speedLimitKmh * 0.85).coerceAtLeast(40.0)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = 14.dp.toPx()
            val padTop = 18.dp.toPx()
            val padBottom = 18.dp.toPx()
            val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            for (r in 0..3) {
                val y = padTop + chartH * (r / 3f)
                drawLine(
                    color = palette.gridLine,
                    start = Offset(padX, y),
                    end = Offset(padX + chartW, y),
                    strokeWidth = 1f,
                )
            }

            if (speedLimitKmh <= peakKmh * 1.05) {
                val limitY = (padTop + chartH * (1.0 - (speedLimitKmh / peakKmh))).toFloat()
                    .coerceIn(padTop, padTop + chartH)
                drawLine(
                    color = palette.crimson.copy(alpha = 0.65f),
                    start = Offset(padX, limitY),
                    end = Offset(padX + chartW, limitY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
            }

            val startTs = points.first().timestampMs
            val totalTs = (points.last().timestampMs - startTs).coerceAtLeast(1L)

            val linePath = Path()
            val fillPath = Path()

            points.forEachIndexed { idx, pt ->
                val xFrac = if (totalTs > 0L) {
                    (pt.timestampMs - startTs).toFloat() / totalTs.toFloat()
                } else {
                    idx.toFloat() / points.lastIndex.toFloat()
                }
                val x = padX + chartW * xFrac
                val y = (padTop + chartH * (1.0 - (pt.speedKmh / peakKmh).coerceIn(0.0, 1.0))).toFloat()

                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, padTop + chartH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == points.lastIndex) {
                    fillPath.lineTo(x, padTop + chartH)
                    fillPath.close()
                }

                if (pt.isTrafficStop) {
                    drawCircle(
                        color = palette.amber,
                        radius = 2.6.dp.toPx(),
                        center = Offset(x, padTop + chartH),
                    )
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.primaryAccent.copy(alpha = if (palette.isDark) 0.34f else 0.18f),
                        palette.primaryAccent.copy(alpha = 0.01f),
                    ),
                    startY = padTop,
                    endY = padTop + chartH,
                ),
            )
            drawPath(
                path = linePath,
                color = palette.primaryAccent,
                style = Stroke(
                    width = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        Text(
            text = "${DriveFormatters.formatSpeedWhole(points.maxOf { it.speedKmh })} km/h",
            style = MaterialTheme.typography.labelSmall,
            color = palette.primaryAccent,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val palette = CockpitTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
        )
    }
}
