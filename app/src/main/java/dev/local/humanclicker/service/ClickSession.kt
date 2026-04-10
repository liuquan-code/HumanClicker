package dev.local.humanclicker.service

import dev.local.humanclicker.domain.ClickProfile

/**
 * 在无障碍服务尚未连接时暂存待启动方案。
 */
object ClickSession {
    @Volatile
    var queuedProfile: ClickProfile? = null

    /** 最近一次用于连点的方案（悬浮球启停依赖） */
    @Volatile
    var activeProfile: ClickProfile? = null
}
