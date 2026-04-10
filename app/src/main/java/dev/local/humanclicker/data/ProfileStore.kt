package dev.local.humanclicker.data

import dev.local.humanclicker.domain.ClickProfile
import kotlinx.serialization.Serializable

@Serializable
data class ProfileStore(
    val profiles: List<ClickProfile> = listOf(ClickProfile.default()),
    val selectedProfileId: String? = null,
    val onboardingCompleted: Boolean = false,
    /** 停止连点需在短时间内第二次点击悬浮球 */
    val doubleTapToStop: Boolean = true,
)
