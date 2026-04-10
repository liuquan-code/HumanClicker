package dev.local.humanclicker.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ClickMode {
    @SerialName("fixed")
    FIXED,

    @SerialName("multi_loop")
    MULTI_LOOP,

    @SerialName("region_random")
    REGION_RANDOM,
}

@Serializable
enum class IntervalDistribution {
    @SerialName("normal")
    NORMAL,

    @SerialName("triangular")
    TRIANGULAR,
}
