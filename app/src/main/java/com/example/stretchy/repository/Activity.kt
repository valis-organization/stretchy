package com.example.stretchy.repository

import com.example.stretchy.database.data.ActivityType

data class Activity(
    var name: String,
    var activityOrder: Int?,
    var duration: Int,
    var activityType: ActivityType
) {
    var activityId: Long = 0
}

internal val Activity.hasCountdown: Boolean
    get() = duration > 0 && activityType != ActivityType.TIMELESS_EXERCISE

internal fun List<Activity>.playableSteps(): List<Activity> =
    take(indexOfLast { it.activityType != ActivityType.BREAK } + 1)