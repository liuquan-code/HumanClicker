package dev.local.humanclicker.ui

import dev.local.humanclicker.domain.Point

fun parseMultiPointsText(text: String): List<Point> {
    return text.lines().mapNotNull { line ->
        val parts = line.trim().split(",").map { it.trim() }
        if (parts.size < 2) return@mapNotNull null
        val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
        val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
        Point(x, y)
    }
}

fun formatMultiPointsText(points: List<Point>): String {
    return points.joinToString("\n") { "${it.x},${it.y}" }
}
