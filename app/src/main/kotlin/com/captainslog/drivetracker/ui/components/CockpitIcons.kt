package com.captainslog.drivetracker.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object CockpitIcons {
    val Speedometer: ImageVector by lazy {
        ImageVector.Builder("Speedometer", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.93f, 19.07f)
                arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.07f, 19.07f)
                moveTo(12f, 13f)
                lineTo(16.5f, 8.5f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 11.2f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 11.2f)
                close()
            }
        }.build()
    }

    val TrackFlag: ImageVector by lazy {
        ImageVector.Builder("TrackFlag", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 21f)
                verticalLineTo(4f)
                horizontalLineTo(19f)
                lineTo(16.5f, 8.5f)
                lineTo(19f, 13f)
                horizontalLineTo(5f)
            }
        }.build()
    }

    val RouteLog: ImageVector by lazy {
        ImageVector.Builder("RouteLog", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5.99f, 19f)
                moveTo(18f, 5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.99f, 5f)
                moveTo(8f, 19f)
                horizontalLineTo(13.5f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 13.5f, 12f)
                horizontalLineTo(10.5f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.5f, 5f)
                horizontalLineTo(16f)
            }
        }.build()
    }

    val Insights: ImageVector by lazy {
        ImageVector.Builder("Insights", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 20f)
                horizontalLineTo(20f)
                moveTo(7f, 16f)
                verticalLineTo(11f)
                moveTo(12f, 16f)
                verticalLineTo(6f)
                moveTo(17f, 16f)
                verticalLineTo(9f)
            }
        }.build()
    }

    val Medal: ImageVector by lazy {
        ImageVector.Builder("Medal", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.5f, 3f)
                lineTo(12f, 8f)
                lineTo(15.5f, 3f)
                moveTo(12f, 9f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 9f)
            }
        }.build()
    }

    val TargetGate: ImageVector by lazy {
        ImageVector.Builder("TargetGate", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 4f)
                moveTo(12f, 2f)
                verticalLineTo(6f)
                moveTo(12f, 18f)
                verticalLineTo(22f)
                moveTo(2f, 12f)
                horizontalLineTo(6f)
                moveTo(18f, 12f)
                horizontalLineTo(22f)
            }
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder("Play", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.NonZero) {
                moveTo(7f, 5.2f)
                lineTo(18.5f, 12f)
                lineTo(7f, 18.8f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder("Pause", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.5f, 5f)
                horizontalLineTo(10.2f)
                verticalLineTo(19f)
                horizontalLineTo(6.5f)
                close()
                moveTo(13.8f, 5f)
                horizontalLineTo(17.5f)
                verticalLineTo(19f)
                horizontalLineTo(13.8f)
                close()
            }
        }.build()
    }

    val StopFlag: ImageVector by lazy {
        ImageVector.Builder("StopFlag", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.5f, 6.5f)
                horizontalLineTo(17.5f)
                verticalLineTo(17.5f)
                horizontalLineTo(6.5f)
                close()
            }
        }.build()
    }

    val Traffic: ImageVector by lazy {
        ImageVector.Builder("Traffic", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8f, 3f)
                horizontalLineTo(16f)
                verticalLineTo(21f)
                horizontalLineTo(8f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 6.2f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 6.2f)
                close()
                moveTo(12f, 10.7f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 10.7f)
                close()
                moveTo(12f, 15.2f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 15.2f)
                close()
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder("Share", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                verticalLineTo(15f)
                moveTo(7.5f, 7.5f)
                lineTo(12f, 3f)
                lineTo(16.5f, 7.5f)
                moveTo(5f, 14f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(14f)
            }
        }.build()
    }

    val Trash: ImageVector by lazy {
        ImageVector.Builder("Trash", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(9f, 7f)
                verticalLineTo(4f)
                horizontalLineTo(15f)
                verticalLineTo(7f)
                moveTo(6.5f, 7f)
                lineTo(7.5f, 20f)
                horizontalLineTo(16.5f)
                lineTo(17.5f, 7f)
            }
        }.build()
    }

    val Bolt: ImageVector by lazy {
        ImageVector.Builder("Bolt", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.NonZero) {
                moveTo(13.5f, 2.5f)
                lineTo(5.5f, 13.5f)
                horizontalLineTo(11.5f)
                lineTo(10.5f, 21.5f)
                lineTo(18.5f, 10.5f)
                horizontalLineTo(12.5f)
                close()
            }
        }.build()
    }
}
