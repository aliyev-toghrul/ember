package dev.toghrul.ember.ui

// Generated from Lucide (https://lucide.dev, ISC License, Copyright (c) Lucide Contributors).
// Paths copied verbatim from the upstream 24x24 SVGs; circles, rects and lines converted to path data.

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun lucide(name: String, vararg paths: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    paths.forEach { d ->
        addPath(addPathNodes(d), fill = null, stroke = SolidColor(androidx.compose.ui.graphics.Color.Black), strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }
}.build()

object Lucide {
    val Archive: ImageVector by lazy { lucide("archive", "M 3.0 3.0 h 18.0 a 1.0 1.0 0 0 1 1.0 1.0 v 3.0 a 1.0 1.0 0 0 1 -1.0 1.0 h -18.0 a 1.0 1.0 0 0 1 -1.0 -1.0 v -3.0 a 1.0 1.0 0 0 1 1.0 -1.0 z", "M 4 8 v 11 a 2 2 0 0 0 2 2 h 12 a 2 2 0 0 0 2 -2 V 8", "M 10 12 h 4") }
    val ArrowLeft: ImageVector by lazy { lucide("arrow-left", "m 12 19 -7 -7 7 -7", "M 19 12 H 5") }
    val Bell: ImageVector by lazy { lucide("bell", "M 6 8 a 6 6 0 0 1 12 0 c 0 7 3 9 3 9 H 3 s 3 -2 3 -9", "M 10.3 21 a 1.94 1.94 0 0 0 3.4 0") }
    val BookOpen: ImageVector by lazy { lucide("book-open", "M 12 5 v 16", "M 20.001 19 A 2 2 0 0 0 22 17 V 5 a 2 2 0 0 0 -1.999 -2 L 16 3.002 A 5 5 0 0 0 12 5 a 5 5 0 0 0 -4 -2 H 4 a 2 2 0 0 0 -2 2 v 12 a 2 2 0 0 0 1.999 2 H 8 a 5 5 0 0 1 4 2 5 5 0 0 1 4 -2 z") }
    val Brain: ImageVector by lazy { lucide("brain", "M 12 18 V 5", "M 15 13 a 4.17 4.17 0 0 1 -3 -4 4.17 4.17 0 0 1 -3 4", "M 17.707 6.294 A 3 3 0 1 0 12 5 a 3 3 0 1 0 -5.707 1.294", "M 17.996 5.125 a 4 4 0 0 1 2.526 5.77", "M 18 18 a 4 4 0 0 0 2 -7.465", "M 19.967 17.482 a 4 4 0 1 1 -7.967 .517 4 4 0 1 1 -7.967 -.517", "M 6 18 a 4 4 0 0 1 -2 -7.465", "M 6.004 5.125 a 4 4 0 0 0 -2.526 5.77") }
    val Calendar: ImageVector by lazy { lucide("calendar", "M 8 2 v 3", "M 16 2 v 3", "M 5.0 3.0 h 14.0 a 2.0 2.0 0 0 1 2.0 2.0 v 14.0 a 2.0 2.0 0 0 1 -2.0 2.0 h -14.0 a 2.0 2.0 0 0 1 -2.0 -2.0 v -14.0 a 2.0 2.0 0 0 1 2.0 -2.0 z", "M 3 9 h 18") }
    val ChartColumn: ImageVector by lazy { lucide("chart-column", "M 3 3 v 16 a 2 2 0 0 0 2 2 h 16", "M 18 17 V 9", "M 13 17 V 5", "M 8 17 v -3") }
    val Check: ImageVector by lazy { lucide("check", "M 20 6 9 17 l -5 -5") }
    val ChevronLeft: ImageVector by lazy { lucide("chevron-left", "m 15 18 -6 -6 6 -6") }
    val ChevronRight: ImageVector by lazy { lucide("chevron-right", "m 9 18 6 -6 -6 -6") }
    val Clock: ImageVector by lazy { lucide("clock", "M 2.0 12.0 a 10.0 10.0 0 1 0 20.0 0 a 10.0 10.0 0 1 0 -20.0 0", "M 12 6 v 6 l 4 2") }
    val Coffee: ImageVector by lazy { lucide("coffee", "M 10 2 v 2", "M 14 2 v 2", "M 16 8 a 1 1 0 0 1 1 1 v 8 a 4 4 0 0 1 -4 4 H 7 a 4 4 0 0 1 -4 -4 V 9 a 1 1 0 0 1 1 -1 h 14 a 4 4 0 1 1 0 8 h -1", "M 6 2 v 2") }
    val Download: ImageVector by lazy { lucide("download", "M 21 15 v 4 a 2 2 0 0 1 -2 2 H 5 a 2 2 0 0 1 -2 -2 v -4", "m 7 10 5 5 5 -5", "M 12 15 V 3") }
    val ExternalLink: ImageVector by lazy { lucide("external-link", "M 15 3 h 6 v 6", "M 10 14 21 3", "M 18 13 v 6 a 2 2 0 0 1 -2 2 H 5 a 2 2 0 0 1 -2 -2 V 8 a 2 2 0 0 1 2 -2 h 6") }
    val Eye: ImageVector by lazy { lucide("eye", "M 2.062 12.348 a 1 1 0 0 1 0 -.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1 -19.876 0", "M 9.0 12.0 a 3.0 3.0 0 1 0 6.0 0 a 3.0 3.0 0 1 0 -6.0 0") }
    val Flame: ImageVector by lazy { lucide("flame", "M 12 3 q 1 4 4 6.5 t 3 5.5 a 1 1 0 0 1 -14 0 5 5 0 0 1 1 -3 1 1 0 0 0 5 0 c 0 -2 -1.5 -3 -1.5 -5 q 0 -2 2.5 -4") }
    val Hourglass: ImageVector by lazy { lucide("hourglass", "M 5 22 h 14", "M 5 2 h 14", "M 17 22 v -4.172 a 2 2 0 0 0 -.586 -1.414 L 12 12 l -4.414 4.414 A 2 2 0 0 0 7 17.828 V 22", "M 7 2 v 4.172 a 2 2 0 0 0 .586 1.414 L 12 12 l 4.414 -4.414 A 2 2 0 0 0 17 6.172 V 2") }
    val House: ImageVector by lazy { lucide("house", "M 15 21 v -8 a 1 1 0 0 0 -1 -1 h -4 a 1 1 0 0 0 -1 1 v 8", "M 3 10 a 2 2 0 0 1 .709 -1.528 l 7 -6 a 2 2 0 0 1 2.582 0 l 7 6 A 2 2 0 0 1 21 10 v 9 a 2 2 0 0 1 -2 2 H 5 a 2 2 0 0 1 -2 -2 z") }
    val Layers: ImageVector by lazy { lucide("layers", "M 12.83 2.18 a 2 2 0 0 0 -1.66 0 L 2.6 6.08 a 1 1 0 0 0 0 1.83 l 8.58 3.91 a 2 2 0 0 0 1.66 0 l 8.58 -3.9 a 1 1 0 0 0 0 -1.83 z", "M 2 12 a 1 1 0 0 0 .58 .91 l 8.6 3.91 a 2 2 0 0 0 1.65 0 l 8.58 -3.9 A 1 1 0 0 0 22 12", "M 2 17 a 1 1 0 0 0 .58 .91 l 8.6 3.91 a 2 2 0 0 0 1.65 0 l 8.58 -3.9 A 1 1 0 0 0 22 17") }
    val Link: ImageVector by lazy { lucide("link", "M 10 13 a 5 5 0 0 0 7.54 .54 l 3 -3 a 5 5 0 0 0 -7.07 -7.07 l -1.72 1.71", "M 14 11 a 5 5 0 0 0 -7.54 -.54 l -3 3 a 5 5 0 0 0 7.07 7.07 l 1.71 -1.71") }
    val ListTodo: ImageVector by lazy { lucide("list-todo", "M 13 5 h 8", "M 13 12 h 8", "M 13 19 h 8", "m 3 17 2 2 4 -4", "M 4.0 4.0 h 4.0 a 1.0 1.0 0 0 1 1.0 1.0 v 4.0 a 1.0 1.0 0 0 1 -1.0 1.0 h -4.0 a 1.0 1.0 0 0 1 -1.0 -1.0 v -4.0 a 1.0 1.0 0 0 1 1.0 -1.0 z") }
    val Minus: ImageVector by lazy { lucide("minus", "M 5 12 h 14") }
    val Moon: ImageVector by lazy { lucide("moon", "M 12 3 a 6 6 0 0 0 9 9 9 9 0 1 1 -9 -9 Z") }
    val Pause: ImageVector by lazy { lucide("pause", "M 15.0 3.0 h 3.0 a 1.0 1.0 0 0 1 1.0 1.0 v 16.0 a 1.0 1.0 0 0 1 -1.0 1.0 h -3.0 a 1.0 1.0 0 0 1 -1.0 -1.0 v -16.0 a 1.0 1.0 0 0 1 1.0 -1.0 z", "M 6.0 3.0 h 3.0 a 1.0 1.0 0 0 1 1.0 1.0 v 16.0 a 1.0 1.0 0 0 1 -1.0 1.0 h -3.0 a 1.0 1.0 0 0 1 -1.0 -1.0 v -16.0 a 1.0 1.0 0 0 1 1.0 -1.0 z") }
    val Pencil: ImageVector by lazy { lucide("pencil", "M 21.174 6.812 a 1 1 0 0 0 -3.986 -3.987 L 3.842 16.174 a 2 2 0 0 0 -.5 .83 l -1.321 4.352 a .5 .5 0 0 0 .623 .622 l 4.353 -1.32 a 2 2 0 0 0 .83 -.497 z", "m 15 5 4 4") }
    val Play: ImageVector by lazy { lucide("play", "M 5 5 a 2 2 0 0 1 3.008 -1.728 l 11.997 6.998 a 2 2 0 0 1 .003 3.458 l -12 7 A 2 2 0 0 1 5 19 z") }
    val Plus: ImageVector by lazy { lucide("plus", "M 5 12 h 14", "M 12 5 v 14") }
    val RefreshCw: ImageVector by lazy { lucide("refresh-cw", "M 3 12 a 9 9 0 0 1 9 -9 9.75 9.75 0 0 1 6.74 2.74 L 21 8", "M 21 3 v 5 h -5", "M 21 12 a 9 9 0 0 1 -9 9 9.75 9.75 0 0 1 -6.74 -2.74 L 3 16", "M 8 16 H 3 v 5") }
    val RotateCcw: ImageVector by lazy { lucide("rotate-ccw", "M 3 12 a 9 9 0 1 0 9 -9 9.75 9.75 0 0 0 -6.74 2.74 L 3 8", "M 3 3 v 5 h 5") }
    val Settings: ImageVector by lazy { lucide("settings", "M 9.671 4.136 a 2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1 -2.33 4.033 2.34 2.34 0 0 0 -3.319 1.915 2.34 2.34 0 0 1 -4.659 0 2.34 2.34 0 0 0 -3.32 -1.915 2.34 2.34 0 0 1 -2.33 -4.033 2.34 2.34 0 0 0 0 -3.831 A 2.34 2.34 0 0 1 6.35 6.051 a 2.34 2.34 0 0 0 3.319 -1.915", "M 9.0 12.0 a 3.0 3.0 0 1 0 6.0 0 a 3.0 3.0 0 1 0 -6.0 0") }
    val SlidersHorizontal: ImageVector by lazy { lucide("sliders-horizontal", "M 21 4 h -7", "M 10 4 H 3", "M 21 12 h -9", "M 8 12 H 3", "M 21 20 h -5", "M 12 20 H 3", "M 14 2 v 4", "M 8 10 v 4", "M 16 18 v 4") }
    val Smartphone: ImageVector by lazy { lucide("smartphone", "M 7.0 2.0 h 10.0 a 2.0 2.0 0 0 1 2.0 2.0 v 16.0 a 2.0 2.0 0 0 1 -2.0 2.0 h -10.0 a 2.0 2.0 0 0 1 -2.0 -2.0 v -16.0 a 2.0 2.0 0 0 1 2.0 -2.0 z", "M 12 18 h .01") }
    val Sprout: ImageVector by lazy { lucide("sprout", "M 14 9.536 V 7 a 4 4 0 0 1 4 -4 h 1.5 a .5 .5 0 0 1 .5 .5 V 5 a 4 4 0 0 1 -4 4 4 4 0 0 0 -4 4 c 0 2 1 3 1 5 a 5 5 0 0 1 -1 3", "M 4 9 a 5 5 0 0 1 8 4 5 5 0 0 1 -8 -4", "M 5 21 h 14") }
    val SquareCheck: ImageVector by lazy { lucide("square-check", "M 5.0 3.0 h 14.0 a 2.0 2.0 0 0 1 2.0 2.0 v 14.0 a 2.0 2.0 0 0 1 -2.0 2.0 h -14.0 a 2.0 2.0 0 0 1 -2.0 -2.0 v -14.0 a 2.0 2.0 0 0 1 2.0 -2.0 z", "m 16 9 -5.5 5.5 L 8 12") }
    val Sun: ImageVector by lazy { lucide("sun", "M 12 2 v 2", "M 12 20 v 2", "m 4.93 4.93 1.41 1.41", "m 17.66 17.66 1.41 1.41", "M 2 12 h 2", "M 20 12 h 2", "m 6.34 17.66 -1.41 1.41", "m 19.07 4.93 -1.41 1.41", "M 8.0 12.0 a 4.0 4.0 0 1 0 8.0 0 a 4.0 4.0 0 1 0 -8.0 0") }
    val Target: ImageVector by lazy { lucide("target", "M 2.0 12.0 a 10.0 10.0 0 1 0 20.0 0 a 10.0 10.0 0 1 0 -20.0 0", "M 6.0 12.0 a 6.0 6.0 0 1 0 12.0 0 a 6.0 6.0 0 1 0 -12.0 0", "M 10.0 12.0 a 2.0 2.0 0 1 0 4.0 0 a 2.0 2.0 0 1 0 -4.0 0") }
    val Timer: ImageVector by lazy { lucide("timer", "M 10 2 L 14 2", "M 12 14 L 15 11", "M 4.0 14.0 a 8.0 8.0 0 1 0 16.0 0 a 8.0 8.0 0 1 0 -16.0 0") }
    val Trash: ImageVector by lazy { lucide("trash", "M 3 6 h 18", "M 19 6 v 14 c 0 1 -1 2 -2 2 H 7 c -1 0 -2 -1 -2 -2 V 6", "M 8 6 V 4 c 0 -1 1 -2 2 -2 h 4 c 1 0 2 1 2 2 v 2") }
    val Trophy: ImageVector by lazy { lucide("trophy", "M 10 14.66 V 17 a 1 1 0 0 1 -1 1 2 2 0 0 0 -2 2 v 2", "M 14 14.66 V 17 a 1 1 0 0 0 1 1 2 2 0 0 1 2 2 v 2", "M 17.916 10 H 19.5 A 2.5 2.5 0 0 0 22 7.5 V 5 a 1 1 0 0 0 -1 -1 h -3", "M 4 22 h 16", "M 6 9 a 6 6 0 0 0 12 0 V 3 a 1 1 0 0 0 -1 -1 H 7 a 1 1 0 0 0 -1 1 z", "M 6.084 10 H 4.5 A 2.5 2.5 0 0 1 2 7.5 V 5 a 1 1 0 0 1 1 -1 h 3") }
    val Upload: ImageVector by lazy { lucide("upload", "M 21 15 v 4 a 2 2 0 0 1 -2 2 H 5 a 2 2 0 0 1 -2 -2 v -4", "m 17 8 -5 -5 -5 5", "M 12 3 v 12") }
    val X: ImageVector by lazy { lucide("x", "M 18 6 6 18", "m 6 6 12 12") }
}
