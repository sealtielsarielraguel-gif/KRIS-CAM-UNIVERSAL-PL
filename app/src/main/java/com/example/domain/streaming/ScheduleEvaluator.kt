package com.example.domain.streaming

import com.example.data.model.MonitoringSchedule
import java.util.Calendar

object ScheduleEvaluator {

  /**
   * Sprawdza, czy wskazany czas (domyślnie bieżący) mieści się w harmonogramie monitoringu.
   * Obsługuje również okna nocne przechodzące przez północ (np. 22:00 – 06:00).
   */
  fun isScheduleActiveAt(
    schedule: MonitoringSchedule,
    dayOfWeekIso: Int, // 1 = Poniedziałek .. 7 = Niedziela
    hour: Int,
    minute: Int
  ): Boolean {
    if (!schedule.enabled) return false
    if (dayOfWeekIso !in schedule.activeDays) return false

    val nowMinutes = hour * 60 + minute
    val startMinutes = schedule.startHour * 60 + schedule.startMinute
    val endMinutes = schedule.endHour * 60 + schedule.endMinute

    return if (startMinutes == endMinutes) {
      true
    } else if (startMinutes < endMinutes) {
      nowMinutes in startMinutes until endMinutes
    } else {
      // Okno przechodzące przez północ
      nowMinutes >= startMinutes || nowMinutes < endMinutes
    }
  }

  fun isCurrentlyActive(schedule: MonitoringSchedule, calendar: Calendar = Calendar.getInstance()): Boolean {
    val calDay = calendar.get(Calendar.DAY_OF_WEEK)
    val isoDay = when (calDay) {
      Calendar.MONDAY -> 1
      Calendar.TUESDAY -> 2
      Calendar.WEDNESDAY -> 3
      Calendar.THURSDAY -> 4
      Calendar.FRIDAY -> 5
      Calendar.SATURDAY -> 6
      Calendar.SUNDAY -> 7
      else -> 1
    }
    return isScheduleActiveAt(
      schedule = schedule,
      dayOfWeekIso = isoDay,
      hour = calendar.get(Calendar.HOUR_OF_DAY),
      minute = calendar.get(Calendar.MINUTE)
    )
  }
}
