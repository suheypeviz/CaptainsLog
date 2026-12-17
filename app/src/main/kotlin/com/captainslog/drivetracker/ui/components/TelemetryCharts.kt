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
import com.captainslog.drivetracker.model.RoutePoint
import com.captainslog.drivetracker.ui.theme.AlertCrimson
import com.captainslog.drivetracker.ui.theme.CockpitBorder
import com.captainslog.drivetracker.ui.theme.CockpitCard
import com.captainslog.drivetracker.ui.theme.ObsidianBg
import com.captainslog.drivetracker.ui.theme.TelemetryCyan
import com.captainslog.drivetracker.ui.theme.TelemetryEmerald
import com.captainslog.drivetracker.ui.theme.TextSecondaryDark
import com.captainslog.drivetracker.ui.theme.TrafficAmber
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
    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.toFloat().coerceIn(0f, maxDialKmh),
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "speedometer_sweep",
    )

    val activeColor = when {
        isOverspeed -> AlertCrimson
        status == DriveStatus.IN_TRAFFIC -> TrafficAmber
        status == DriveStatus.PAUSED -> TextSecondaryDark
        status == DriveStatus.MOVING -> TelemetryCyan
        else -> TelemetryCyan.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier.size(252.dp),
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

            // Subtle outer glow
            drawArc(
                color = activeColor.copy(alpha = 0.10f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 1.85f, cap = StrokeCap.Round),
            )

            // Track background arc
            drawArc(
                color = CockpitBorder.copy(alpha = 0.65f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Perimeter tick marks every 20 km/h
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
                    color = TextSecondaryDark.copy(alpha = if (i % 3 == 0) 0.7f else 0.35f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Speed-limit marker notch on the dial
            val limitFrac = (speedLimitKmh.toFloat() / maxDialKmh).coerceIn(0f, 1f)
            val limitRad = Math.toRadians((startAngle + totalSweep * limitFrac).toDouble())
            val notchInner = arcDiameter / 2f - strokePx * 0.65f
            val notchOuter = arcDiameter / 2f + strokePx * 0.65f
            drawLine(
                color = AlertCrimson.copy(alpha = 0.85f),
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

            // Active sweep arc
            val progress = (animatedSpeed / maxDialKmh).coerceIn(0f, 1f)
            if (progress > 0.004f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(TelemetryEmerald, activeColor, activeColor),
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
                color = if (isOverspeed) AlertCrimson else MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "KM/H",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(activeColor.copy(alpha = 0.14f))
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

@Composable
fun RoutePathCanvas(
    points: List<RoutePoint>,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Route map appears once GPS fixes arrive",
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBg)
            .border(1.dp, CockpitBorder, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle telemetry radar grid
            val cols = 6
            val rows = 4
            for (c in 1 until cols) {
                val x = size.width * (c / cols.toFloat())
                drawLine(
                    color = CockpitBorder.copy(alpha = 0.32f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f,
                )
            }
            for (r in 1 until rows) {
                val y = size.height * (r / rows.toFloat())
                drawLine(
                    color = CockpitBorder.copy(alpha = 0.32f),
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

            fun mapPoint(pt: RoutePoint): Offset {
                val nx = (((pt.longitude - minLon) * lonScale) * scale).toFloat()
                val ny = ((maxLat - pt.latitude) * scale).toFloat()
                return Offset(offsetX + nx, offsetY + ny)
            }

            val mapped = points.map(::mapPoint)

            // Draw route segments colored by traffic / cruising / overspeed state
            val lineStroke = 3.6.dp.toPx()
            for (i in 0 until mapped.lastIndex) {
                val p1 = mapped[i]
                val p2 = mapped[i + 1]
                val targetPt = points[i + 1]
                val segColor = when {
                    targetPt.isOverspeed -> AlertCrimson
                    targetPt.isTrafficStop || targetPt.speedKmh < 12.0 -> TrafficAmber
                    else -> TelemetryCyan
                }
                drawLine(
                    color = segColor,
                    start = p1,
                    end = p2,
                    strokeWidth = lineStroke,
                    cap = StrokeCap.Round,
                )
            }

            // Highlight distinct stopped clusters with amber rings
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
                            color = TrafficAmber.copy(alpha = 0.28f),
                            radius = 7.dp.toPx(),
                            center = pos,
                        )
                        drawCircle(
                            color = TrafficAmber,
                            radius = 3.2.dp.toPx(),
                            center = pos,
                        )
                    }
                }
            }

            // Start marker (emerald) and End/Current marker (glowing cyan)
            val first = mapped.first()
            val last = mapped.last()
            drawCircle(color = TelemetryEmerald, radius = 5.5.dp.toPx(), center = first)
            drawCircle(color = ObsidianBg, radius = 2.2.dp.toPx(), center = first)

            drawCircle(
                color = TelemetryCyan.copy(alpha = 0.30f),
                radius = 10.dp.toPx(),
                center = last,
            )
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = last)
            drawCircle(color = TelemetryCyan, radius = 3.2.dp.toPx(), center = last)
        }

        if (points.size < 2) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CockpitCard.copy(alpha = 0.86f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = TelemetryCyan, label = "Cruise")
                LegendDot(color = TrafficAmber, label = "Traffic")
                LegendDot(color = AlertCrimson, label = "Limit+")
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBg)
            .border(1.dp, CockpitBorder, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (points.size < 2) {
            Text(
                text = "Speed profile graph populates during drive",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark,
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
                    color = CockpitBorder.copy(alpha = 0.35f),
                    start = Offset(padX, y),
                    end = Offset(padX + chartW, y),
                    strokeWidth = 1f,
                )
            }

            // Speed limit dashed line
            if (speedLimitKmh <= peakKmh * 1.05) {
                val limitY = (padTop + chartH * (1.0 - (speedLimitKmh / peakKmh))).toFloat()
                    .coerceIn(padTop, padTop + chartH)
                drawLine(
                    color = AlertCrimson.copy(alpha = 0.65f),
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

                // Amber baseline marker where vehicle was stopped in traffic
                if (pt.isTrafficStop) {
                    drawCircle(
                        color = TrafficAmber,
                        radius = 2.6.dp.toPx(),
                        center = Offset(x, padTop + chartH),
                    )
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        TelemetryCyan.copy(alpha = 0.34f),
                        TelemetryCyan.copy(alpha = 0.02f),
                    ),
                    startY = padTop,
                    endY = padTop + chartH,
                ),
            )
            drawPath(
                path = linePath,
                color = TelemetryCyan,
                style = Stroke(
                    width = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        Text(
            text = "Peak ${DriveFormatters.formatSpeedWhole(points.maxOf { it.speedKmh })} km/h",
            style = MaterialTheme.typography.labelSmall,
            color = TelemetryCyan,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
