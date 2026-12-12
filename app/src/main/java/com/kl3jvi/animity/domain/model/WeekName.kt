package com.kl3jvi.animity.domain.model

import java.util.Calendar

enum class WeekName {
    MON,
    TUE,
    WED,
    THU,
    FRI,
    SAT,
    SUN,
    ;

    companion object {
        fun WeekName.computeEpochTimesForDay(): Pair<Int, Int> {
            val calendar =
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)

                    val daysDifference = ordinal - (get(Calendar.DAY_OF_WEEK) - 2 + 7) % 7
                    add(Calendar.DAY_OF_MONTH, daysDifference)
                }

            val startTime = (calendar.timeInMillis / 1000).toInt()
            calendar.add(Calendar.DAY_OF_MONTH, 1)
            val endTime = (calendar.timeInMillis / 1000).toInt() - 1

            return Pair(startTime, endTime)
        }

        fun currentWeekRange(): Pair<Int, Int> {
            val start = WeekName.MON.computeEpochTimesForDay().first
            val end = WeekName.SUN.computeEpochTimesForDay().second
            return start to end
        }

        fun fromEpochSeconds(seconds: Int): WeekName {
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = seconds * 1000L
            val day = calendar.get(Calendar.DAY_OF_WEEK)
            val index = if (day == Calendar.SUNDAY) 6 else day - 2
            return entries[index]
        }

        fun WeekName.getDateForWeekday(): Int {
            val calendar = Calendar.getInstance()
            val currentDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
            val weekdayIndex = if (currentDayOfWeek == Calendar.SUNDAY) 6 else currentDayOfWeek - 2
            val daysDifference = ordinal - weekdayIndex
            calendar.add(Calendar.DAY_OF_MONTH, daysDifference)
            return calendar.get(Calendar.DAY_OF_MONTH)
        }
    }
}
