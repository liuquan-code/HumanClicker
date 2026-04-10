package dev.local.humanclicker.domain

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class ClickProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "默认方案",
    val mode: ClickMode = ClickMode.FIXED,
    /** 固定点 */
    val fixedX: Float = 500f,
    val fixedY: Float = 800f,
    /** 多点循环，像素坐标 */
    val multiPoints: List<Point> = listOf(Point(400f, 700f), Point(600f, 900f)),
    /** 区域随机：左、上、右、下 */
    val regionLeft: Int = 100,
    val regionTop: Int = 300,
    val regionRight: Int = 900,
    val regionBottom: Int = 1200,
    /** 间隔：均值、最小、最大（毫秒） */
    val intervalMeanMs: Long = 450L,
    val intervalMinMs: Long = 200L,
    val intervalMaxMs: Long = 1200L,
    /** 正态分布标准差（毫秒），仅 NORMAL 使用 */
    val intervalStdMs: Long = 120L,
    /** 三角分布峰值偏移：相对 (min+max)/2 的毫秒偏移，可正可负 */
    val triangularPeakOffsetMs: Long = 0L,
    val distribution: IntervalDistribution = IntervalDistribution.NORMAL,
    /** 按下持续时间范围 */
    val tapDurationMinMs: Long = 45L,
    val tapDurationMaxMs: Long = 110L,
    /** 长停顿概率与时长 */
    val longPauseProbability: Float = 0.04f,
    val longPauseMinMs: Long = 800L,
    val longPauseMaxMs: Long = 2500L,
    /** 本拍跳过（少点一次） */
    val missClickProbability: Float = 0.02f,
    /** 本拍多点一次（连续两次轻触） */
    val extraClickProbability: Float = 0.02f,
) {
    init {
        require(tapDurationMinMs <= tapDurationMaxMs)
        require(longPauseMinMs <= longPauseMaxMs)
    }

    companion object {
        fun default() = ClickProfile()
    }
}
