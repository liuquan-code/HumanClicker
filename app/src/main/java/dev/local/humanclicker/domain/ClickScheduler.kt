package dev.local.humanclicker.domain

import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 纯逻辑：根据 [ClickProfile] 生成间隔、是否点击、坐标与按压时长。
 */
class ClickScheduler(private val profile: ClickProfile) {
    private val random = Random()
    private var multiIndex = 0
    private var spareGaussian: Double? = null

    fun resetMultiIndex() {
        multiIndex = 0
    }

    /** 两次点击之间的等待时间（毫秒） */
    fun nextIntervalMs(): Long {
        if (random.nextFloat() < profile.longPauseProbability) {
            return randomLong(profile.longPauseMinMs, profile.longPauseMaxMs)
        }
        val raw = when (profile.distribution) {
            IntervalDistribution.NORMAL -> sampleNormalClamped(
                mean = profile.intervalMeanMs.toDouble(),
                std = profile.intervalStdMs.toDouble().coerceAtLeast(1.0),
                min = profile.intervalMinMs.toDouble(),
                max = profile.intervalMaxMs.toDouble(),
            )
            IntervalDistribution.TRIANGULAR -> sampleTriangular(
                min = profile.intervalMinMs.toDouble(),
                max = profile.intervalMaxMs.toDouble(),
                peak = ((profile.intervalMinMs + profile.intervalMaxMs) / 2.0) +
                    profile.triangularPeakOffsetMs.toDouble(),
            )
        }
        return raw.toLong().coerceIn(profile.intervalMinMs, profile.intervalMaxMs)
    }

    /** 本拍是否执行点击（false = 少点一次） */
    fun shouldPerformClick(): Boolean {
        return random.nextFloat() >= profile.missClickProbability
    }

    /** 本拍连续点击次数（1或 2） */
    fun burstCount(): Int {
        return if (random.nextFloat() < profile.extraClickProbability) 2 else 1
    }

    fun nextTapDurationMs(): Long {
        return randomLong(profile.tapDurationMinMs, profile.tapDurationMaxMs)
    }

    fun nextTapPoint(): Point {
        return when (profile.mode) {
            ClickMode.FIXED -> Point(profile.fixedX, profile.fixedY)
            ClickMode.MULTI_LOOP -> {
                val pts = profile.multiPoints
                if (pts.isEmpty()) Point(profile.fixedX, profile.fixedY)
                else {
                    val p = pts[multiIndex % pts.size]
                    multiIndex = (multiIndex + 1) % pts.size
                    Point(p.x, p.y)
                }
            }
            ClickMode.REGION_RANDOM -> {
                val l = min(profile.regionLeft, profile.regionRight)
                val r = max(profile.regionLeft, profile.regionRight)
                val t = min(profile.regionTop, profile.regionBottom)
                val b = max(profile.regionTop, profile.regionBottom)
                val x = l + random.nextInt(max(r - l + 1, 1))
                val y = t + random.nextInt(max(b - t + 1, 1))
                Point(x.toFloat(), y.toFloat())
            }
        }
    }

    private fun randomLong(a: Long, b: Long): Long {
        val lo = min(a, b)
        val hi = max(a, b)
        if (hi <= lo) return lo
        val span = hi - lo + 1
        return lo + kotlin.math.floor(random.nextDouble() * span.toDouble()).toLong().coerceIn(0, span - 1)
    }

    private fun nextGaussianStd(): Double {
        spareGaussian?.let {
            spareGaussian = null
            return it
        }
        var u: Double
        var v: Double
        var s: Double
        do {
            u = random.nextDouble() * 2 - 1
            v = random.nextDouble() * 2 - 1
            s = u * u + v * v
        } while (s >= 1 || s == 0.0)
        val mul = sqrt(-2 * kotlin.math.ln(s) / s)
        spareGaussian = v * mul
        return u * mul
    }

    private fun sampleNormalClamped(mean: Double, std: Double, min: Double, max: Double): Double {
        var v = mean + nextGaussianStd() * std
        var guard = 0
        while (v < min || v > max) {
            v = mean + nextGaussianStd() * std
            if (++guard > 12) return mean.coerceIn(min, max)
        }
        return v
    }

    private fun sampleTriangular(min: Double, max: Double, peak: Double): Double {
        val lo = kotlin.math.min(min, max)
        val hi = kotlin.math.max(min, max)
        if (hi == lo) return lo
        val c = peak.coerceIn(lo, hi)
        val f = (c - lo) / (hi - lo)
        val u = random.nextDouble()
        return if (u < f) {
            lo + sqrt(u * (hi - lo) * (c - lo))
        } else {
            hi - sqrt((1 - u) * (hi - lo) * (hi - c))
        }
    }
}
